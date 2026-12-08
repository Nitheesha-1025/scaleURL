package com.scaleurl.observability;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.distribution.ValueAtPercentile;

@Component
public class PerformanceQuery {

    static final String THROUGHPUT_BASIS = "since_process_start";

    private final MeterRegistry registry;
    private final HttpRequestMetrics metrics;

    public PerformanceQuery(MeterRegistry registry, HttpRequestMetrics metrics) {
        this.registry = registry;
        this.metrics = metrics;
    }

    public PerformanceSnapshot snapshot() {
        long uptimeMillis = java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime();
        return snapshot(metrics.timer(), registry, uptimeMillis);
    }

    static PerformanceSnapshot snapshot(Timer timer, MeterRegistry registry, long uptimeMillis) {
        long requestCount = Math.round(timer.count());
        List<StatusCount> statuses = statuses(registry);
        long errors = statuses.stream()
                .filter(status -> statusCode(status.status()) >= 500)
                .mapToLong(StatusCount::count)
                .sum();
        return new PerformanceSnapshot(
                requestCount,
                requestsPerSecond(requestCount, uptimeMillis),
                THROUGHPUT_BASIS,
                latency(requestCount, timer.mean(TimeUnit.MILLISECONDS)),
                latency(requestCount, percentile(timer, 0.95)),
                latency(requestCount, percentile(timer, 0.99)),
                errorRate(requestCount, errors),
                statuses,
                Math.max(0L, uptimeMillis / 1000L)
        );
    }

    private static List<StatusCount> statuses(MeterRegistry registry) {
        List<StatusCount> counts = new ArrayList<>();
        for (Counter counter : registry.find("scaleurl.http.responses").counters()) {
            String status = counter.getId().getTag("status");
            if (status != null) {
                counts.add(new StatusCount(status, Math.round(counter.count())));
            }
        }
        counts.sort(Comparator.comparingInt(status -> statusCode(status.status())));
        return List.copyOf(counts);
    }

    private static double percentile(Timer timer, double wanted) {
        for (ValueAtPercentile value : timer.takeSnapshot().percentileValues()) {
            if (Math.abs(value.percentile() - wanted) < 0.0001) {
                return value.value(TimeUnit.MILLISECONDS);
            }
        }
        return Double.NaN;
    }

    private static GaugeReading requestsPerSecond(long requestCount, long uptimeMillis) {
        if (uptimeMillis <= 0L) {
            return GaugeReading.unavailable("Process uptime is not available");
        }
        return GaugeReading.of(requestCount / (uptimeMillis / 1000.0));
    }

    private static GaugeReading latency(long requestCount, double millis) {
        if (requestCount == 0L || Double.isNaN(millis)) {
            return GaugeReading.unavailable("No requests have been recorded");
        }
        return GaugeReading.of(millis);
    }

    private static GaugeReading errorRate(long requestCount, long errors) {
        if (requestCount == 0L) {
            return GaugeReading.unavailable("No requests have been recorded");
        }
        return GaugeReading.of((double) errors / requestCount);
    }

    private static int statusCode(String status) {
        try {
            return Integer.parseInt(status);
        } catch (NumberFormatException ex) {
            return Integer.MAX_VALUE;
        }
    }
}
