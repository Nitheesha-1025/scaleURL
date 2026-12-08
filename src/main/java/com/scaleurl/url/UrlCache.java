package com.scaleurl.url;

import java.util.Optional;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import com.scaleurl.config.CacheProperties;

@Component
public class UrlCache {

    static final String KEY_PREFIX = "url:";

    private final StringRedisTemplate redis;
    private final CacheProperties properties;

    public UrlCache(StringRedisTemplate redis, CacheProperties properties) {
        this.redis = redis;
        this.properties = properties;
    }

    public Optional<String> get(String shortCode) {
        return Optional.ofNullable(redis.opsForValue().get(key(shortCode)));
    }

    public void put(String shortCode, String originalUrl) {
        redis.opsForValue().set(key(shortCode), originalUrl, properties.ttl());
    }

    static String key(String shortCode) {
        return KEY_PREFIX + shortCode;
    }
}
