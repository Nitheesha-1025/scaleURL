package com.scaleurl.url;

import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

@Component
public class CacheMetrics {

    private final Counter hits;
    private final Counter misses;
    private final Counter errors;

    public CacheMetrics(MeterRegistry registry) {
        this.hits = Counter.builder("scaleurl.cache.lookups")
                .description("Redirect cache lookups")
                .tag("result", "hit")
                .register(registry);
        this.misses = Counter.builder("scaleurl.cache.lookups")
                .description("Redirect cache lookups")
                .tag("result", "miss")
                .register(registry);
        this.errors = Counter.builder("scaleurl.cache.lookups")
                .description("Redirect cache lookups")
                .tag("result", "error")
                .register(registry);
    }

    public void recordHit() {
        hits.increment();
    }

    public void recordMiss() {
        misses.increment();
    }

    public void recordError() {
        errors.increment();
    }

    public long hits() {
        return Math.round(hits.count());
    }

    public long misses() {
        return Math.round(misses.count());
    }

    public long errors() {
        return Math.round(errors.count());
    }
}
