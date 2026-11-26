package com.evaluacion.backend.bff;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/kafka")
@PreAuthorize("hasAuthority('SCOPE_Admin.Read')")
public class KafkaAdminProxyController {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final String kafkaAdminServiceUrl;

    public KafkaAdminProxyController(
            RestTemplate restTemplate,
            ObjectMapper objectMapper,
            @Value("${app.services.kafka-admin-url}") String kafkaAdminServiceUrl) {
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
        this.kafkaAdminServiceUrl = kafkaAdminServiceUrl;
    }

    @GetMapping("/topics")
    public ResponseEntity<Object> listTopics() {
        return forward("/topics", HttpMethod.GET, null);
    }

    @GetMapping("/topics/{name}")
    public ResponseEntity<Object> describeTopic(@PathVariable String name) {
        return forward("/topics/" + UriUtils.encodePathSegment(name, StandardCharsets.UTF_8), HttpMethod.GET, null);
    }

    @PostMapping("/topics")
    public ResponseEntity<Object> createTopic(@RequestBody Object request) {
        return forward("/topics", HttpMethod.POST, request);
    }

    @PutMapping("/topics/{name}/config")
    public ResponseEntity<Object> updateTopicConfig(@PathVariable String name, @RequestBody Object request) {
        return forward("/topics/" + UriUtils.encodePathSegment(name, StandardCharsets.UTF_8) + "/config", HttpMethod.PUT, request);
    }

    @DeleteMapping("/topics/{name}")
    public ResponseEntity<Object> deleteTopic(@PathVariable String name) {
        return forward("/topics/" + UriUtils.encodePathSegment(name, StandardCharsets.UTF_8), HttpMethod.DELETE, null);
    }

    @GetMapping("/consumer-groups")
    public ResponseEntity<Object> listConsumerGroups() {
        return forward("/consumer-groups", HttpMethod.GET, null);
    }

    @GetMapping("/consumer-groups/{groupId}")
    public ResponseEntity<Object> describeConsumerGroup(@PathVariable String groupId) {
        return forward("/consumer-groups/" + UriUtils.encodePathSegment(groupId, StandardCharsets.UTF_8), HttpMethod.GET, null);
    }

    private ResponseEntity<Object> forward(String path, HttpMethod method, Object body) {
        try {
            ResponseEntity<Object> downstream = restTemplate.exchange(
                kafkaAdminServiceUrl + path, method, new HttpEntity<>(body), Object.class);
            return ResponseEntity.status(downstream.getStatusCode()).body(downstream.getBody());
        } catch (RestClientResponseException exception) {
            Object errorBody;
            try {
                errorBody = objectMapper.readValue(exception.getResponseBodyAsByteArray(), Object.class);
            } catch (IOException parseException) {
                errorBody = Map.of("error", "Kafka admin rechazó la solicitud.");
            }
            return ResponseEntity.status(exception.getStatusCode()).body(errorBody);
        }
    }
}
