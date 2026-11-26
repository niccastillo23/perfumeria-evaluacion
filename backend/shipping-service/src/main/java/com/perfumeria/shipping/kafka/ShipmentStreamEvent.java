package com.perfumeria.shipping.kafka;

import java.time.Instant;

public record ShipmentStreamEvent(
    String eventId,
    Long shipmentId,
    String orderId,
    String carrier,
    String trackingNumber,
    String status,
    String destination,
    Double estimatedCost,
    boolean fallbackTriggered,
    Instant occurredAt
) {
}
