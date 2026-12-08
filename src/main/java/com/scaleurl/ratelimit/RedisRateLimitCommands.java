package com.scaleurl.ratelimit;

import java.util.List;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

@Component
public class RedisRateLimitCommands implements RateLimitCommands {

    /**
     * Fixed window. {@code INCR} and the limit check run in one script, so concurrent callers
     * cannot each read a stale count and all pass. The TTL is set only when the key is created.
     * A missing TTL is repaired inside the same script. The reply is {@code allowed:ttlSeconds}.
     */
    static final String SCRIPT = """
            local current = redis.call('INCR', KEYS[1])
            local window = tonumber(ARGV[2])
            if current == 1 then
                redis.call('EXPIRE', KEYS[1], window)
            end
            local ttl = redis.call('TTL', KEYS[1])
            if ttl < 1 then
                redis.call('EXPIRE', KEYS[1], window)
                ttl = window
            end
            local limit = tonumber(ARGV[1])
            if current > limit then
                return '0:' .. ttl
            end
            return '1:' .. ttl
            """;

    static final String KEY_PREFIX = "ratelimit:create:";

    private static final DefaultRedisScript<String> REDIS_SCRIPT = new DefaultRedisScript<>();

    static {
        REDIS_SCRIPT.setScriptText(SCRIPT);
        REDIS_SCRIPT.setResultType(String.class);
    }

    private final StringRedisTemplate redis;

    public RedisRateLimitCommands(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public long[] evaluate(String clientAddress, int limit, long windowSeconds) {
        String raw = redis.execute(
                REDIS_SCRIPT,
                List.of(KEY_PREFIX + clientAddress),
                Integer.toString(limit),
                Long.toString(windowSeconds)
        );
        return parse(raw);
    }

    static long[] parse(String raw) {
        if (raw == null) {
            throw new IllegalStateException("Rate limit result was unusable");
        }
        int colon = raw.indexOf(':');
        if (colon <= 0 || colon == raw.length() - 1) {
            throw new IllegalStateException("Rate limit result was unusable");
        }
        long allowed;
        long ttl;
        try {
            allowed = Long.parseLong(raw.substring(0, colon));
            ttl = Long.parseLong(raw.substring(colon + 1));
        } catch (NumberFormatException ex) {
            throw new IllegalStateException("Rate limit result was unusable");
        }
        if ((allowed != 0L && allowed != 1L) || ttl < 1L) {
            throw new IllegalStateException("Rate limit result was unusable");
        }
        return new long[] {allowed, ttl};
    }
}
