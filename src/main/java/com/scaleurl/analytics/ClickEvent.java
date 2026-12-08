package com.scaleurl.analytics;

import java.time.Instant;
import java.util.UUID;

public record ClickEvent(
        UUID eventId,
        String shortCode,
        Instant occurredAt,
        String userAgent,
        String referrer,
        String clientAddress
) {
}
