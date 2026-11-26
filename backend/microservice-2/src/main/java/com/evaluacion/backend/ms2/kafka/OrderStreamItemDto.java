package com.evaluacion.backend.ms2.kafka;

public record OrderStreamItemDto(
    Long productId,
    String name,
    String brand,
    Double price,
    Integer quantity
) {
}
