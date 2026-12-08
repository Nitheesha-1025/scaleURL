package com.scaleurl.observability;

import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

@Component
public class HttpRequestMetrics {

    private final Timer timer;
    private final MeterRegistry registry;

    public HttpRequestMetrics(MeterRegistry registry) {
        this.registry = registry;
        this.timer = Timer.builder("scaleurl.http.requests")
                .description("Application HTTP requests recorded for the dashboard")
                .publishPercentiles(0.95, 0.99)
                .register(registry);
    }

    public void record(int status, long nanos) {
        timer.record(nanos, java.util.concurrent.TimeUnit.NANOSECONDS);
        Counter.builder("scaleurl.http.responses")
                .tag("status", Integer.toString(status))
                .register(registry)
                .increment();
    }

    Timer timer() {
        return timer;
    }
}
