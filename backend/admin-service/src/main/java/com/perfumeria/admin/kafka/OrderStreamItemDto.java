package com.perfumeria.admin.kafka;

public record OrderStreamItemDto(
    Long productId,
    String name,
    String brand,
    Double price,
    Integer quantity
) {
}
