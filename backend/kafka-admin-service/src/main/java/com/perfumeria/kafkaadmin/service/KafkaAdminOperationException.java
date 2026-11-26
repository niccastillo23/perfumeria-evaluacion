package com.perfumeria.kafkaadmin.service;

public class KafkaAdminOperationException extends RuntimeException {

    public KafkaAdminOperationException(String message, Throwable cause) {
        super(message, cause);
    }
}
