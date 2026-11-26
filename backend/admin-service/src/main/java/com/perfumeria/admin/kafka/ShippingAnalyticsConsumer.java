package com.perfumeria.admin.kafka;

import com.perfumeria.admin.service.RealTimeAnalyticsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

@Component
public class ShippingAnalyticsConsumer {

    private static final Logger log = LoggerFactory.getLogger(ShippingAnalyticsConsumer.class);

    private final RealTimeAnalyticsService analyticsService;

    public ShippingAnalyticsConsumer(RealTimeAnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @KafkaListener(
        topics = "${app.kafka.topics.shipping-events}",
        groupId = "${app.kafka.consumer.shipping-analytics-group}",
        containerFactory = "shipmentAnalyticsKafkaListenerContainerFactory"
    )
    public void onShipmentEvent(
            @Payload ShipmentStreamEvent event,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset) {
        log.info("ShippingAnalyticsConsumer recibió evento: topic={}, partition={}, offset={}, orderId={}, status={}",
            topic, partition, offset, event != null ? event.orderId() : null, event != null ? event.status() : null);
        analyticsService.processShipmentEvent(event, partition, offset);
    }
}
