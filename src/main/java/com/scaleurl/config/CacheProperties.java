package com.scaleurl.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "scaleurl.cache")
public record CacheProperties(
        @DefaultValue("1h") Duration ttl
) {

    public CacheProperties {
        if (ttl == null || ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("scaleurl.cache.ttl must be positive");
        }
    }
}
