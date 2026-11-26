package com.perfumeria.admin.service;

import com.perfumeria.admin.kafka.OrderStreamEvent;
import com.perfumeria.admin.kafka.OrderStreamItemDto;
import com.perfumeria.admin.kafka.ShipmentStreamEvent;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RealTimeAnalyticsServiceTest {

    @Test
    void processesOrderAndShipmentEventsAndComputesRealTopProductAndFallbackAlerts() {
        RealTimeAnalyticsService service = new RealTimeAnalyticsService();

        OrderStreamEvent order1 = new OrderStreamEvent(
            "evt-1",
            "ord-1",
            List.of(
                new OrderStreamItemDto(1L, "Elegance Gold", "Versace", 189.99, 1),
                new OrderStreamItemDto(4L, "Wooden Sage", "Terra Nova", 145.75, 3)
            ),
            627.24,
            "PAID",
            "credit_card",
            "TX-1",
            "dhl",
            "Santiago",
            Instant.now()
        );
        service.processOrderEvent(order1, 0, 10L);
        service.recordOrderAudit(order1, 0, 10L);

        ShipmentStreamEvent shipmentFallback = new ShipmentStreamEvent(
            "evt-s1", 1L, "ord-1", "DHL", "FB-ORD-1-FALLBACK",
            "PENDING_FALLBACK", "Santiago", 0.0, true, Instant.now()
        );
        service.processShipmentEvent(shipmentFallback, 1, 5L);

        Map<String, Object> snapshot = service.getSnapshot();
        assertEquals(1L, snapshot.get("ordersProcessed"));
        assertEquals(1L, snapshot.get("auditEventsRecorded"));
        assertEquals(627.24, (Double) snapshot.get("totalStreamedSales"), 0.01);
        assertEquals("Wooden Sage", snapshot.get("topProduct"));
        assertEquals(1L, snapshot.get("shipmentsProcessed"));
        assertEquals(1L, snapshot.get("fallbackAlertsCount"));
        assertEquals(1, ((List<?>) snapshot.get("recentAlerts")).size());
    }

    @Test
    void rejectsInvalidOrderPayload() {
        RealTimeAnalyticsService service = new RealTimeAnalyticsService();
        OrderStreamEvent invalid = new OrderStreamEvent(
            "evt-bad", "", List.of(), -10.0, "PAID", "cash", "N/A", "dhl", "Santiago", Instant.now()
        );

        assertThrows(IllegalArgumentException.class, () -> service.processOrderEvent(invalid, 0, 0L));
    }
}
