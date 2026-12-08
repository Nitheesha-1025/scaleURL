package com.scaleurl.analytics;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.scaleurl.url.ShortCodeGenerator;
import com.scaleurl.url.ShortCodeNotFoundException;
import com.scaleurl.url.UrlRepository;

@Service
public class AnalyticsService {

    static final int MAX_DAY_RANGE = 90;

    private final UrlRepository urlRepository;
    private final ClickCountRepository clickCountRepository;
    private final ClickBreakdowns clickBreakdowns;
    private final Clock clock;

    public AnalyticsService(
            UrlRepository urlRepository,
            ClickCountRepository clickCountRepository,
            ClickBreakdowns clickBreakdowns,
            Clock clock
    ) {
        this.urlRepository = urlRepository;
        this.clickCountRepository = clickCountRepository;
        this.clickBreakdowns = clickBreakdowns;
        this.clock = clock;
    }

    public AnalyticsResponse analytics(String shortCode, int days) {
        if (days < 1 || days > MAX_DAY_RANGE) {
            throw new InvalidAnalyticsQueryException("days must be between 1 and 90");
        }
        if (!ShortCodeGenerator.isWellFormed(shortCode) || !urlRepository.existsByShortCode(shortCode)) {
            throw new ShortCodeNotFoundException();
        }
        long clickCount = clickCountRepository.countByShortCode(shortCode);
        Instant since = clock.instant().minus(days, ChronoUnit.DAYS);
        List<AgentCount> agents = clickBreakdowns.userAgents(shortCode);
        return new AnalyticsResponse(
                shortCode,
                clickCount,
                days,
                JdbcClickBreakdowns.ZONE,
                clickBreakdowns.clicksByDay(shortCode, since),
                clickBreakdowns.topReferrers(shortCode),
                fold(agents, UserAgentClassifier::browser),
                fold(agents, UserAgentClassifier::device),
                recent(clickBreakdowns.recent(shortCode))
        );
    }

    private static List<NamedCount> fold(List<AgentCount> rows, java.util.function.Function<String, String> classifier) {
        Map<String, Long> totals = new LinkedHashMap<>();
        for (AgentCount row : rows) {
            totals.merge(classifier.apply(row.userAgent()), row.count(), Long::sum);
        }
        List<NamedCount> counts = new ArrayList<>();
        totals.forEach((name, count) -> counts.add(new NamedCount(name, count)));
        counts.sort(Comparator.comparingLong(NamedCount::count).reversed().thenComparing(NamedCount::name));
        return List.copyOf(counts);
    }

    private static List<RecentClick> recent(List<RecentClickSource> rows) {
        List<RecentClick> clicks = new ArrayList<>();
        for (RecentClickSource row : rows) {
            clicks.add(new RecentClick(
                    row.occurredAt(),
                    UserAgentClassifier.referrer(row.referrer()),
                    UserAgentClassifier.browser(row.userAgent()),
                    UserAgentClassifier.device(row.userAgent())
            ));
        }
        return List.copyOf(clicks);
    }
}
