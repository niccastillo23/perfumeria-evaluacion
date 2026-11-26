package com.perfumeria.kafkaadmin.api;

import jakarta.validation.constraints.NotEmpty;

import java.util.Map;

public record TopicConfigUpdateRequest(
    @NotEmpty(message = "Debe especificar al menos una propiedad de configuración para actualizar.")
    Map<String, String> configs
) {
}
