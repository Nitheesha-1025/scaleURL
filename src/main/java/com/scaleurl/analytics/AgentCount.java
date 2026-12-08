package com.scaleurl.analytics;

import java.time.Instant;

public record AgentCount(String userAgent, long count) {
}
