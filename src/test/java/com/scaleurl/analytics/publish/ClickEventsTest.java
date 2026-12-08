package com.scaleurl.analytics.publish;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import com.scaleurl.analytics.ClickEvent;

import static org.assertj.core.api.Assertions.assertThat;

class ClickEventsTest {

    @Test
    void capturesRequestMetadata() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("User-Agent", "ScaleURL-Test");
        request.addHeader("Referer", " https://example.com/from ");
        request.setRemoteAddr("203.0.113.9");
        Instant before = Instant.now();

        ClickEvent event = ClickEvents.from("Ab3Xy9", request);

        assertThat(event.eventId()).isNotNull();
        assertThat(event.shortCode()).isEqualTo("Ab3Xy9");
        assertThat(event.occurredAt()).isBetween(before, Instant.now());
        assertThat(event.userAgent()).isEqualTo("ScaleURL-Test");
        assertThat(event.referrer()).isEqualTo("https://example.com/from");
        assertThat(event.clientAddress()).isEqualTo("203.0.113.9");
    }

    @Test
    void omitsBlankMetadataAndTruncatesLongValues() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("User-Agent", "u".repeat(600));
        request.addHeader("Referer", "   ");
        request.setRemoteAddr(null);

        ClickEvent event = ClickEvents.from("Ab3Xy9", request);

        assertThat(event.userAgent()).hasSize(512);
        assertThat(event.referrer()).isNull();
        assertThat(event.clientAddress()).isNull();
    }
}
