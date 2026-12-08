package com.scaleurl.analytics;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "scaleurl.analytics")
public record AnalyticsProperties(
        @DefaultValue("3") int retryMaxAttempts,
        @DefaultValue("1s") Duration retryInitialInterval,
        @DefaultValue("2.0") double retryMultiplier,
        @DefaultValue("10s") Duration retryMaxInterval
) {

    public AnalyticsProperties {
        if (retryMaxAttempts < 1) {
            throw new IllegalArgumentException("scaleurl.analytics.retry-max-attempts must be at least 1");
        }
        if (retryInitialInterval == null || retryInitialInterval.isZero() || retryInitialInterval.isNegative()) {
            throw new IllegalArgumentException("scaleurl.analytics.retry-initial-interval must be positive");
        }
        if (retryMultiplier < 1.0d) {
            throw new IllegalArgumentException("scaleurl.analytics.retry-multiplier must be at least 1");
        }
        if (retryMaxInterval == null || retryMaxInterval.compareTo(retryInitialInterval) < 0) {
            throw new IllegalArgumentException("scaleurl.analytics.retry-max-interval must be at least the initial interval");
        }
    }
}
