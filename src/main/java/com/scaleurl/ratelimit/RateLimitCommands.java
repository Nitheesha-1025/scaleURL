package com.scaleurl.ratelimit;

/**
 * One atomic fixed-window update. The result is {@code [allowed, retryAfterSeconds]},
 * where {@code allowed} is {@code 1} or {@code 0}.
 */
public interface RateLimitCommands {

    long[] evaluate(String clientAddress, int limit, long windowSeconds);
}
