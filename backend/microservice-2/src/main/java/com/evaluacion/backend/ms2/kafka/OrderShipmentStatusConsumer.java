package com.evaluacion.backend.ms2.kafka;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

@Component
public class OrderShipmentStatusConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderShipmentStatusConsumer.class);

    private final OrderTrackingService orderTrackingService;

    public OrderShipmentStatusConsumer(OrderTrackingService orderTrackingService) {
        this.orderTrackingService = orderTrackingService;
    }

    @KafkaListener(
        topics = "${app.kafka.topics.shipping-events.name}",
        groupId = "${app.kafka.consumer.tracking-group}",
        containerFactory = "shipmentKafkaListenerContainerFactory"
    )
    public void onShipmentEvent(
            @Payload ShipmentStreamEvent event,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset) {
        log.info("Consumido evento de envío en orders-service: topic={}, partition={}, offset={}, orderId={}, status={}",
            topic, partition, offset, event != null ? event.orderId() : null, event != null ? event.status() : null);
        orderTrackingService.applyShipmentUpdate(event);
    }
}
