package com.scaleurl.url;

import java.time.Duration;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import com.scaleurl.config.CacheProperties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UrlCacheTest {

    @Mock
    private StringRedisTemplate redis;

    @Mock
    private ValueOperations<String, String> values;

    private UrlCache urlCache;

    @BeforeEach
    void setUp() {
        urlCache = new UrlCache(redis, new CacheProperties(Duration.ofHours(1)));
    }

    @Test
    void readsOriginalUrlFromUrlKey() {
        when(redis.opsForValue()).thenReturn(values);
        when(values.get("url:Ab3Xy9")).thenReturn("https://example.com/page");

        assertThat(urlCache.get("Ab3Xy9")).contains("https://example.com/page");
    }

    @Test
    void returnsEmptyWhenKeyIsAbsent() {
        when(redis.opsForValue()).thenReturn(values);
        when(values.get("url:Ab3Xy9")).thenReturn(null);

        assertThat(urlCache.get("Ab3Xy9")).isEqualTo(Optional.empty());
    }

    @Test
    void storesOriginalUrlWithConfiguredTtl() {
        when(redis.opsForValue()).thenReturn(values);

        urlCache.put("Ab3Xy9", "https://example.com/page");

        verify(values).set("url:Ab3Xy9", "https://example.com/page", Duration.ofHours(1));
    }

    @Test
    void readFailurePropagatesSoTheCallerCanUsePostgreSQL() {
        when(redis.opsForValue()).thenThrow(new RedisConnectionFailureException("redis down"));

        assertThatCode(() -> urlCache.get("Ab3Xy9"))
                .isInstanceOf(RedisConnectionFailureException.class);
    }

    @Test
    void writeFailurePropagatesSoTheCallerCanIgnoreIt() {
        when(redis.opsForValue()).thenReturn(values);
        doThrow(new RedisConnectionFailureException("redis down"))
                .when(values).set("url:Ab3Xy9", "https://example.com/page", Duration.ofHours(1));

        assertThatCode(() -> urlCache.put("Ab3Xy9", "https://example.com/page"))
                .isInstanceOf(RedisConnectionFailureException.class);
    }
}
