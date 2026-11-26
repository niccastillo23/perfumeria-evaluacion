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
public class OrderAnalyticsConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderAnalyticsConsumer.class);

    private final RealTimeAnalyticsService analyticsService;

    public OrderAnalyticsConsumer(RealTimeAnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @KafkaListener(
        topics = "${app.kafka.topics.orders-events}",
        groupId = "${app.kafka.consumer.orders-analytics-group}",
        containerFactory = "orderAnalyticsKafkaListenerContainerFactory"
    )
    public void onOrderEvent(
            @Payload OrderStreamEvent event,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset) {
        log.info("OrderAnalyticsConsumer recibió evento: topic={}, partition={}, offset={}, orderId={}",
            topic, partition, offset, event != null ? event.orderId() : null);
        analyticsService.processOrderEvent(event, partition, offset);
    }
}
