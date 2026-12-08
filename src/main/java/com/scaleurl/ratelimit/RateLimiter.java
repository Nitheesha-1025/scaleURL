package com.scaleurl.ratelimit;

public interface RateLimiter {

    RateLimitDecision acquire(String clientAddress);
}
