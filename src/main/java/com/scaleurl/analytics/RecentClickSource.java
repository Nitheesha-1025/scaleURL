package com.scaleurl.analytics;

import java.time.Instant;

public record RecentClickSource(Instant occurredAt, String referrer, String userAgent) {
}
