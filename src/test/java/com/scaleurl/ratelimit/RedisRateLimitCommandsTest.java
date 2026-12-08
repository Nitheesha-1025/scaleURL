package com.scaleurl.ratelimit;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RedisRateLimitCommandsTest {

    @Mock
    private StringRedisTemplate redis;

    @Test
    void scriptIncrementsAndChecksTheLimitInOneOperation() {
        assertThat(RedisRateLimitCommands.SCRIPT)
                .contains("redis.call('INCR', KEYS[1])")
                .contains("redis.call('EXPIRE', KEYS[1], window)")
                .contains("current > limit")
                .doesNotContain("redis.call('GET'");
        assertThat(RedisRateLimitCommands.SCRIPT.indexOf("INCR"))
                .isLessThan(RedisRateLimitCommands.SCRIPT.indexOf("current > limit"));
    }

    @Test
    void evaluatesTheScriptOnceForTheClientKey() {
        doReturn("0:17").when(redis).execute(any(RedisScript.class), anyList(), any(), any());

        long[] result = new RedisRateLimitCommands(redis).evaluate("203.0.113.8", 10, 60);

        assertThat(result).containsExactly(0L, 17L);
        verify(redis, times(1)).execute(
                any(RedisScript.class),
                eq(List.of("ratelimit:create:203.0.113.8")),
                eq("10"),
                eq("60")
        );
    }

    @Test
    void parsesAllowAndDenyReplies() {
        assertThat(RedisRateLimitCommands.parse("1:60")).containsExactly(1L, 60L);
        assertThat(RedisRateLimitCommands.parse("0:9")).containsExactly(0L, 9L);
        assertThatThrownBy(() -> RedisRateLimitCommands.parse("nope"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Rate limit result was unusable");
        assertThatThrownBy(() -> RedisRateLimitCommands.parse(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Rate limit result was unusable");
    }
}
