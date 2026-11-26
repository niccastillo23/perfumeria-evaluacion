package com.perfumeria.admin.service;

import com.perfumeria.admin.kafka.OrderStreamEvent;
import com.perfumeria.admin.kafka.OrderStreamItemDto;
import com.perfumeria.admin.kafka.ShipmentStreamEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.DoubleAdder;

@Service
public class RealTimeAnalyticsService {

    private static final Logger log = LoggerFactory.getLogger(RealTimeAnalyticsService.class);
    private static final int MAX_RECENT_EVENTS = 20;

    private final AtomicLong ordersProcessed = new AtomicLong();
    private final AtomicLong auditEventsRecorded = new AtomicLong();
    private final DoubleAdder totalStreamedSales = new DoubleAdder();
    private final ConcurrentHashMap<String, AtomicLong> productUnitsSold = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, AtomicLong> ordersByPaymentMethod = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, AtomicLong> ordersByStatus = new ConcurrentHashMap<>();

    private final AtomicLong shipmentsProcessed = new AtomicLong();
    private final AtomicLong fallbackAlertsCount = new AtomicLong();
    private final ConcurrentHashMap<String, AtomicLong> shipmentsByStatus = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, AtomicLong> shipmentsByCarrier = new ConcurrentHashMap<>();

    private final ConcurrentLinkedDeque<Map<String, Object>> recentOrderEvents = new ConcurrentLinkedDeque<>();
    private final ConcurrentLinkedDeque<Map<String, Object>> recentShipmentEvents = new ConcurrentLinkedDeque<>();
    private final ConcurrentLinkedDeque<Map<String, Object>> recentAlerts = new ConcurrentLinkedDeque<>();
    private volatile Instant lastUpdatedAt;

    public void processOrderEvent(OrderStreamEvent event, int partition, long offset) {
        validateOrderEvent(event);

        ordersProcessed.incrementAndGet();
        if ("PAID".equalsIgnoreCase(event.status())) {
            totalStreamedSales.add(event.total());
        }

        String paymentMethod = event.paymentMethod() != null && !event.paymentMethod().isBlank()
            ? event.paymentMethod() : "unknown";
        ordersByPaymentMethod.computeIfAbsent(paymentMethod, k -> new AtomicLong()).incrementAndGet();
        ordersByStatus.computeIfAbsent(event.status(), k -> new AtomicLong()).incrementAndGet();

        if (event.items() != null) {
            for (OrderStreamItemDto item : event.items()) {
                if (item != null && item.name() != null && !item.name().isBlank()) {
                    long qty = item.quantity() != null && item.quantity() > 0 ? item.quantity() : 1L;
                    productUnitsSold.computeIfAbsent(item.name(), k -> new AtomicLong()).addAndGet(qty);
                }
            }
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("eventId", event.eventId());
        summary.put("orderId", event.orderId());
        summary.put("total", event.total());
        summary.put("status", event.status());
        summary.put("paymentMethod", paymentMethod);
        summary.put("carrier", event.carrier());
        summary.put("itemsCount", event.items() != null ? event.items().size() : 0);
        summary.put("partition", partition);
        summary.put("offset", offset);
        summary.put("occurredAt", event.occurredAt() != null ? event.occurredAt().toString() : Instant.now().toString());
        pushBounded(recentOrderEvents, summary);

        lastUpdatedAt = Instant.now();
        log.info("Analítica en tiempo real actualizada por orden {}: totalOrdenes={}, ventasStreaming={}, topProducto={}",
            event.orderId(), ordersProcessed.get(), totalStreamedSales.sum(), getTopProductOrDefault("N/A"));
    }

    public void recordOrderAudit(OrderStreamEvent event, int partition, long offset) {
        validateOrderEvent(event);
        long count = auditEventsRecorded.incrementAndGet();
        log.info("Auditoría Kafka registrada (group=perfumeria-orders-audit-group): auditCount={}, orderId={}, status={}, partition={}, offset={}",
            count, event.orderId(), event.status(), partition, offset);
    }

    public void processShipmentEvent(ShipmentStreamEvent event, int partition, long offset) {
        validateShipmentEvent(event);

        shipmentsProcessed.incrementAndGet();
        shipmentsByStatus.computeIfAbsent(event.status(), k -> new AtomicLong()).incrementAndGet();
        String carrier = event.carrier() != null && !event.carrier().isBlank() ? event.carrier() : "UNKNOWN";
        shipmentsByCarrier.computeIfAbsent(carrier, k -> new AtomicLong()).incrementAndGet();

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("eventId", event.eventId());
        summary.put("orderId", event.orderId());
        summary.put("carrier", carrier);
        summary.put("trackingNumber", event.trackingNumber());
        summary.put("status", event.status());
        summary.put("fallbackTriggered", event.fallbackTriggered());
        summary.put("partition", partition);
        summary.put("offset", offset);
        summary.put("occurredAt", event.occurredAt() != null ? event.occurredAt().toString() : Instant.now().toString());
        pushBounded(recentShipmentEvents, summary);

        if (event.fallbackTriggered() || "PENDING_FALLBACK".equalsIgnoreCase(event.status())) {
            fallbackAlertsCount.incrementAndGet();
            Map<String, Object> alert = new LinkedHashMap<>();
            alert.put("type", "SHIPPING_CIRCUIT_BREAKER_FALLBACK");
            alert.put("orderId", event.orderId());
            alert.put("trackingNumber", event.trackingNumber());
            alert.put("carrier", carrier);
            alert.put("message", "Circuit Breaker activado en envío de orden " + event.orderId() + " (" + event.trackingNumber() + ")");
            alert.put("detectedAt", Instant.now().toString());
            pushBounded(recentAlerts, alert);
            log.warn("Alerta en tiempo real detectada por streaming: fallback en envío para orden {} (tracking={})",
                event.orderId(), event.trackingNumber());
        }

        lastUpdatedAt = Instant.now();
    }

    public String getTopProductOrDefault(String defaultName) {
        return productUnitsSold.entrySet().stream()
            .max(Comparator.comparingLong(entry -> entry.getValue().get()))
            .map(Map.Entry::getKey)
            .orElse(defaultName);
    }

    public Map<String, Object> getSnapshot() {
        long orders = ordersProcessed.get();
        double sales = totalStreamedSales.sum();
        double averageTicket = orders > 0 ? Math.round((sales / orders) * 100.0) / 100.0 : 0.0;

        List<Map<String, Object>> topProducts = productUnitsSold.entrySet().stream()
            .sorted((a, b) -> Long.compare(b.getValue().get(), a.getValue().get()))
            .limit(5)
            .map(entry -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("name", entry.getKey());
                item.put("unitsSold", entry.getValue().get());
                return item;
            })
            .toList();

        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("ordersProcessed", orders);
        snapshot.put("auditEventsRecorded", auditEventsRecorded.get());
        snapshot.put("totalStreamedSales", Math.round(sales * 100.0) / 100.0);
        snapshot.put("averageTicket", averageTicket);
        snapshot.put("topProduct", getTopProductOrDefault("Sin eventos aún"));
        snapshot.put("topProducts", topProducts);
        snapshot.put("ordersByPaymentMethod", toLongMap(ordersByPaymentMethod));
        snapshot.put("ordersByStatus", toLongMap(ordersByStatus));
        snapshot.put("shipmentsProcessed", shipmentsProcessed.get());
        snapshot.put("shipmentsByStatus", toLongMap(shipmentsByStatus));
        snapshot.put("shipmentsByCarrier", toLongMap(shipmentsByCarrier));
        snapshot.put("fallbackAlertsCount", fallbackAlertsCount.get());
        snapshot.put("recentAlerts", new ArrayList<>(recentAlerts));
        snapshot.put("recentOrderEvents", new ArrayList<>(recentOrderEvents));
        snapshot.put("recentShipmentEvents", new ArrayList<>(recentShipmentEvents));
        snapshot.put("lastUpdatedAt", lastUpdatedAt != null ? lastUpdatedAt.toString() : null);
        return snapshot;
    }

    private void validateOrderEvent(OrderStreamEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("El evento de orden no puede ser nulo.");
        }
        if (event.orderId() == null || event.orderId().isBlank()) {
            throw new IllegalArgumentException("El evento de orden debe contener un orderId válido.");
        }
        if (event.total() == null || event.total() < 0) {
            throw new IllegalArgumentException("El evento de orden debe contener un total válido.");
        }
        if (event.status() == null || event.status().isBlank()) {
            throw new IllegalArgumentException("El evento de orden debe contener un estado válido.");
        }
    }

    private void validateShipmentEvent(ShipmentStreamEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("El evento de envío no puede ser nulo.");
        }
        if (event.orderId() == null || event.orderId().isBlank()) {
            throw new IllegalArgumentException("El evento de envío debe contener un orderId válido.");
        }
        if (event.trackingNumber() == null || event.trackingNumber().isBlank()) {
            throw new IllegalArgumentException("El evento de envío debe contener un trackingNumber válido.");
        }
        if (event.status() == null || event.status().isBlank()) {
            throw new IllegalArgumentException("El evento de envío debe contener un estado válido.");
        }
    }

    private void pushBounded(ConcurrentLinkedDeque<Map<String, Object>> deque, Map<String, Object> item) {
        deque.addFirst(item);
        while (deque.size() > MAX_RECENT_EVENTS) {
            deque.pollLast();
        }
    }

    private Map<String, Long> toLongMap(ConcurrentHashMap<String, AtomicLong> source) {
        Map<String, Long> copy = new LinkedHashMap<>();
        source.forEach((k, v) -> copy.put(k, v.get()));
        return copy;
    }
}
