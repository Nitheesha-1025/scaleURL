package com.scaleurl.observability;

import java.util.List;

public record PerformanceSnapshot(
        long requestCount,
        GaugeReading requestsPerSecond,
        String throughputBasis,
        GaugeReading averageResponseMillis,
        GaugeReading p95Millis,
        GaugeReading p99Millis,
        GaugeReading errorRate,
        List<StatusCount> statusCounts,
        long uptimeSeconds
) {
}
