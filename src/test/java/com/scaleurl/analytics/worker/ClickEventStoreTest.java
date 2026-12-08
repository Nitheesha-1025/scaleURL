package com.scaleurl.analytics.worker;

import java.sql.SQLException;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.dao.DataIntegrityViolationException;

import com.scaleurl.analytics.ClickEvent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClickEventStoreTest {

    @Mock
    private ClickEventRepository clickEventRepository;

    private ClickEventStore clickEventStore;

    @BeforeEach
    void setUp() {
        clickEventStore = new ClickEventStore(clickEventRepository);
    }

    @Test
    void persistsAClickEvent() {
        ClickEvent event = event();
        when(clickEventRepository.existsByEventId(event.eventId())).thenReturn(false);

        clickEventStore.record(event);

        ArgumentCaptor<ClickEventRecord> saved = ArgumentCaptor.forClass(ClickEventRecord.class);
        verify(clickEventRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getEventId()).isEqualTo(event.eventId());
        assertThat(saved.getValue().getShortCode()).isEqualTo("Ab3Xy9");
        assertThat(saved.getValue().getOccurredAt()).isEqualTo(event.occurredAt());
        assertThat(saved.getValue().getUserAgent()).isEqualTo("ScaleURL-Test");
        assertThat(saved.getValue().getReferrer()).isEqualTo("https://example.com/from");
        assertThat(saved.getValue().getClientAddress()).isEqualTo("203.0.113.9");
    }

    @Test
    void ignoresAnEventThatWasAlreadyStored() {
        ClickEvent event = event();
        when(clickEventRepository.existsByEventId(event.eventId())).thenReturn(true);

        clickEventStore.record(event);

        verify(clickEventRepository, never()).saveAndFlush(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void ignoresADuplicateInsert() {
        ClickEvent event = event();
        when(clickEventRepository.existsByEventId(event.eventId())).thenReturn(false);
        when(clickEventRepository.saveAndFlush(org.mockito.ArgumentMatchers.any()))
                .thenThrow(new DataIntegrityViolationException(
                        "could not execute statement",
                        new SQLException("duplicate key", "23505")
                ));

        clickEventStore.record(event);
    }

    @Test
    void rethrowsNonUniquePersistenceFailures() {
        ClickEvent event = event();
        DataIntegrityViolationException failure = new DataIntegrityViolationException(
                "not null",
                new SQLException("null value", "23502")
        );
        when(clickEventRepository.existsByEventId(event.eventId())).thenReturn(false);
        when(clickEventRepository.saveAndFlush(org.mockito.ArgumentMatchers.any())).thenThrow(failure);

        assertThatThrownBy(() -> clickEventStore.record(event)).isSameAs(failure);
    }

    @Test
    void rejectsAnIncompleteEventWithoutRetry() {
        assertThatThrownBy(() -> clickEventStore.record(new ClickEvent(
                null,
                "Ab3Xy9",
                Instant.parse("2026-10-30T12:00:00Z"),
                null,
                null,
                null
        ))).isInstanceOf(AmqpRejectAndDontRequeueException.class);

        verify(clickEventRepository, never()).existsByEventId(org.mockito.ArgumentMatchers.any());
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
