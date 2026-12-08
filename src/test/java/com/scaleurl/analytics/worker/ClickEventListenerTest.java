package com.scaleurl.analytics.worker;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.dao.DataRetrievalFailureException;

import com.scaleurl.analytics.ClickEvent;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ClickEventListenerTest {

    @Mock
    private ClickEventStore clickEventStore;

    @Test
    void storesADeliveredEvent() {
        ClickEventListener listener = new ClickEventListener(clickEventStore);
        ClickEvent event = event();

        listener.onClick(event, message());

        verify(clickEventStore).record(event);
    }

    @Test
    void persistenceFailuresPropagateSoTheBrokerCanRetry() {
        ClickEventListener listener = new ClickEventListener(clickEventStore);
        ClickEvent event = event();
        doThrow(new DataRetrievalFailureException("db down")).when(clickEventStore).record(event);

        assertThatThrownBy(() -> listener.onClick(event, message()))
                .isInstanceOf(DataRetrievalFailureException.class);
    }

    private static Message message() {
        return MessageBuilder.withBody(new byte[0]).build();
    }

    private static ClickEvent event() {
        return new ClickEvent(
                UUID.fromString("11111111-1111-1111-1111-111111111111"),
                "Ab3Xy9",
                Instant.parse("2026-10-30T12:00:00Z"),
                null,
                null,
                null
        );
    }
}
