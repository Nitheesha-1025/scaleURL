package com.scaleurl.analytics;

import java.time.Instant;
import java.util.List;

public record AnalyticsResponse(
        String shortCode,
        long clickCount,
        int dayRange,
        String timeZone,
        List<DayClicks> clicksByDay,
        List<NamedCount> topReferrers,
        List<NamedCount> browsers,
        List<NamedCount> devices,
        List<RecentClick> recentClicks
) {
}
