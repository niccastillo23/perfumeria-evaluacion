package com.evaluacion.backend.ms2.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.config.TopicConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.util.backoff.FixedBackOff;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class OrderKafkaConfiguration {

    private static final Logger log = LoggerFactory.getLogger(OrderKafkaConfiguration.class);

    @Bean
    public NewTopic ordersEventsTopic(
            @Value("${app.kafka.topics.orders-events.name}") String name,
            @Value("${app.kafka.topics.orders-events.partitions}") int partitions,
            @Value("${app.kafka.topics.orders-events.replicas}") short replicas,
            @Value("${app.kafka.topics.orders-events.min-insync-replicas}") String minInsyncReplicas,
            @Value("${app.kafka.topics.orders-events.retention-ms}") String retentionMs,
            @Value("${app.kafka.topics.orders-events.cleanup-policy}") String cleanupPolicy) {
        return TopicBuilder.name(name)
            .partitions(partitions)
            .replicas(replicas)
            .config(TopicConfig.MIN_IN_SYNC_REPLICAS_CONFIG, minInsyncReplicas)
            .config(TopicConfig.RETENTION_MS_CONFIG, retentionMs)
            .config(TopicConfig.CLEANUP_POLICY_CONFIG, cleanupPolicy)
            .build();
    }

    @Bean
    public ProducerFactory<String, OrderStreamEvent> orderStreamProducerFactory(
            @Value("${spring.kafka.bootstrap-servers}") String bootstrapServers) {
        Map<String, Object> config = new HashMap<>();
        config.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        config.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        config.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class);
        config.put(ProducerConfig.ACKS_CONFIG, "all");
        config.put(ProducerConfig.RETRIES_CONFIG, 3);
        config.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        config.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 5);
        config.put(ProducerConfig.LINGER_MS_CONFIG, 10);
        config.put(JsonSerializer.ADD_TYPE_INFO_HEADERS, false);

        ObjectMapper kafkaMapper = createKafkaObjectMapper();
        return new DefaultKafkaProducerFactory<>(config, new StringSerializer(), new JsonSerializer<>(kafkaMapper));
    }

    @Bean
    public KafkaTemplate<String, OrderStreamEvent> orderStreamKafkaTemplate(
            ProducerFactory<String, OrderStreamEvent> orderStreamProducerFactory) {
        return new KafkaTemplate<>(orderStreamProducerFactory);
    }

    @Bean
    public ConsumerFactory<String, ShipmentStreamEvent> shipmentStreamConsumerFactory(
            @Value("${spring.kafka.bootstrap-servers}") String bootstrapServers,
            @Value("${app.kafka.consumer.tracking-group}") String groupId) {
        Map<String, Object> config = new HashMap<>();
        config.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        config.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        config.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        config.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        config.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, ErrorHandlingDeserializer.class);
        config.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ErrorHandlingDeserializer.class);
        config.put(ErrorHandlingDeserializer.KEY_DESERIALIZER_CLASS, StringDeserializer.class);
        config.put(ErrorHandlingDeserializer.VALUE_DESERIALIZER_CLASS, JsonDeserializer.class);

        JsonDeserializer<ShipmentStreamEvent> jsonDeserializer =
            new JsonDeserializer<>(ShipmentStreamEvent.class, createKafkaObjectMapper(), false);
        jsonDeserializer.addTrustedPackages("*");

        return new DefaultKafkaConsumerFactory<>(
            config,
            new ErrorHandlingDeserializer<>(new StringDeserializer()),
            new ErrorHandlingDeserializer<>(jsonDeserializer)
        );
    }

    @Bean
    public DefaultErrorHandler orderKafkaErrorHandler(
            @Value("${app.kafka.consumer.retry-max-attempts:3}") long maxAttempts,
            @Value("${app.kafka.consumer.retry-backoff-ms:500}") long backoffMs) {
        long retries = Math.max(0, maxAttempts - 1);
        DefaultErrorHandler errorHandler = new DefaultErrorHandler((record, exception) ->
            log.error("Evento descartado tras agotarse reintentos en orders-service: topic={}, partition={}, offset={}, key={}, causa={}",
                record.topic(), record.partition(), record.offset(), record.key(), exception.getMessage(), exception),
            new FixedBackOff(backoffMs, retries)
        );
        errorHandler.addNotRetryableExceptions(IllegalArgumentException.class);
        return errorHandler;
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, ShipmentStreamEvent> shipmentKafkaListenerContainerFactory(
            ConsumerFactory<String, ShipmentStreamEvent> shipmentStreamConsumerFactory,
            DefaultErrorHandler orderKafkaErrorHandler) {
        ConcurrentKafkaListenerContainerFactory<String, ShipmentStreamEvent> factory =
            new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(shipmentStreamConsumerFactory);
        factory.setCommonErrorHandler(orderKafkaErrorHandler);
        factory.setConcurrency(3);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.RECORD);
        return factory;
    }

    private ObjectMapper createKafkaObjectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return mapper;
    }
}
