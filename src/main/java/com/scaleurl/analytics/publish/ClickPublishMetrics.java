package com.scaleurl.analytics.publish;

import java.util.concurrent.atomic.LongAdder;

import org.springframework.stereotype.Component;

@Component
public class ClickPublishMetrics {

    private final LongAdder queued = new LongAdder();
    private final LongAdder published = new LongAdder();
    private final LongAdder dropped = new LongAdder();
    private final LongAdder publishFailed = new LongAdder();

    public void recordQueued() {
        queued.increment();
    }

    public void recordPublished() {
        published.increment();
    }

    public void recordDropped() {
        dropped.increment();
    }

    public void recordPublishFailed() {
        publishFailed.increment();
    }

    public long queued() {
        return queued.sum();
    }

    public long published() {
        return published.sum();
    }

    public long dropped() {
        return dropped.sum();
    }

    public long publishFailed() {
        return publishFailed.sum();
    }
}
