package com.perfumeria.kafkaadmin.service;

import com.perfumeria.kafkaadmin.api.ConsumerGroupSummaryResponse;
import com.perfumeria.kafkaadmin.api.TopicRequest;
import com.perfumeria.kafkaadmin.api.TopicSummaryResponse;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AlterConfigOp;
import org.apache.kafka.clients.admin.Config;
import org.apache.kafka.clients.admin.ConfigEntry;
import org.apache.kafka.clients.admin.ConsumerGroupDescription;
import org.apache.kafka.clients.admin.ConsumerGroupListing;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.admin.OffsetSpec;
import org.apache.kafka.clients.admin.TopicDescription;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.Node;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.config.ConfigResource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;

@Service
public class KafkaAdminService implements KafkaAdminOperations {

    private static final Pattern VALID_TOPIC_NAME = Pattern.compile("^(?!__)[a-zA-Z0-9._-]{3,120}$");
    private static final Set<String> KEY_CONFIGS = Set.of(
        "retention.ms", "cleanup.policy", "min.insync.replicas", "segment.ms", "max.message.bytes"
    );

    private final AdminClient adminClient;
    private final long timeoutSeconds;

    public KafkaAdminService(
            AdminClient adminClient,
            @Value("${app.kafka-admin.timeout-seconds:10}") long timeoutSeconds) {
        this.adminClient = adminClient;
        this.timeoutSeconds = timeoutSeconds;
    }

    @Override
    public List<String> listTopics() {
        try {
            return adminClient.listTopics().names()
                .get(timeoutSeconds, TimeUnit.SECONDS)
                .stream()
                .filter(name -> !name.startsWith("__"))
                .sorted()
                .toList();
        } catch (InterruptedException | ExecutionException | TimeoutException exception) {
            throw translateKafkaException("No se pudieron listar los tópicos de Kafka.", exception);
        }
    }

    @Override
    public TopicSummaryResponse describeTopic(String name) {
        validateTopicName(name);
        try {
            TopicDescription description = adminClient.describeTopics(List.of(name))
                .allTopicNames()
                .get(timeoutSeconds, TimeUnit.SECONDS)
                .get(name);

            ConfigResource resource = new ConfigResource(ConfigResource.Type.TOPIC, name);
            Config config = adminClient.describeConfigs(List.of(resource))
                .all()
                .get(timeoutSeconds, TimeUnit.SECONDS)
                .get(resource);

            Map<String, String> relevantConfigs = new LinkedHashMap<>();
            if (config != null) {
                config.entries().stream()
                    .filter(entry -> KEY_CONFIGS.contains(entry.name()) || entry.source() == ConfigEntry.ConfigSource.DYNAMIC_TOPIC_CONFIG)
                    .sorted(Comparator.comparing(ConfigEntry::name))
                    .forEach(entry -> relevantConfigs.put(entry.name(), entry.value()));
            }

            List<TopicSummaryResponse.PartitionDetail> partitions = description.partitions().stream()
                .sorted(Comparator.comparingInt(p -> p.partition()))
                .map(p -> new TopicSummaryResponse.PartitionDetail(
                    p.partition(),
                    p.leader() != null ? p.leader().id() : -1,
                    p.replicas().stream().map(Node::id).toList(),
                    p.isr().stream().map(Node::id).toList()
                ))
                .toList();

            int replicationFactor = partitions.isEmpty() ? 0 : partitions.get(0).replicas().size();
            return new TopicSummaryResponse(
                description.name(),
                partitions.size(),
                replicationFactor,
                partitions,
                relevantConfigs
            );
        } catch (InterruptedException | ExecutionException | TimeoutException exception) {
            throw translateKafkaException("No se pudo describir el tópico " + name + ".", exception);
        }
    }

    @Override
    public TopicSummaryResponse createTopic(TopicRequest request) {
        validateTopicName(request.name());
        try {
            NewTopic newTopic = new NewTopic(request.name(), request.partitions(), request.replicationFactor());
            if (request.configs() != null && !request.configs().isEmpty()) {
                newTopic.configs(request.configs());
            }
            adminClient.createTopics(List.of(newTopic))
                .all()
                .get(timeoutSeconds, TimeUnit.SECONDS);
            return describeTopic(request.name());
        } catch (InterruptedException | ExecutionException | TimeoutException exception) {
            throw translateKafkaException("No se pudo crear el tópico " + request.name() + ".", exception);
        }
    }

    @Override
    public TopicSummaryResponse updateTopicConfig(String name, Map<String, String> configs) {
        validateTopicName(name);
        if (configs == null || configs.isEmpty()) {
            throw new IllegalArgumentException("Debe enviar al menos una configuración válida para el tópico.");
        }
        try {
            ConfigResource resource = new ConfigResource(ConfigResource.Type.TOPIC, name);
            Collection<AlterConfigOp> ops = new ArrayList<>();
            configs.forEach((key, value) -> {
                if (key == null || key.isBlank() || value == null || value.isBlank()) {
                    throw new IllegalArgumentException("Las claves y valores de configuración no pueden estar vacíos.");
                }
                ops.add(new AlterConfigOp(new ConfigEntry(key.trim(), value.trim()), AlterConfigOp.OpType.SET));
            });

            adminClient.incrementalAlterConfigs(Map.of(resource, ops))
                .all()
                .get(timeoutSeconds, TimeUnit.SECONDS);
            return describeTopic(name);
        } catch (InterruptedException | ExecutionException | TimeoutException exception) {
            throw translateKafkaException("No se pudo actualizar la configuración del tópico " + name + ".", exception);
        }
    }

    @Override
    public void deleteTopic(String name) {
        validateTopicName(name);
        try {
            adminClient.deleteTopics(List.of(name))
                .all()
                .get(timeoutSeconds, TimeUnit.SECONDS);
        } catch (InterruptedException | ExecutionException | TimeoutException exception) {
            throw translateKafkaException("No se pudo eliminar el tópico " + name + ".", exception);
        }
    }

    @Override
    public List<String> listConsumerGroups() {
        try {
            return adminClient.listConsumerGroups().all()
                .get(timeoutSeconds, TimeUnit.SECONDS)
                .stream()
                .map(ConsumerGroupListing::groupId)
                .sorted()
                .toList();
        } catch (InterruptedException | ExecutionException | TimeoutException exception) {
            throw translateKafkaException("No se pudieron listar los consumer groups de Kafka.", exception);
        }
    }

    @Override
    public ConsumerGroupSummaryResponse describeConsumerGroup(String groupId) {
        if (groupId == null || groupId.isBlank()) {
            throw new IllegalArgumentException("El identificador del consumer group es obligatorio.");
        }
        try {
            ConsumerGroupDescription description = adminClient.describeConsumerGroups(List.of(groupId))
                .all()
                .get(timeoutSeconds, TimeUnit.SECONDS)
                .get(groupId);

            Map<TopicPartition, OffsetAndMetadata> committedOffsets = adminClient.listConsumerGroupOffsets(groupId)
                .partitionsToOffsetAndMetadata()
                .get(timeoutSeconds, TimeUnit.SECONDS);

            Map<TopicPartition, OffsetSpec> latestSpecs = new HashMap<>();
            committedOffsets.keySet().forEach(tp -> latestSpecs.put(tp, OffsetSpec.latest()));

            Map<TopicPartition, Long> endOffsets = Collections.emptyMap();
            if (!latestSpecs.isEmpty()) {
                var rawEndOffsets = adminClient.listOffsets(latestSpecs)
                    .all()
                    .get(timeoutSeconds, TimeUnit.SECONDS);
                endOffsets = new HashMap<>();
                for (var entry : rawEndOffsets.entrySet()) {
                    endOffsets.put(entry.getKey(), entry.getValue().offset());
                }
            }

            List<ConsumerGroupSummaryResponse.PartitionOffsetLag> offsetLags = new ArrayList<>();
            long totalLag = 0L;
            List<TopicPartition> sortedPartitions = committedOffsets.keySet().stream()
                .sorted(Comparator.comparing(TopicPartition::topic).thenComparingInt(TopicPartition::partition))
                .toList();

            for (TopicPartition tp : sortedPartitions) {
                long currentOffset = committedOffsets.get(tp) != null ? committedOffsets.get(tp).offset() : 0L;
                long endOffset = endOffsets.getOrDefault(tp, currentOffset);
                long lag = Math.max(0L, endOffset - currentOffset);
                totalLag += lag;
                offsetLags.add(new ConsumerGroupSummaryResponse.PartitionOffsetLag(
                    tp.topic(), tp.partition(), currentOffset, endOffset, lag
                ));
            }

            return new ConsumerGroupSummaryResponse(
                description.groupId(),
                description.state().toString(),
                description.coordinator() != null ? description.coordinator().id() : -1,
                description.members().size(),
                totalLag,
                offsetLags
            );
        } catch (InterruptedException | ExecutionException | TimeoutException exception) {
            throw translateKafkaException("No se pudo inspeccionar el consumer group " + groupId + ".", exception);
        }
    }

    private void validateTopicName(String name) {
        if (name == null || !VALID_TOPIC_NAME.matcher(name).matches()) {
            throw new IllegalArgumentException(
                "El nombre de tópico es inválido o usa el prefijo reservado '__'.");
        }
    }

    private RuntimeException translateKafkaException(String message, Exception exception) {
        if (exception instanceof InterruptedException) {
            Thread.currentThread().interrupt();
        }
        Throwable cause = exception instanceof ExecutionException && exception.getCause() != null
            ? exception.getCause() : exception;
        if (cause instanceof RuntimeException runtimeException) {
            return runtimeException;
        }
        return new KafkaAdminOperationException(message, cause);
    }
}
