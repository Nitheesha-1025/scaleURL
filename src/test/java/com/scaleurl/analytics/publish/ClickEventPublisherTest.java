package com.scaleurl.analytics.publish;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import com.scaleurl.analytics.AnalyticsTopology;
import com.scaleurl.analytics.ClickEvent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ClickEventPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Test
    void publishesAfterTheCallerReturns() {
        AtomicReference<Runnable> task = new AtomicReference<>();
        ClickPublishMetrics metrics = new ClickPublishMetrics();
        ClickEventPublisher publisher = new ClickEventPublisher(rabbitTemplate, task::set, metrics);
        ClickEvent event = event();

        publisher.publish(event);

        verify(rabbitTemplate, never()).convertAndSend(
                anyString(),
                anyString(),
                any(),
                any(MessagePostProcessor.class)
        );

        task.get().run();

        ArgumentCaptor<MessagePostProcessor> processor = ArgumentCaptor.forClass(MessagePostProcessor.class);
        verify(rabbitTemplate).convertAndSend(
                eq(AnalyticsTopology.EXCHANGE),
                eq(AnalyticsTopology.ROUTING_KEY),
                eq(event),
                processor.capture()
        );
        Message message = MessageBuilder.withBody(new byte[0]).build();
        processor.getValue().postProcessMessage(message);
        assertThat(message.getMessageProperties().getDeliveryMode()).isEqualTo(MessageDeliveryMode.PERSISTENT);
    }

    @Test
    void brokerFailureDoesNotEscapeThePublisher() {
        ClickPublishMetrics metrics = new ClickPublishMetrics();
        ClickEventPublisher publisher = new ClickEventPublisher(rabbitTemplate, Runnable::run, metrics);
        doThrow(new AmqpException("broker down")).when(rabbitTemplate).convertAndSend(
                anyString(),
                anyString(),
                any(),
                any(MessagePostProcessor.class)
        );

        assertThatCode(() -> publisher.publish(event())).doesNotThrowAnyException();
        assertThat(metrics.publishFailed()).isEqualTo(1);
    }

    @Test
    void executorRejectionDoesNotEscapeThePublisher() {
        Executor executor = command -> {
            throw new RejectedExecutionException("full");
        };
        ClickPublishMetrics metrics = new ClickPublishMetrics();
        ClickEventPublisher publisher = new ClickEventPublisher(rabbitTemplate, executor, metrics);

        assertThatCode(() -> publisher.publish(event())).doesNotThrowAnyException();
        assertThat(metrics.dropped()).isEqualTo(1);
        verify(rabbitTemplate, never()).convertAndSend(
                anyString(),
                anyString(),
                any(),
                any(MessagePostProcessor.class)
        );
    }

    private static ClickEvent event() {
        return new ClickEvent(
                UUID.fromString("11111111-1111-1111-1111-111111111111"),
                "Ab3Xy9",
                Instant.parse("2026-10-30T12:00:00Z"),
                "ScaleURL-Test",
                "https://example.com/from",
                "203.0.113.9"
        );
    }
}
