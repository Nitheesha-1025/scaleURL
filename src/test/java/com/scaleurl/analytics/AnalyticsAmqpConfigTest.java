package com.scaleurl.analytics;

import java.time.Duration;

import org.aopalliance.intercept.MethodInvocation;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AnalyticsAmqpConfigTest {

    private final AnalyticsAmqpConfig config = new AnalyticsAmqpConfig();

    @Test
    void declaresDurableRoutingAndADeadLetterQueue() {
        DirectExchange exchange = config.clickExchange();
        Queue queue = config.clickQueue();
        Binding binding = config.clickBinding(queue, exchange);
        DirectExchange deadLetterExchange = config.clickDeadLetterExchange();
        Queue deadLetterQueue = config.clickDeadLetterQueue();
        Binding deadLetterBinding = config.clickDeadLetterBinding(deadLetterQueue, deadLetterExchange);

        assertThat(exchange.getName()).isEqualTo(AnalyticsTopology.EXCHANGE);
        assertThat(exchange.isDurable()).isTrue();
        assertThat(exchange.isAutoDelete()).isFalse();
        assertThat(queue.getName()).isEqualTo(AnalyticsTopology.QUEUE);
        assertThat(queue.isDurable()).isTrue();
        assertThat(queue.getArguments())
                .containsEntry("x-dead-letter-exchange", AnalyticsTopology.DEAD_LETTER_EXCHANGE)
                .containsEntry("x-dead-letter-routing-key", AnalyticsTopology.DEAD_LETTER_ROUTING_KEY);
        assertThat(binding.getRoutingKey()).isEqualTo(AnalyticsTopology.ROUTING_KEY);
        assertThat(deadLetterExchange.getName()).isEqualTo(AnalyticsTopology.DEAD_LETTER_EXCHANGE);
        assertThat(deadLetterExchange.isDurable()).isTrue();
        assertThat(deadLetterQueue.getName()).isEqualTo(AnalyticsTopology.DEAD_LETTER_QUEUE);
        assertThat(deadLetterQueue.isDurable()).isTrue();
        assertThat(deadLetterBinding.getRoutingKey()).isEqualTo(AnalyticsTopology.DEAD_LETTER_ROUTING_KEY);
        assertThat(config.rabbitAdmin(mock(ConnectionFactory.class))).isInstanceOf(RabbitAdmin.class);
    }

    @Test
    void retriesAFailureThenRejectsItForDeadLetterRouting() throws Throwable {
        AnalyticsProperties properties = new AnalyticsProperties(3, Duration.ofMillis(1), 1.0d, Duration.ofMillis(1));
        MethodInvocation invocation = failingInvocation(new IllegalStateException("db down"));

        assertThatThrownBy(() -> AnalyticsAmqpConfig.retryInterceptor(properties).invoke(invocation))
                .cause()
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);

        verify(invocation, times(3)).proceed();
    }

    @Test
    void doesNotRetryAMessageThatMustBeDeadLetteredImmediately() throws Throwable {
        AnalyticsProperties properties = new AnalyticsProperties(3, Duration.ofMillis(1), 1.0d, Duration.ofMillis(1));
        MethodInvocation invocation = failingInvocation(new AmqpRejectAndDontRequeueException("incomplete"));

        assertThatThrownBy(() -> AnalyticsAmqpConfig.retryInterceptor(properties).invoke(invocation))
                .cause()
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);

        verify(invocation, times(1)).proceed();
    }

    private static MethodInvocation failingInvocation(Throwable failure) throws Throwable {
        Message message = MessageBuilder.withBody(new byte[0]).build();
        MethodInvocation invocation = mock(MethodInvocation.class);
        when(invocation.getArguments()).thenReturn(new Object[] {null, message});
        when(invocation.proceed()).thenThrow(failure);
        return invocation;
    }
}
