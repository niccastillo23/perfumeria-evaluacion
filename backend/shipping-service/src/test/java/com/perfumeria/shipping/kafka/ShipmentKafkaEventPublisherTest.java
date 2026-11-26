package com.perfumeria.shipping.kafka;

import com.perfumeria.shipping.model.Shipment;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaOperations;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ShipmentKafkaEventPublisherTest {

    @Mock
    private KafkaOperations<String, ShipmentStreamEvent> kafkaTemplate;

    @Test
    void publish_sendsTypedShipmentEventKeyedByOrderId() {
        when(kafkaTemplate.send(anyString(), anyString(), any(ShipmentStreamEvent.class)))
            .thenReturn(CompletableFuture.completedFuture(null));

        ShipmentKafkaEventPublisher publisher =
            new ShipmentKafkaEventPublisher(kafkaTemplate, "perfumeria.shipping.events");

        Shipment shipment = new Shipment("ORD-99", "DHL", "DHL-99", "PENDING_FALLBACK", "Santiago", 0.0);
        shipment.setId(5L);

        publisher.publish(shipment, true);

        ArgumentCaptor<ShipmentStreamEvent> captor = ArgumentCaptor.forClass(ShipmentStreamEvent.class);
        verify(kafkaTemplate).send(eq("perfumeria.shipping.events"), eq("ORD-99"), captor.capture());

        ShipmentStreamEvent sent = captor.getValue();
        assertEquals("ORD-99", sent.orderId());
        assertEquals("DHL-99", sent.trackingNumber());
        assertEquals("PENDING_FALLBACK", sent.status());
        assertTrue(sent.fallbackTriggered());
        assertNotNull(sent.eventId());
        assertNotNull(sent.occurredAt());
    }

    @Test
    void publish_rejectsShipmentWithoutOrderId() {
        ShipmentKafkaEventPublisher publisher =
            new ShipmentKafkaEventPublisher(kafkaTemplate, "perfumeria.shipping.events");
        Shipment invalid = new Shipment("", "DHL", "DHL-00", "PENDING", "Santiago", 10.0);

        assertThrows(IllegalArgumentException.class, () -> publisher.publish(invalid, false));
        verifyNoInteractions(kafkaTemplate);
    }
}
