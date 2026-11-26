package com.perfumeria.kafkaadmin.api;

import com.perfumeria.kafkaadmin.service.KafkaAdminOperations;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(KafkaAdminController.class)
class KafkaAdminControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private KafkaAdminOperations kafkaAdminService;

    @Test
    void createTopic_withValidPayload_returns201() throws Exception {
        TopicSummaryResponse summary = new TopicSummaryResponse(
            "perfumeria.demo.events", 3, 3, List.of(), Map.of("retention.ms", "604800000")
        );
        when(kafkaAdminService.createTopic(any(TopicRequest.class))).thenReturn(summary);

        mockMvc.perform(post("/api/kafka/topics")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"perfumeria.demo.events\",\"partitions\":3,\"replicationFactor\":3,\"configs\":{\"retention.ms\":\"604800000\"}}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("perfumeria.demo.events"))
            .andExpect(jsonPath("$.partitions").value(3))
            .andExpect(jsonPath("$.replicationFactor").value(3));
    }

    @Test
    void createTopic_withReservedPrefix_returns400() throws Exception {
        mockMvc.perform(post("/api/kafka/topics")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"__consumer_offsets\",\"partitions\":3,\"replicationFactor\":3}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("Parámetros inválidos"));
    }

    @Test
    void updateTopicConfig_returns200() throws Exception {
        TopicSummaryResponse updated = new TopicSummaryResponse(
            "perfumeria.orders.events", 3, 3, List.of(), Map.of("retention.ms", "86400000")
        );
        when(kafkaAdminService.updateTopicConfig(eq("perfumeria.orders.events"), any())).thenReturn(updated);

        mockMvc.perform(put("/api/kafka/topics/perfumeria.orders.events/config")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"configs\":{\"retention.ms\":\"86400000\"}}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.configs['retention.ms']").value("86400000"));
    }

    @Test
    void deleteTopic_returns204() throws Exception {
        mockMvc.perform(delete("/api/kafka/topics/perfumeria.demo.events"))
            .andExpect(status().isNoContent());

        verify(kafkaAdminService).deleteTopic("perfumeria.demo.events");
    }

    @Test
    void describeConsumerGroup_returnsOffsetsAndLag() throws Exception {
        ConsumerGroupSummaryResponse group = new ConsumerGroupSummaryResponse(
            "perfumeria-orders-analytics-group",
            "STABLE",
            1,
            3,
            0L,
            List.of(new ConsumerGroupSummaryResponse.PartitionOffsetLag("perfumeria.orders.events", 0, 5, 5, 0))
        );
        when(kafkaAdminService.describeConsumerGroup("perfumeria-orders-analytics-group")).thenReturn(group);

        mockMvc.perform(get("/api/kafka/consumer-groups/perfumeria-orders-analytics-group"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.groupId").value("perfumeria-orders-analytics-group"))
            .andExpect(jsonPath("$.totalLag").value(0))
            .andExpect(jsonPath("$.offsets[0].currentOffset").value(5));
    }
}
