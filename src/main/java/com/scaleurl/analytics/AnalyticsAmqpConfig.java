package com.scaleurl.analytics;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.config.StatelessRetryOperationsInterceptor;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.retry.RejectAndDontRequeueRecoverer;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.amqp.autoconfigure.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableConfigurationProperties(AnalyticsProperties.class)
public class AnalyticsAmqpConfig {

    @Bean
    MessageConverter clickEventMessageConverter(JsonMapper jsonMapper) {
        return new JacksonJsonMessageConverter(jsonMapper, ClickEvent.class.getPackageName());
    }

    @Bean
    RabbitAdmin rabbitAdmin(ConnectionFactory connectionFactory) {
        // Spring Boot 4 does not auto-configure an admin. Queue declaration and depth reads both need one.
        return new RabbitAdmin(connectionFactory);
    }

    @Bean
    DirectExchange clickExchange() {
        return new DirectExchange(AnalyticsTopology.EXCHANGE, true, false);
    }

    @Bean
    Queue clickQueue() {
        return QueueBuilder.durable(AnalyticsTopology.QUEUE)
                .deadLetterExchange(AnalyticsTopology.DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(AnalyticsTopology.DEAD_LETTER_ROUTING_KEY)
                .build();
    }

    @Bean
    Binding clickBinding(Queue clickQueue, DirectExchange clickExchange) {
        return BindingBuilder.bind(clickQueue).to(clickExchange).with(AnalyticsTopology.ROUTING_KEY);
    }

    @Bean
    DirectExchange clickDeadLetterExchange() {
        return new DirectExchange(AnalyticsTopology.DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    Queue clickDeadLetterQueue() {
        return QueueBuilder.durable(AnalyticsTopology.DEAD_LETTER_QUEUE).build();
    }

    @Bean
    Binding clickDeadLetterBinding(Queue clickDeadLetterQueue, DirectExchange clickDeadLetterExchange) {
        return BindingBuilder.bind(clickDeadLetterQueue)
                .to(clickDeadLetterExchange)
                .with(AnalyticsTopology.DEAD_LETTER_ROUTING_KEY);
    }

    @Bean
    SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            SimpleRabbitListenerContainerFactoryConfigurer configurer,
            ConnectionFactory connectionFactory,
            AnalyticsProperties properties
    ) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);
        factory.setAdviceChain(retryInterceptor(properties));
        return factory;
    }

    static StatelessRetryOperationsInterceptor retryInterceptor(AnalyticsProperties properties) {
        // Spring counts maxRetries after the first attempt, so a budget of 3 is 1 try plus 2 retries.
        long retriesAfterFirstAttempt = properties.retryMaxAttempts() - 1L;
        return RetryInterceptorBuilder.stateless()
                .configureRetryPolicy(policy -> policy
                        .maxRetries(retriesAfterFirstAttempt)
                        .delay(properties.retryInitialInterval())
                        .multiplier(properties.retryMultiplier())
                        .maxDelay(properties.retryMaxInterval())
                        .excludes(AmqpRejectAndDontRequeueException.class))
                .recoverer(new RejectAndDontRequeueRecoverer())
                .build();
    }
}
