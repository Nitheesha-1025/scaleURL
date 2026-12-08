package com.scaleurl.analytics;

import java.time.Instant;
import java.util.List;

public interface ClickBreakdowns {

    List<DayClicks> clicksByDay(String shortCode, Instant since);

    List<NamedCount> topReferrers(String shortCode);

    List<AgentCount> userAgents(String shortCode);

    List<RecentClickSource> recent(String shortCode);
}
