package com.evaluacion.backend.ms2;

import com.evaluacion.backend.ms2.factory.PaymentMethod;
import com.evaluacion.backend.ms2.factory.PaymentMethodFactory;
import com.evaluacion.backend.ms2.kafka.OrderKafkaEventPublisher;
import com.evaluacion.backend.ms2.kafka.OrderStreamEvent;
import com.evaluacion.backend.ms2.kafka.OrderStreamItemDto;
import com.evaluacion.backend.ms2.messaging.OrderEventPublisher;
import com.evaluacion.backend.ms2.messaging.OrderMessagingEvent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.*;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Optional;
import java.util.Objects;

@SpringBootApplication
@RestController
@RequestMapping("/api/orders")
public class Ms2Application {

    private final OrderRepository orderRepository;
    private final OrderEventPublisher orderEventPublisher;
    private final OrderKafkaEventPublisher orderKafkaEventPublisher;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    public Ms2Application(
            OrderRepository orderRepository,
            OrderEventPublisher orderEventPublisher,
            OrderKafkaEventPublisher orderKafkaEventPublisher) {
        this.orderRepository = orderRepository;
        this.orderEventPublisher = orderEventPublisher;
        this.orderKafkaEventPublisher = orderKafkaEventPublisher;
    }

    public Ms2Application(OrderRepository orderRepository, OrderEventPublisher orderEventPublisher) {
        this(orderRepository, orderEventPublisher, null);
    }

    public static void main(String[] args) {
        SpringApplication.run(Ms2Application.class, args);
    }

    @PostMapping
    public Map<String, Object> createOrder(@RequestBody Map<String, Object> orderDetails) {
        String orderId = UUID.randomUUID().toString();
        try {
            String itemsJson = objectMapper.writeValueAsString(orderDetails.get("items"));
            Double total = Double.parseDouble(orderDetails.get("total").toString());

            @SuppressWarnings("unchecked")
            Map<String, Object> paymentDetails = (Map<String, Object>) orderDetails.getOrDefault("payment", Map.of());
            String paymentType = (String) paymentDetails.getOrDefault("type", "cash_on_delivery");

            PaymentMethod paymentMethod = PaymentMethodFactory.getPaymentMethod(paymentType);
            boolean paymentSuccess = paymentMethod.processPayment(total, paymentDetails);

            String status = paymentSuccess ? "PAID" : "PAYMENT_FAILED";
            String transactionId = paymentSuccess ? paymentMethod.getTransactionId() : "N/A";

            OrderEntity newOrder = new OrderEntity(orderId, itemsJson, total, status);
            orderRepository.save(newOrder);

            String destination = Objects.toString(orderDetails.get("destination"), "Por coordinar con el cliente");
            String carrier = Objects.toString(orderDetails.get("carrier"), "dhl");
            orderEventPublisher.publish(new OrderMessagingEvent(orderId, total, status, carrier, destination));

            if (orderKafkaEventPublisher != null) {
                List<OrderStreamItemDto> streamItems = extractStreamItems(orderDetails.get("items"));
                orderKafkaEventPublisher.publish(new OrderStreamEvent(
                    UUID.randomUUID().toString(),
                    orderId,
                    streamItems,
                    total,
                    status,
                    paymentMethod.getType(),
                    transactionId,
                    carrier,
                    destination,
                    Instant.now()
                ));
            }

            return Map.of(
                "orderId", orderId,
                "items", orderDetails.get("items"),
                "total", total,
                "status", status,
                "paymentMethod", paymentMethod.getType(),
                "transactionId", transactionId
            );
        } catch (IllegalArgumentException e) {
            return Map.of("error", e.getMessage(), "orderId", orderId);
        } catch (Exception e) {
            return Map.of("error", "Error creating order: " + e.getMessage());
        }
    }

    @GetMapping("/{id}")
    public Map<String, Object> getOrder(@PathVariable String id) {
        Optional<OrderEntity> order = orderRepository.findById(id);
        if (order.isPresent()) {
            OrderEntity o = order.get();
            try {
                Object items = objectMapper.readValue(o.getItemsJson(), Object.class);
                Map<String, Object> response = new LinkedHashMap<>();
                response.put("orderId", o.getOrderId());
                response.put("items", items);
                response.put("total", o.getTotal());
                response.put("status", o.getStatus());
                response.put("shippingStatus", o.getShippingStatus());
                response.put("trackingNumber", o.getTrackingNumber());
                return response;
            } catch (Exception e) {
                return Map.of("error", "Error parsing order items");
            }
        }
        return Map.of("error", "Order not found");
    }

    private List<OrderStreamItemDto> extractStreamItems(Object rawItems) {
        List<OrderStreamItemDto> items = new ArrayList<>();
        if (!(rawItems instanceof List<?> list)) {
            return items;
        }
        for (Object itemObj : list) {
            if (itemObj instanceof Map<?, ?> map) {
                Long productId = parseLong(map.get("productId") != null ? map.get("productId") : map.get("id"));
                String name = Objects.toString(map.get("name"), "Producto");
                String brand = Objects.toString(map.get("brand"), "PerfumerIA");
                Double price = parseDouble(map.get("price"));
                Integer quantity = parseInt(map.get("quantity"));
                items.add(new OrderStreamItemDto(productId, name, brand, price, quantity));
            }
        }
        return items;
    }

    private Long parseLong(Object value) {
        if (value == null) return null;
        try {
            return Long.parseLong(value.toString());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private Double parseDouble(Object value) {
        if (value == null) return 0.0;
        try {
            return Double.parseDouble(value.toString());
        } catch (NumberFormatException ex) {
            return 0.0;
        }
    }

    private Integer parseInt(Object value) {
        if (value == null) return 1;
        try {
            return Integer.parseInt(value.toString());
        } catch (NumberFormatException ex) {
            return 1;
        }
    }

    @GetMapping
    public java.util.List<OrderEntity> getAllOrders() {
        return orderRepository.findAll();
    }

    @GetMapping("/health")
    public String health() {
        return "OK from Orders Microservice";
    }
}
