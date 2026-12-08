package com.scaleurl.ratelimit;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class RedisRateLimiter implements RateLimiter {

    private static final Logger log = LoggerFactory.getLogger(RedisRateLimiter.class);

    private final RateLimitCommands commands;
    private final RateLimitProperties properties;

    public RedisRateLimiter(RateLimitCommands commands, RateLimitProperties properties) {
        this.commands = commands;
        this.properties = properties;
    }

    @Override
    public RateLimitDecision acquire(String clientAddress) {
        try {
            long[] result = commands.evaluate(
                    clientAddress,
                    properties.requests(),
                    properties.window().toSeconds()
            );
            return new RateLimitDecision(result[0] == 1L, Duration.ofSeconds(result[1]));
        } catch (RuntimeException ex) {
            log.warn(
                    "event=rate_limit_unavailable failOpen={} exception={}",
                    properties.failOpen(),
                    ex.getClass().getSimpleName()
            );
            if (properties.failOpen()) {
                return RateLimitDecision.allow();
            }
            throw new RateLimitUnavailableException();
        }
    }
}
