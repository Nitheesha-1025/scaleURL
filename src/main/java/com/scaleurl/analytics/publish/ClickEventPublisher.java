package com.scaleurl.analytics.publish;

import java.util.concurrent.Executor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.scaleurl.analytics.AnalyticsTopology;
import com.scaleurl.analytics.ClickEvent;

@Component
public class ClickEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(ClickEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final Executor clickEventExecutor;
    private final ClickPublishMetrics metrics;

    public ClickEventPublisher(
            RabbitTemplate rabbitTemplate,
            @Qualifier("clickEventExecutor") Executor clickEventExecutor,
            ClickPublishMetrics metrics
    ) {
        this.rabbitTemplate = rabbitTemplate;
        this.clickEventExecutor = clickEventExecutor;
        this.metrics = metrics;
    }

    public void publish(ClickEvent event) {
        try {
            clickEventExecutor.execute(() -> send(event));
            metrics.recordQueued();
            log.debug("event=click_publish_queued eventId={} shortCode={}", event.eventId(), event.shortCode());
        } catch (RuntimeException ex) {
            metrics.recordDropped();
            log.warn(
                    "event=click_publish_dropped eventId={} shortCode={} reason=executor_rejected exception={} dropped={}",
                    event.eventId(),
                    event.shortCode(),
                    ex.getClass().getSimpleName(),
                    metrics.dropped()
            );
        }
    }

    private void send(ClickEvent event) {
        try {
            rabbitTemplate.convertAndSend(
                    AnalyticsTopology.EXCHANGE,
                    AnalyticsTopology.ROUTING_KEY,
                    event,
                    message -> {
                        message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                        return message;
                    }
            );
            metrics.recordPublished();
            log.debug("event=click_published eventId={} shortCode={}", event.eventId(), event.shortCode());
        } catch (RuntimeException ex) {
            metrics.recordPublishFailed();
            log.warn(
                    "event=click_publish_failed eventId={} shortCode={} exception={} publishFailed={}",
                    event.eventId(),
                    event.shortCode(),
                    ex.getClass().getSimpleName(),
                    metrics.publishFailed()
            );
        }
    }
}
