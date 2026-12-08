package com.scaleurl.observability;

public record QueueSnapshot(
        GaugeReading messageCount,
        GaugeReading consumerCount
) {
}
