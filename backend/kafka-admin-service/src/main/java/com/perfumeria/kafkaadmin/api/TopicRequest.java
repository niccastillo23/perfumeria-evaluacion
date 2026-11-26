package com.perfumeria.kafkaadmin.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.util.Map;

public record TopicRequest(
    @NotBlank(message = "El nombre del tópico es obligatorio.")
    @Pattern(
        regexp = "^(?!__)[a-zA-Z0-9._-]{3,120}$",
        message = "El nombre del tópico contiene caracteres inválidos o usa el prefijo reservado '__'."
    )
    String name,

    @Min(value = 1, message = "El número de particiones debe ser al menos 1.")
    @Max(value = 64, message = "El número de particiones no puede superar 64.")
    int partitions,

    @Min(value = 1, message = "El factor de replicación debe ser al menos 1.")
    @Max(value = 3, message = "El factor de replicación no puede superar 3 en este clúster.")
    short replicationFactor,

    Map<String, String> configs
) {
}
