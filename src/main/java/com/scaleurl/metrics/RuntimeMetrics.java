package com.scaleurl.metrics;

import java.util.concurrent.ThreadPoolExecutor;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import com.scaleurl.analytics.publish.ClickPublishMetrics;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;

@Configuration
public class RuntimeMetrics {

    public RuntimeMetrics(
            MeterRegistry registry,
            ClickPublishMetrics metrics,
            @Qualifier("clickEventExecutor") ThreadPoolTaskExecutor executor
    ) {
        Gauge.builder("scaleurl.analytics.events", metrics, value -> value.queued())
                .description("Click events accepted by the publish executor")
                .tag("state", "queued")
                .register(registry);
        Gauge.builder("scaleurl.analytics.events", metrics, value -> value.published())
                .description("Click events accepted by RabbitMQ")
                .tag("state", "published")
                .register(registry);
        Gauge.builder("scaleurl.analytics.events", metrics, value -> value.dropped())
                .description("Click events rejected because the publish queue was full")
                .tag("state", "dropped")
                .register(registry);
        Gauge.builder("scaleurl.analytics.events", metrics, value -> value.publishFailed())
                .description("Click events the broker did not accept")
                .tag("state", "publish_failed")
                .register(registry);
        Gauge.builder("scaleurl.analytics.executor.queue.size", executor, RuntimeMetrics::queueSize)
                .description("Click events waiting in the in-memory publish queue")
                .register(registry);
        Gauge.builder("scaleurl.analytics.executor.queue.remaining", executor, RuntimeMetrics::remainingCapacity)
                .description("Free slots in the in-memory publish queue")
                .register(registry);
        Gauge.builder("scaleurl.analytics.executor.active", executor, RuntimeMetrics::activeThreads)
                .description("Publish threads currently sending to RabbitMQ")
                .register(registry);
    }

    private static double queueSize(ThreadPoolTaskExecutor executor) {
        return pool(executor).getQueue().size();
    }

    private static double remainingCapacity(ThreadPoolTaskExecutor executor) {
        return pool(executor).getQueue().remainingCapacity();
    }

    private static double activeThreads(ThreadPoolTaskExecutor executor) {
        return pool(executor).getActiveCount();
    }

    private static ThreadPoolExecutor pool(ThreadPoolTaskExecutor executor) {
        return executor.getThreadPoolExecutor();
    }
}
