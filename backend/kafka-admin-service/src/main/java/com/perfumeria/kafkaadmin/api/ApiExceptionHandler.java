package com.perfumeria.kafkaadmin.api;

import com.perfumeria.kafkaadmin.service.KafkaAdminOperationException;
import org.apache.kafka.common.KafkaException;
import org.apache.kafka.common.errors.GroupIdNotFoundException;
import org.apache.kafka.common.errors.InvalidConfigurationException;
import org.apache.kafka.common.errors.TopicExistsException;
import org.apache.kafka.common.errors.UnknownTopicOrPartitionException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException exception) {
        List<String> errors = exception.getBindingResult().getFieldErrors().stream()
            .map(error -> error.getField() + ": " + error.getDefaultMessage())
            .collect(Collectors.toList());
        exception.getBindingResult().getGlobalErrors().stream()
            .map(error -> error.getDefaultMessage())
            .forEach(errors::add);
        return ResponseEntity.badRequest().body(Map.of("error", "Parámetros inválidos", "details", errors));
    }

    @ExceptionHandler({IllegalArgumentException.class, InvalidConfigurationException.class})
    ResponseEntity<Map<String, String>> handleBadRequest(RuntimeException exception) {
        return ResponseEntity.badRequest().body(Map.of("error", exception.getMessage()));
    }

    @ExceptionHandler({UnknownTopicOrPartitionException.class, GroupIdNotFoundException.class})
    ResponseEntity<Map<String, String>> handleNotFound(RuntimeException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(Map.of("error", "Recurso no encontrado en Kafka: " + exception.getMessage()));
    }

    @ExceptionHandler(TopicExistsException.class)
    ResponseEntity<Map<String, String>> handleConflict(TopicExistsException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(Map.of("error", "El tópico ya existe en Kafka."));
    }

    @ExceptionHandler({KafkaException.class, KafkaAdminOperationException.class})
    ResponseEntity<Map<String, String>> handleKafkaUnavailable(RuntimeException exception) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(Map.of("error", "Kafka no pudo completar la operación administrativa."));
    }
}
