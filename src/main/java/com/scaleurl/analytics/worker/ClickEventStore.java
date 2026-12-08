package com.scaleurl.analytics.worker;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.scaleurl.analytics.ClickEvent;
import com.scaleurl.url.UniqueViolations;

@Service
@Profile("worker")
public class ClickEventStore {

    private final ClickEventRepository clickEventRepository;

    public ClickEventStore(ClickEventRepository clickEventRepository) {
        this.clickEventRepository = clickEventRepository;
    }

    public void record(ClickEvent event) {
        if (event == null
                || event.eventId() == null
                || event.shortCode() == null
                || event.shortCode().isBlank()
                || event.occurredAt() == null) {
            throw new AmqpRejectAndDontRequeueException("Click event is incomplete");
        }
        if (clickEventRepository.existsByEventId(event.eventId())) {
            return;
        }
        try {
            clickEventRepository.saveAndFlush(new ClickEventRecord(
                    event.eventId(),
                    event.shortCode(),
                    event.occurredAt(),
                    event.userAgent(),
                    event.referrer(),
                    event.clientAddress()
            ));
        } catch (DataIntegrityViolationException ex) {
            if (!UniqueViolations.isUnique(ex)) {
                throw ex;
            }
        }
    }
}
