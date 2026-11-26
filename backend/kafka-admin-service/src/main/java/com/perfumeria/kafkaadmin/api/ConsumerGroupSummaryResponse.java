package com.perfumeria.kafkaadmin.api;

import java.util.List;

public record ConsumerGroupSummaryResponse(
    String groupId,
    String state,
    int coordinatorId,
    int membersCount,
    long totalLag,
    List<PartitionOffsetLag> offsets
) {
    public record PartitionOffsetLag(
        String topic,
        int partition,
        long currentOffset,
        long endOffset,
        long lag
    ) {
    }
}
