package com.scaleurl.analytics.publish;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClickPublishingConfigTest {

    @Test
    void executorQueueIsBoundedAndRejectsWhenFull() throws Exception {
        ThreadPoolTaskExecutor executor = ClickPublishingConfig.executor(new PublishExecutorProperties(2, 8, 1000));
        try {
            assertThat(executor.getThreadPoolExecutor().getQueue()).isInstanceOf(LinkedBlockingQueue.class);
            assertThat(executor.getThreadPoolExecutor().getQueue().remainingCapacity()).isEqualTo(1000);
            assertThat(executor.getThreadPoolExecutor().getRejectedExecutionHandler())
                    .isInstanceOf(ThreadPoolExecutor.AbortPolicy.class);
        } finally {
            executor.shutdown();
        }

        ThreadPoolTaskExecutor saturated = ClickPublishingConfig.executor(new PublishExecutorProperties(1, 1, 1));
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try {
            saturated.execute(() -> {
                started.countDown();
                await(release);
            });
            assertThat(started.await(2, TimeUnit.SECONDS)).isTrue();
            saturated.execute(() -> { });
            assertThatThrownBy(() -> saturated.execute(() -> { }))
                    .isInstanceOf(RejectedExecutionException.class);
            assertThat(saturated.getThreadPoolExecutor().getQueue().remainingCapacity()).isZero();
        } finally {
            release.countDown();
            saturated.shutdown();
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
