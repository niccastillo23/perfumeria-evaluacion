package com.evaluacion.backend.ms2.kafka;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.stereotype.Component;

@Component
public class OrderKafkaEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(OrderKafkaEventPublisher.class);

    private final KafkaOperations<String, OrderStreamEvent> kafkaTemplate;
    private final String ordersEventsTopic;

    public OrderKafkaEventPublisher(
            KafkaOperations<String, OrderStreamEvent> kafkaTemplate,
            @Value("${app.kafka.topics.orders-events.name}") String ordersEventsTopic) {
        this.kafkaTemplate = kafkaTemplate;
        this.ordersEventsTopic = ordersEventsTopic;
    }

    public void publish(OrderStreamEvent event) {
        if (event == null || event.orderId() == null || event.orderId().isBlank()) {
            throw new IllegalArgumentException("El evento de orden para Kafka debe contener un orderId válido.");
        }

        try {
            kafkaTemplate.send(ordersEventsTopic, event.orderId(), event)
                .whenComplete((result, exception) -> {
                    if (exception != null) {
                        log.error("Error publicando evento de orden {} en tópico Kafka {}: {}",
                            event.orderId(), ordersEventsTopic, exception.getMessage(), exception);
                    } else if (result != null && result.getRecordMetadata() != null) {
                        var meta = result.getRecordMetadata();
                        log.info("Evento Kafka publicado: topic={}, partition={}, offset={}, orderId={}, total={}, status={}",
                            meta.topic(), meta.partition(), meta.offset(),
                            event.orderId(), event.total(), event.status());
                    }
                });
        } catch (RuntimeException exception) {
            // La orden ya fue persistida y publicada a RabbitMQ; un fallo en streaming no bloquea el checkout.
            log.error("No se pudo enviar el evento Kafka para la orden {} al tópico {}",
                event.orderId(), ordersEventsTopic, exception);
        }
    }
}
