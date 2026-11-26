package com.perfumeria.kafkaadmin.api;

import java.util.List;
import java.util.Map;

public record TopicSummaryResponse(
    String name,
    int partitions,
    int replicationFactor,
    List<PartitionDetail> partitionDetails,
    Map<String, String> configs
) {
    public record PartitionDetail(
        int partition,
        int leader,
        List<Integer> replicas,
        List<Integer> inSyncReplicas
    ) {
    }
}
