package com.perfumeria.admin.kafka;

import com.perfumeria.admin.service.RealTimeAnalyticsService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

@Component
public class OrderAuditConsumer {

    private final RealTimeAnalyticsService analyticsService;

    public OrderAuditConsumer(RealTimeAnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @KafkaListener(
        topics = "${app.kafka.topics.orders-events}",
        groupId = "${app.kafka.consumer.orders-audit-group}",
        containerFactory = "orderAnalyticsKafkaListenerContainerFactory"
    )
    public void onOrderAudit(
            @Payload OrderStreamEvent event,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset) {
        analyticsService.recordOrderAudit(event, partition, offset);
    }
}
