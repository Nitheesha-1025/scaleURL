package com.scaleurl.ratelimit;

import java.time.Duration;

public record RateLimitDecision(boolean allowed, Duration retryAfter) {

    public RateLimitDecision {
        retryAfter = retryAfter == null ? Duration.ZERO : retryAfter;
    }

    public static RateLimitDecision allow() {
        return new RateLimitDecision(true, Duration.ZERO);
    }
}
