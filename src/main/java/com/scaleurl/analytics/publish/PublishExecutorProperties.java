package com.scaleurl.analytics.publish;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "scaleurl.analytics.publish")
public record PublishExecutorProperties(
        @DefaultValue("2") int corePoolSize,
        @DefaultValue("8") int maxPoolSize,
        @DefaultValue("1000") int queueCapacity
) {

    public PublishExecutorProperties {
        if (corePoolSize < 1) {
            throw new IllegalArgumentException("scaleurl.analytics.publish.core-pool-size must be at least 1");
        }
        if (maxPoolSize < corePoolSize) {
            throw new IllegalArgumentException("scaleurl.analytics.publish.max-pool-size must be at least the core size");
        }
        if (queueCapacity < 1) {
            throw new IllegalArgumentException("scaleurl.analytics.publish.queue-capacity must be at least 1");
        }
    }
}
