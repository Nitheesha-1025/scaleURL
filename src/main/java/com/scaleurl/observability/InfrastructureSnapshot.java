package com.scaleurl.observability;

public record InfrastructureSnapshot(
        long cacheHits,
        long cacheMisses,
        long cacheErrors,
        GaugeReading cacheHitRatio,
        GaugeReading redisUsedBytes,
        GaugeReading messagesPublished,
        String publishedBasis,
        GaugeReading messagesConsumed,
        QueueSnapshot clickQueue,
        QueueSnapshot deadLetterQueue,
        GaugeReading poolActive,
        GaugeReading poolIdle,
        GaugeReading poolWaiting,
        String databaseName,
        String databaseVersion,
        boolean databaseAvailable,
        String databaseDetail,
        GaugeReading eventsProcessed,
        String eventsProcessedBasis,
        GaugeReading processingFailures,
        GaugeReading processingLatencyMillis
) {
}
