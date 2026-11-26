package com.perfumeria.admin.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.util.backoff.FixedBackOff;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class AdminKafkaConfiguration {

    private static final Logger log = LoggerFactory.getLogger(AdminKafkaConfiguration.class);

    @Bean
    public ConsumerFactory<String, OrderStreamEvent> orderAnalyticsConsumerFactory(
            @Value("${spring.kafka.bootstrap-servers}") String bootstrapServers) {
        return createJsonConsumerFactory(bootstrapServers, OrderStreamEvent.class);
    }

    @Bean
    public ConsumerFactory<String, ShipmentStreamEvent> shipmentAnalyticsConsumerFactory(
            @Value("${spring.kafka.bootstrap-servers}") String bootstrapServers) {
        return createJsonConsumerFactory(bootstrapServers, ShipmentStreamEvent.class);
    }

    @Bean
    public DefaultErrorHandler adminKafkaErrorHandler(
            @Value("${app.kafka.consumer.retry-max-attempts:3}") long maxAttempts,
            @Value("${app.kafka.consumer.retry-backoff-ms:500}") long backoffMs) {
        long retries = Math.max(0, maxAttempts - 1);
        DefaultErrorHandler errorHandler = new DefaultErrorHandler((record, exception) ->
            log.error("Evento descartado tras reintentos en admin-service: topic={}, partition={}, offset={}, key={}, causa={}",
                record.topic(), record.partition(), record.offset(), record.key(), exception.getMessage(), exception),
            new FixedBackOff(backoffMs, retries)
        );
        errorHandler.addNotRetryableExceptions(IllegalArgumentException.class);
        return errorHandler;
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, OrderStreamEvent> orderAnalyticsKafkaListenerContainerFactory(
            ConsumerFactory<String, OrderStreamEvent> orderAnalyticsConsumerFactory,
            DefaultErrorHandler adminKafkaErrorHandler) {
        ConcurrentKafkaListenerContainerFactory<String, OrderStreamEvent> factory =
            new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(orderAnalyticsConsumerFactory);
        factory.setCommonErrorHandler(adminKafkaErrorHandler);
        factory.setConcurrency(3);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.RECORD);
        return factory;
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, ShipmentStreamEvent> shipmentAnalyticsKafkaListenerContainerFactory(
            ConsumerFactory<String, ShipmentStreamEvent> shipmentAnalyticsConsumerFactory,
            DefaultErrorHandler adminKafkaErrorHandler) {
        ConcurrentKafkaListenerContainerFactory<String, ShipmentStreamEvent> factory =
            new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(shipmentAnalyticsConsumerFactory);
        factory.setCommonErrorHandler(adminKafkaErrorHandler);
        factory.setConcurrency(3);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.RECORD);
        return factory;
    }

    private <T> ConsumerFactory<String, T> createJsonConsumerFactory(String bootstrapServers, Class<T> targetType) {
        Map<String, Object> config = new HashMap<>();
        config.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        config.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        config.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        config.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, ErrorHandlingDeserializer.class);
        config.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ErrorHandlingDeserializer.class);
        config.put(ErrorHandlingDeserializer.KEY_DESERIALIZER_CLASS, StringDeserializer.class);
        config.put(ErrorHandlingDeserializer.VALUE_DESERIALIZER_CLASS, JsonDeserializer.class);

        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        JsonDeserializer<T> jsonDeserializer = new JsonDeserializer<>(targetType, mapper, false);
        jsonDeserializer.addTrustedPackages("*");

        return new DefaultKafkaConsumerFactory<>(
            config,
            new ErrorHandlingDeserializer<>(new StringDeserializer()),
            new ErrorHandlingDeserializer<>(jsonDeserializer)
        );
    }
}
