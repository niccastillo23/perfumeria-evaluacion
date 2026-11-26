package com.perfumeria.shipping.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.config.TopicConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.serializer.JsonSerializer;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class ShippingKafkaConfiguration {

    @Bean
    public NewTopic shippingEventsTopic(
            @Value("${app.kafka.topics.shipping-events.name}") String name,
            @Value("${app.kafka.topics.shipping-events.partitions}") int partitions,
            @Value("${app.kafka.topics.shipping-events.replicas}") short replicas,
            @Value("${app.kafka.topics.shipping-events.min-insync-replicas}") String minInsyncReplicas,
            @Value("${app.kafka.topics.shipping-events.retention-ms}") String retentionMs,
            @Value("${app.kafka.topics.shipping-events.cleanup-policy}") String cleanupPolicy) {
        return TopicBuilder.name(name)
            .partitions(partitions)
            .replicas(replicas)
            .config(TopicConfig.MIN_IN_SYNC_REPLICAS_CONFIG, minInsyncReplicas)
            .config(TopicConfig.RETENTION_MS_CONFIG, retentionMs)
            .config(TopicConfig.CLEANUP_POLICY_CONFIG, cleanupPolicy)
            .build();
    }

    @Bean
    public ProducerFactory<String, ShipmentStreamEvent> shipmentStreamProducerFactory(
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

        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        return new DefaultKafkaProducerFactory<>(config, new StringSerializer(), new JsonSerializer<>(mapper));
    }

    @Bean
    public KafkaTemplate<String, ShipmentStreamEvent> shipmentStreamKafkaTemplate(
            ProducerFactory<String, ShipmentStreamEvent> shipmentStreamProducerFactory) {
        return new KafkaTemplate<>(shipmentStreamProducerFactory);
    }
}
