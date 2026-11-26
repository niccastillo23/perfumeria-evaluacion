package com.evaluacion.backend.ms2.kafka;

import com.evaluacion.backend.ms2.OrderEntity;
import com.evaluacion.backend.ms2.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaOperations;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderKafkaIntegrationTest {

    @Mock
    private KafkaOperations<String, OrderStreamEvent> kafkaTemplate;

    @Mock
    private OrderRepository orderRepository;

    @Test
    void publisher_sendsOrderEventUsingOrderIdAsKey() {
        when(kafkaTemplate.send(anyString(), anyString(), any(OrderStreamEvent.class)))
            .thenReturn(CompletableFuture.completedFuture(null));

        OrderKafkaEventPublisher publisher = new OrderKafkaEventPublisher(kafkaTemplate, "perfumeria.orders.events");
        OrderStreamEvent event = new OrderStreamEvent(
            "evt-1",
            "ord-100",
            List.of(new OrderStreamItemDto(1L, "Elegance Gold", "Versace", 189.99, 2)),
            379.98,
            "PAID",
            "credit_card",
            "TX-100",
            "dhl",
            "Santiago Centro",
            Instant.now()
        );

        publisher.publish(event);

        verify(kafkaTemplate).send("perfumeria.orders.events", "ord-100", event);
    }

    @Test
    void publisher_rejectsEventWithoutOrderId() {
        OrderKafkaEventPublisher publisher = new OrderKafkaEventPublisher(kafkaTemplate, "perfumeria.orders.events");
        OrderStreamEvent invalid = new OrderStreamEvent(
            "evt-2", "", List.of(), 100.0, "PAID", "cash", "N/A", "dhl", "Chile", Instant.now()
        );

        assertThrows(IllegalArgumentException.class, () -> publisher.publish(invalid));
        verifyNoInteractions(kafkaTemplate);
    }

    @Test
    void trackingService_updatesOrderShippingStatusAndTrackingNumber() {
        OrderEntity existing = new OrderEntity("ord-200", "[]", 210.0, "PAID");
        when(orderRepository.findById("ord-200")).thenReturn(Optional.of(existing));
        when(orderRepository.save(any(OrderEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderTrackingService trackingService = new OrderTrackingService(orderRepository);
        ShipmentStreamEvent event = new ShipmentStreamEvent(
            "evt-s1", 10L, "ord-200", "DHL", "DHL-ORD-200-001", "PENDING", "Providencia", 12.5, false, Instant.now()
        );

        Optional<OrderEntity> updated = trackingService.applyShipmentUpdate(event);

        assertTrue(updated.isPresent());
        assertEquals("PENDING", updated.get().getShippingStatus());
        assertEquals("DHL-ORD-200-001", updated.get().getTrackingNumber());
        verify(orderRepository).save(existing);
    }

    @Test
    void trackingService_rejectsMalformedShipmentEvent() {
        OrderTrackingService trackingService = new OrderTrackingService(orderRepository);
        ShipmentStreamEvent invalid = new ShipmentStreamEvent(
            "evt-s2", 11L, "ord-201", "DHL", "", "PENDING", "Providencia", 12.5, false, Instant.now()
        );

        assertThrows(IllegalArgumentException.class, () -> trackingService.applyShipmentUpdate(invalid));
        verifyNoInteractions(orderRepository);
    }
}
