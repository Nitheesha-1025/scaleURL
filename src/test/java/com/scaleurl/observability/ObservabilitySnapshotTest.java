package com.scaleurl.observability;

import java.util.Properties;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

import static org.assertj.core.api.Assertions.assertThat;

class ObservabilitySnapshotTest {

    @Test
    void reportsLatencyAndErrorRateAfterRequests() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        HttpRequestMetrics metrics = new HttpRequestMetrics(registry);
        metrics.record(200, TimeUnit.MILLISECONDS.toNanos(10));
        metrics.record(500, TimeUnit.MILLISECONDS.toNanos(30));

        PerformanceSnapshot snapshot = PerformanceQuery.snapshot(metrics.timer(), registry, 10_000L);

        assertThat(snapshot.requestCount()).isEqualTo(2);
        assertThat(snapshot.throughputBasis()).isEqualTo("since_process_start");
        assertThat(snapshot.requestsPerSecond().available()).isTrue();
        assertThat(snapshot.requestsPerSecond().value()).isEqualTo(0.2);
        assertThat(snapshot.averageResponseMillis().available()).isTrue();
        assertThat(snapshot.p95Millis().available()).isTrue();
        assertThat(snapshot.p99Millis().available()).isTrue();
        assertThat(snapshot.errorRate().available()).isTrue();
        assertThat(snapshot.errorRate().value()).isEqualTo(0.5);
        assertThat(snapshot.statusCounts()).extracting(StatusCount::status).containsExactly("200", "500");
    }

    @Test
    void leavesRatesUnavailableWhenNoRequestsHaveBeenRecorded() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        HttpRequestMetrics metrics = new HttpRequestMetrics(registry);

        PerformanceSnapshot snapshot = PerformanceQuery.snapshot(metrics.timer(), registry, 10_000L);

        assertThat(snapshot.requestCount()).isZero();
        assertThat(snapshot.requestsPerSecond().available()).isTrue();
        assertThat(snapshot.requestsPerSecond().value()).isEqualTo(0.0);
        assertThat(snapshot.averageResponseMillis().available()).isFalse();
        assertThat(snapshot.p95Millis().value()).isNull();
        assertThat(snapshot.errorRate().available()).isFalse();
        assertThat(snapshot.errorRate().value()).isNull();
    }

    @Test
    void distinguishesMissingQueueAndRedisValuesFromZero() {
        assertThat(MetricParsing.queueProperty(null, "QUEUE_MESSAGE_COUNT").available()).isFalse();

        Properties empty = new Properties();
        assertThat(MetricParsing.queueProperty(empty, "QUEUE_MESSAGE_COUNT").available()).isFalse();

        Properties present = new Properties();
        present.put("QUEUE_MESSAGE_COUNT", 0);
        GaugeReading zero = MetricParsing.queueProperty(present, "QUEUE_MESSAGE_COUNT");
        assertThat(zero.available()).isTrue();
        assertThat(zero.value()).isEqualTo(0.0);

        Properties memory = new Properties();
        memory.setProperty("used_memory", "2048");
        assertThat(MetricParsing.redisUsedMemory(memory).value()).isEqualTo(2048d);
        assertThat(MetricParsing.redisUsedMemory(new Properties()).available()).isFalse();
        assertThat(MetricParsing.hitRatio(0, 0).available()).isFalse();
        assertThat(MetricParsing.hitRatio(3, 1).value()).isEqualTo(0.75);
    }
}
