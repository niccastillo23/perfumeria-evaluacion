package com.perfumeria.kafkaadmin.service;

import com.perfumeria.kafkaadmin.api.ConsumerGroupSummaryResponse;
import com.perfumeria.kafkaadmin.api.TopicRequest;
import com.perfumeria.kafkaadmin.api.TopicSummaryResponse;

import java.util.List;
import java.util.Map;

public interface KafkaAdminOperations {

    List<String> listTopics();

    TopicSummaryResponse describeTopic(String name);

    TopicSummaryResponse createTopic(TopicRequest request);

    TopicSummaryResponse updateTopicConfig(String name, Map<String, String> configs);

    void deleteTopic(String name);

    List<String> listConsumerGroups();

    ConsumerGroupSummaryResponse describeConsumerGroup(String groupId);
}
