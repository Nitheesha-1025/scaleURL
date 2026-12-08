package com.scaleurl.analytics;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.scaleurl.url.ShortCodeNotFoundException;
import com.scaleurl.url.UrlRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-31T12:00:00Z"), ZoneOffset.UTC);

    @Mock
    private UrlRepository urlRepository;

    @Mock
    private ClickCountRepository clickCountRepository;

    @Mock
    private ClickBreakdowns clickBreakdowns;

    private AnalyticsService analyticsService;

    @BeforeEach
    void setUp() {
        analyticsService = new AnalyticsService(urlRepository, clickCountRepository, clickBreakdowns, CLOCK);
    }

    @Test
    void countsClicksForAnExistingUrl() {
        when(urlRepository.existsByShortCode("UTFq55")).thenReturn(true);
        when(clickCountRepository.countByShortCode("UTFq55")).thenReturn(12L);
        when(clickBreakdowns.clicksByDay(eq("UTFq55"), any())).thenReturn(List.of(new DayClicks("2026-10-31", 4)));
        when(clickBreakdowns.topReferrers("UTFq55")).thenReturn(List.of(new NamedCount("Unknown", 12)));
        when(clickBreakdowns.userAgents("UTFq55")).thenReturn(List.of(
                new AgentCount("Mozilla/5.0 Chrome/120.0.0.0", 9),
                new AgentCount("Mozilla/5.0 Edg/120.0", 3)
        ));
        when(clickBreakdowns.recent("UTFq55")).thenReturn(List.of(
                new RecentClickSource(Instant.parse("2026-10-31T11:00:00Z"), "https://example.com", "Mozilla/5.0 Chrome/120.0.0.0")
        ));

        AnalyticsResponse response = analyticsService.analytics("UTFq55", 30);

        assertThat(response.shortCode()).isEqualTo("UTFq55");
        assertThat(response.clickCount()).isEqualTo(12);
        assertThat(response.dayRange()).isEqualTo(30);
        assertThat(response.timeZone()).isEqualTo("Asia/Kolkata");
        assertThat(response.clicksByDay()).containsExactly(new DayClicks("2026-10-31", 4));
        assertThat(response.topReferrers()).containsExactly(new NamedCount("Unknown", 12));
        assertThat(response.browsers()).containsExactly(
                new NamedCount("Chrome", 9),
                new NamedCount("Edge", 3)
        );
        assertThat(response.devices()).containsExactly(new NamedCount("Desktop", 12));
        assertThat(response.recentClicks()).containsExactly(new RecentClick(
                Instant.parse("2026-10-31T11:00:00Z"),
                "https://example.com",
                "Chrome",
                "Desktop"
        ));
    }

    @Test
    void returnsZeroWhenAnExistingUrlHasNoClicks() {
        when(urlRepository.existsByShortCode("Ab3Xy9")).thenReturn(true);
        when(clickCountRepository.countByShortCode("Ab3Xy9")).thenReturn(0L);
        when(clickBreakdowns.clicksByDay(eq("Ab3Xy9"), any())).thenReturn(List.of());
        when(clickBreakdowns.topReferrers("Ab3Xy9")).thenReturn(List.of());
        when(clickBreakdowns.userAgents("Ab3Xy9")).thenReturn(List.of());
        when(clickBreakdowns.recent("Ab3Xy9")).thenReturn(List.of());

        AnalyticsResponse response = analyticsService.analytics("Ab3Xy9", 30);

        assertThat(response.clickCount()).isZero();
        assertThat(response.clicksByDay()).isEmpty();
        assertThat(response.topReferrers()).isEmpty();
        assertThat(response.browsers()).isEmpty();
        assertThat(response.devices()).isEmpty();
        assertThat(response.recentClicks()).isEmpty();
    }

    @Test
    void rejectsAnUnknownShortCode() {
        when(urlRepository.existsByShortCode("zzzzzz")).thenReturn(false);

        assertThatThrownBy(() -> analyticsService.analytics("zzzzzz", 30))
                .isInstanceOf(ShortCodeNotFoundException.class);

        verify(clickCountRepository, never()).countByShortCode("zzzzzz");
        verify(clickBreakdowns, never()).userAgents("zzzzzz");
    }

    @Test
    void rejectsAMalformedShortCodeBeforeQuerying() {
        assertThatThrownBy(() -> analyticsService.analytics("nope", 30))
                .isInstanceOf(ShortCodeNotFoundException.class);

        verify(urlRepository, never()).existsByShortCode("nope");
        verify(clickCountRepository, never()).countByShortCode("nope");
        verify(clickBreakdowns, never()).recent("nope");
    }

    @Test
    void rejectsADayRangeOutsideTheSupportedWindow() {
        assertThatThrownBy(() -> analyticsService.analytics("UTFq55", 0))
                .isInstanceOf(InvalidAnalyticsQueryException.class);

        verify(urlRepository, never()).existsByShortCode(any());
    }
}
