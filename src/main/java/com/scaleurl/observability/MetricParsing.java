package com.scaleurl.observability;

import java.util.Properties;

final class MetricParsing {

    private MetricParsing() {
    }

    static GaugeReading queueProperty(Properties properties, String key) {
        if (properties == null) {
            return GaugeReading.unavailable("Queue was not found");
        }
        Object raw = properties.get(key);
        if (raw instanceof Number number) {
            return GaugeReading.of(number.doubleValue());
        }
        return GaugeReading.unavailable("Queue statistic was not returned");
    }

    static GaugeReading redisUsedMemory(Properties info) {
        if (info == null) {
            return GaugeReading.unavailable("Redis memory was not returned");
        }
        String raw = info.getProperty("used_memory");
        if (raw == null || raw.isBlank()) {
            return GaugeReading.unavailable("Redis did not report used_memory");
        }
        try {
            return GaugeReading.of(Double.parseDouble(raw.trim()));
        } catch (NumberFormatException ex) {
            return GaugeReading.unavailable("Redis used_memory was not a number");
        }
    }

    static GaugeReading hitRatio(long hits, long misses) {
        long lookups = hits + misses;
        if (lookups == 0L) {
            return GaugeReading.unavailable("No cache lookups have been recorded");
        }
        return GaugeReading.of((double) hits / lookups);
    }
}
