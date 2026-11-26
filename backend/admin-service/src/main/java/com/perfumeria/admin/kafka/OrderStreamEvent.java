package com.perfumeria.admin.kafka;

import java.time.Instant;
import java.util.List;

public record OrderStreamEvent(
    String eventId,
    String orderId,
    List<OrderStreamItemDto> items,
    Double total,
    String status,
    String paymentMethod,
    String transactionId,
    String carrier,
    String destination,
    Instant occurredAt
) {
}
