package com.perfumeria.kafkaadmin.api;

import com.perfumeria.kafkaadmin.service.KafkaAdminOperations;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/kafka")
public class KafkaAdminController {

    private final KafkaAdminOperations kafkaAdminService;

    public KafkaAdminController(KafkaAdminOperations kafkaAdminService) {
        this.kafkaAdminService = kafkaAdminService;
    }

    @GetMapping("/topics")
    public ResponseEntity<Map<String, Object>> listTopics() {
        List<String> topics = kafkaAdminService.listTopics();
        return ResponseEntity.ok(Map.of("topics", topics, "count", topics.size()));
    }

    @GetMapping("/topics/{name}")
    public ResponseEntity<TopicSummaryResponse> describeTopic(@PathVariable String name) {
        return ResponseEntity.ok(kafkaAdminService.describeTopic(name));
    }

    @PostMapping("/topics")
    public ResponseEntity<TopicSummaryResponse> createTopic(@Valid @RequestBody TopicRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(kafkaAdminService.createTopic(request));
    }

    @PutMapping("/topics/{name}/config")
    public ResponseEntity<TopicSummaryResponse> updateTopicConfig(
            @PathVariable String name,
            @Valid @RequestBody TopicConfigUpdateRequest request) {
        return ResponseEntity.ok(kafkaAdminService.updateTopicConfig(name, request.configs()));
    }

    @DeleteMapping("/topics/{name}")
    public ResponseEntity<Void> deleteTopic(@PathVariable String name) {
        kafkaAdminService.deleteTopic(name);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/consumer-groups")
    public ResponseEntity<Map<String, Object>> listConsumerGroups() {
        List<String> groups = kafkaAdminService.listConsumerGroups();
        return ResponseEntity.ok(Map.of("consumerGroups", groups, "count", groups.size()));
    }

    @GetMapping("/consumer-groups/{groupId}")
    public ResponseEntity<ConsumerGroupSummaryResponse> describeConsumerGroup(@PathVariable String groupId) {
        return ResponseEntity.ok(kafkaAdminService.describeConsumerGroup(groupId));
    }
}
