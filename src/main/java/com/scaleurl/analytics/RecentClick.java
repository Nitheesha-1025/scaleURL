package com.scaleurl.analytics;

import java.time.Instant;

public record RecentClick(Instant occurredAt, String referrer, String browser, String device) {
}
