package com.scaleurl.observability;

import java.time.Instant;
import java.util.List;

public record ExperimentSummary(
        String scenario,
        Instant finishedAt,
        Integer virtualUsers,
        Long durationMillis,
        Long totalRequests,
        Double requestsPerSecond,
        Double averageLatencyMillis,
        Double p95LatencyMillis,
        Double p99LatencyMillis,
        Double errorRate,
        Long successfulRequests,
        Long failedRequests
) {
}
