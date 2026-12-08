package com.scaleurl.analytics;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcClickBreakdowns implements ClickBreakdowns {

    static final String ZONE = "Asia/Kolkata";
    private static final int REFERRER_LIMIT = 10;
    private static final int RECENT_LIMIT = 20;

    private final JdbcClient jdbc;

    public JdbcClickBreakdowns(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<DayClicks> clicksByDay(String shortCode, Instant since) {
        return jdbc.sql("""
                SELECT to_char(occurred_at AT TIME ZONE 'Asia/Kolkata', 'YYYY-MM-DD') AS day,
                       COUNT(*) AS clicks
                FROM click_events
                WHERE short_code = :shortCode
                  AND occurred_at >= :since
                GROUP BY 1
                ORDER BY 1
                """)
                .param("shortCode", shortCode)
                .param("since", Timestamp.from(since))
                .query((rs, row) -> new DayClicks(rs.getString("day"), rs.getLong("clicks")))
                .list();
    }

    @Override
    public List<NamedCount> topReferrers(String shortCode) {
        return jdbc.sql("""
                SELECT CASE
                           WHEN referrer IS NULL OR btrim(referrer) = '' THEN 'Unknown'
                           ELSE referrer
                       END AS name,
                       COUNT(*) AS clicks
                FROM click_events
                WHERE short_code = :shortCode
                GROUP BY 1
                ORDER BY clicks DESC, name ASC
                LIMIT :limit
                """)
                .param("shortCode", shortCode)
                .param("limit", REFERRER_LIMIT)
                .query((rs, row) -> new NamedCount(rs.getString("name"), rs.getLong("clicks")))
                .list();
    }

    @Override
    public List<AgentCount> userAgents(String shortCode) {
        return jdbc.sql("""
                SELECT COALESCE(user_agent, '') AS user_agent, COUNT(*) AS clicks
                FROM click_events
                WHERE short_code = :shortCode
                GROUP BY 1
                """)
                .param("shortCode", shortCode)
                .query((rs, row) -> new AgentCount(rs.getString("user_agent"), rs.getLong("clicks")))
                .list();
    }

    @Override
    public List<RecentClickSource> recent(String shortCode) {
        return jdbc.sql("""
                SELECT occurred_at, referrer, user_agent
                FROM click_events
                WHERE short_code = :shortCode
                ORDER BY occurred_at DESC
                LIMIT :limit
                """)
                .param("shortCode", shortCode)
                .param("limit", RECENT_LIMIT)
                .query((rs, row) -> new RecentClickSource(
                        rs.getTimestamp("occurred_at").toInstant(),
                        rs.getString("referrer"),
                        rs.getString("user_agent")))
                .list();
    }
}
