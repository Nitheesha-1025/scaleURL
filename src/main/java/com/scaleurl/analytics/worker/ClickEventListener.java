package com.scaleurl.analytics.worker;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.scaleurl.analytics.AnalyticsTopology;
import com.scaleurl.analytics.ClickEvent;

@Component
@Profile("worker")
public class ClickEventListener {

    private final ClickEventStore clickEventStore;

    public ClickEventListener(ClickEventStore clickEventStore) {
        this.clickEventStore = clickEventStore;
    }

    @RabbitListener(queues = AnalyticsTopology.QUEUE)
    public void onClick(ClickEvent event, Message message) {
        // Message stays in the signature so exhausted retries can dead-letter that delivery.
        if (message == null || event == null) {
            throw new IllegalArgumentException("Click delivery is incomplete");
        }
        clickEventStore.record(event);
    }
}
