package com.perfumeria.shipping.kafka;

import com.perfumeria.shipping.model.Shipment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Component
public class ShipmentKafkaEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(ShipmentKafkaEventPublisher.class);

    private final KafkaOperations<String, ShipmentStreamEvent> kafkaTemplate;
    private final String shippingEventsTopic;

    public ShipmentKafkaEventPublisher(
            KafkaOperations<String, ShipmentStreamEvent> kafkaTemplate,
            @Value("${app.kafka.topics.shipping-events.name}") String shippingEventsTopic) {
        this.kafkaTemplate = kafkaTemplate;
        this.shippingEventsTopic = shippingEventsTopic;
    }

    public void publish(Shipment shipment, boolean fallbackTriggered) {
        if (shipment == null || shipment.getOrderId() == null || shipment.getOrderId().isBlank()) {
            throw new IllegalArgumentException("El envío debe incluir un orderId válido para publicarse en Kafka.");
        }

        ShipmentStreamEvent event = new ShipmentStreamEvent(
            UUID.randomUUID().toString(),
            shipment.getId(),
            shipment.getOrderId(),
            shipment.getCarrier(),
            shipment.getTrackingNumber(),
            shipment.getStatus(),
            shipment.getDestinationAddress(),
            shipment.getEstimatedCost(),
            fallbackTriggered,
            Instant.now()
        );

        try {
            kafkaTemplate.send(shippingEventsTopic, event.orderId(), event)
                .whenComplete((result, exception) -> {
                    if (exception != null) {
                        log.error("Error publicando evento de envío para orden {} en tópico {}: {}",
                            event.orderId(), shippingEventsTopic, exception.getMessage(), exception);
                    } else if (result != null && result.getRecordMetadata() != null) {
                        var meta = result.getRecordMetadata();
                        log.info("Evento Kafka de envío publicado: topic={}, partition={}, offset={}, orderId={}, tracking={}, status={}, fallback={}",
                            meta.topic(), meta.partition(), meta.offset(),
                            event.orderId(), event.trackingNumber(), event.status(), event.fallbackTriggered());
                    }
                });
        } catch (RuntimeException exception) {
            log.error("No se pudo enviar evento de envío a Kafka para la orden {}", event.orderId(), exception);
        }
    }
}
