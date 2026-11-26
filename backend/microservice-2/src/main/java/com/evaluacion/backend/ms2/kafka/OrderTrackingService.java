package com.evaluacion.backend.ms2.kafka;

import com.evaluacion.backend.ms2.OrderEntity;
import com.evaluacion.backend.ms2.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class OrderTrackingService {

    private static final Logger log = LoggerFactory.getLogger(OrderTrackingService.class);

    private final OrderRepository orderRepository;

    public OrderTrackingService(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    public Optional<OrderEntity> applyShipmentUpdate(ShipmentStreamEvent event) {
        validate(event);

        Optional<OrderEntity> existingOrder = orderRepository.findById(event.orderId());
        if (existingOrder.isEmpty()) {
            log.warn("No se encontró la orden {} en base de datos para aplicar evento de envío tracking={}",
                event.orderId(), event.trackingNumber());
            return Optional.empty();
        }

        OrderEntity order = existingOrder.get();
        order.setShippingStatus(event.status());
        order.setTrackingNumber(event.trackingNumber());
        OrderEntity saved = orderRepository.save(order);

        log.info("Estado logístico actualizado en tiempo real para orden {}: shippingStatus={}, trackingNumber={}, fallback={}",
            saved.getOrderId(), saved.getShippingStatus(), saved.getTrackingNumber(), event.fallbackTriggered());
        return Optional.of(saved);
    }

    public void validate(ShipmentStreamEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("El evento de envío no puede ser nulo.");
        }
        if (event.orderId() == null || event.orderId().isBlank()) {
            throw new IllegalArgumentException("El evento de envío debe incluir un orderId.");
        }
        if (event.status() == null || event.status().isBlank()) {
            throw new IllegalArgumentException("El evento de envío debe incluir un estado.");
        }
        if (event.trackingNumber() == null || event.trackingNumber().isBlank()) {
            throw new IllegalArgumentException("El evento de envío debe incluir un trackingNumber.");
        }
    }
}
