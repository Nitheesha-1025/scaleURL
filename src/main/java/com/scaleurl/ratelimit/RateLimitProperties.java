package com.scaleurl.ratelimit;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "scaleurl.rate-limit")
public record RateLimitProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("10") int requests,
        @DefaultValue("60s") Duration window,
        @DefaultValue("true") boolean failOpen,
        @DefaultValue("") String trustedProxies
) {

    public RateLimitProperties {
        if (requests < 1) {
            throw new IllegalArgumentException("scaleurl.rate-limit.requests must be at least 1");
        }
        if (window == null || window.compareTo(Duration.ofSeconds(1)) < 0) {
            throw new IllegalArgumentException("scaleurl.rate-limit.window must be at least 1 second");
        }
        trustedProxies = trustedProxies == null ? "" : trustedProxies.trim();
        for (String proxy : addresses(trustedProxies)) {
            if (!ClientAddresses.isLiteral(proxy)) {
                throw new IllegalArgumentException("scaleurl.rate-limit.trusted-proxies must contain IP literals");
            }
        }
    }

    public List<String> trustedProxyAddresses() {
        return addresses(trustedProxies);
    }

    private static List<String> addresses(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .map(ClientAddresses::canonicalize)
                .toList();
    }
}
