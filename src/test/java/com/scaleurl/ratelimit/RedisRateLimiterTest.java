package com.scaleurl.ratelimit;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.slf4j.LoggerFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RedisRateLimiterTest {

    @Test
    void allowsRequestsInsideTheWindow() {
        RedisRateLimiter limiter = limiter(2, Duration.ofSeconds(60), true, clockAt("2026-10-30T00:00:00Z"));

        RateLimitDecision first = limiter.acquire("203.0.113.10");
        RateLimitDecision second = limiter.acquire("203.0.113.10");

        assertThat(first.allowed()).isTrue();
        assertThat(second.allowed()).isTrue();
        assertThat(first.retryAfter()).isEqualTo(Duration.ofSeconds(60));
    }

    @Test
    void rejectsTheRequestThatExceedsTheLimit() {
        RedisRateLimiter limiter = limiter(2, Duration.ofSeconds(60), true, clockAt("2026-10-30T00:00:00Z"));
        limiter.acquire("203.0.113.10");
        limiter.acquire("203.0.113.10");

        RateLimitDecision decision = limiter.acquire("203.0.113.10");

        assertThat(decision.allowed()).isFalse();
        assertThat(decision.retryAfter()).isEqualTo(Duration.ofSeconds(60));
    }

    @Test
    void expiredWindowStartsANewCounter() {
        MutableClock clock = new MutableClock(Instant.parse("2026-10-30T00:00:00Z"));
        RedisRateLimiter limiter = limiter(1, Duration.ofSeconds(60), true, clock);
        limiter.acquire("203.0.113.10");
        assertThat(limiter.acquire("203.0.113.10").allowed()).isFalse();

        clock.advance(Duration.ofSeconds(59));
        assertThat(limiter.acquire("203.0.113.10").allowed()).isFalse();

        clock.advance(Duration.ofSeconds(1));
        RateLimitDecision nextWindow = limiter.acquire("203.0.113.10");

        assertThat(nextWindow.allowed()).isTrue();
        assertThat(nextWindow.retryAfter()).isEqualTo(Duration.ofSeconds(60));
    }

    @Test
    void concurrentCallsShareOneAtomicCounter() throws Exception {
        MemoryRateLimitCommands memory = new MemoryRateLimitCommands(clockAt("2026-10-30T00:00:00Z"));
        AtomicInteger evaluations = new AtomicInteger();
        RedisRateLimiter limiter = new RedisRateLimiter((address, limit, windowSeconds) -> {
            evaluations.incrementAndGet();
            return memory.evaluate(address, limit, windowSeconds);
        }, properties(10, Duration.ofSeconds(60), true));
        int callers = 40;
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger allowed = new AtomicInteger();
        try {
            for (int index = 0; index < callers; index++) {
                pool.submit(() -> {
                    await(start);
                    if (limiter.acquire("203.0.113.10").allowed()) {
                        allowed.incrementAndGet();
                    }
                });
            }
            start.countDown();
        } finally {
            pool.shutdown();
        }
        assertThat(pool.awaitTermination(5, TimeUnit.SECONDS)).isTrue();
        assertThat(evaluations).hasValue(callers);
        assertThat(allowed).hasValue(10);
    }

    @Test
    void eachClientAddressHasItsOwnCounter() {
        RedisRateLimiter limiter = limiter(1, Duration.ofSeconds(60), true, clockAt("2026-10-30T00:00:00Z"));

        assertThat(limiter.acquire("203.0.113.10").allowed()).isTrue();
        assertThat(limiter.acquire("203.0.113.10").allowed()).isFalse();
        assertThat(limiter.acquire("203.0.113.11").allowed()).isTrue();
        assertThat(limiter.acquire("198.51.100.8").allowed()).isTrue();
    }

    @Test
    void redisOutageAllowsTheRequestWhenFailOpen() {
        Logger logger = (Logger) LoggerFactory.getLogger(RedisRateLimiter.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        RedisRateLimiter limiter = new RedisRateLimiter((address, limit, windowSeconds) -> {
            throw new RedisConnectionFailureException("Unable to connect to 127.0.0.1:6379");
        }, properties(10, Duration.ofSeconds(60), true));
        try {
            assertThat(limiter.acquire("203.0.113.10").allowed()).isTrue();
        } finally {
            logger.detachAppender(appender);
        }
        assertThat(appender.list).singleElement().satisfies(event -> assertThat(event.getFormattedMessage())
                .contains("event=rate_limit_unavailable")
                .contains("failOpen=true")
                .contains("exception=RedisConnectionFailureException")
                .doesNotContain("127.0.0.1")
                .doesNotContain("Unable to connect"));
    }

    @Test
    void redisOutageRejectsWithoutInfrastructureDetailsWhenFailClosed() {
        RedisRateLimiter limiter = new RedisRateLimiter((address, limit, windowSeconds) -> {
            throw new RedisConnectionFailureException("Unable to connect to 127.0.0.1:6379");
        }, properties(10, Duration.ofSeconds(60), false));

        assertThatThrownBy(() -> limiter.acquire("203.0.113.10"))
                .isInstanceOf(RateLimitUnavailableException.class)
                .hasMessage("The request could not be completed")
                .hasNoCause();
    }

    private static RedisRateLimiter limiter(int requests, Duration window, boolean failOpen, Clock clock) {
        return new RedisRateLimiter(new MemoryRateLimitCommands(clock), properties(requests, window, failOpen));
    }

    private static RateLimitProperties properties(int requests, Duration window, boolean failOpen) {
        return new RateLimitProperties(true, requests, window, failOpen, "");
    }

    private static Clock clockAt(String instant) {
        return Clock.fixed(Instant.parse(instant), ZoneOffset.UTC);
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ex);
        }
    }

    /**
     * In-process stand-in for the Redis script. One synchronized evaluation is one atomic window update.
     */
    private static final class MemoryRateLimitCommands implements RateLimitCommands {

        private final Clock clock;
        private final Map<String, long[]> windows = new HashMap<>();

        private MemoryRateLimitCommands(Clock clock) {
            this.clock = clock;
        }

        @Override
        public synchronized long[] evaluate(String clientAddress, int limit, long windowSeconds) {
            long now = clock.instant().getEpochSecond();
            long[] window = windows.get(clientAddress);
            if (window == null || window[1] <= now) {
                window = new long[] {0L, now + windowSeconds};
                windows.put(clientAddress, window);
            }
            window[0]++;
            long ttl = window[1] - now;
            if (ttl < 1L) {
                ttl = windowSeconds;
            }
            return new long[] {window[0] > limit ? 0L : 1L, ttl};
        }
    }

    private static final class MutableClock extends Clock {

        private Instant now;

        private MutableClock(Instant now) {
            this.now = now;
        }

        private void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
