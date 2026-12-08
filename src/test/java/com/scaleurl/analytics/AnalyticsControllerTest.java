package com.scaleurl.analytics;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.scaleurl.url.ShortCodeNotFoundException;
import com.scaleurl.web.RestExceptionHandler;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AnalyticsController.class)
@Import(RestExceptionHandler.class)
class AnalyticsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AnalyticsService analyticsService;

    @Test
    void returnsTheClickCountForAnExistingUrl() throws Exception {
        when(analyticsService.analytics("UTFq55", 30)).thenReturn(sample("UTFq55", 12));

        mockMvc.perform(get("/api/v1/urls/UTFq55/analytics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shortCode").value("UTFq55"))
                .andExpect(jsonPath("$.clickCount").value(12))
                .andExpect(jsonPath("$.dayRange").value(30))
                .andExpect(jsonPath("$.timeZone").value("Asia/Kolkata"))
                .andExpect(jsonPath("$.clicksByDay[0].day").value("2026-10-31"))
                .andExpect(jsonPath("$.browsers[0].name").value("Chrome"))
                .andExpect(jsonPath("$.recentClicks[0].referrer").value("Unknown"))
                .andExpect(jsonPath("$.recentClicks[0].clientAddress").doesNotExist())
                .andExpect(jsonPath("$.clientAddress").doesNotExist());
    }

    @Test
    void returnsZeroWhenAnExistingUrlHasNoClicks() throws Exception {
        when(analyticsService.analytics("Ab3Xy9", 30)).thenReturn(new AnalyticsResponse(
                "Ab3Xy9", 0, 30, "Asia/Kolkata", List.of(), List.of(), List.of(), List.of(), List.of()));

        mockMvc.perform(get("/api/v1/urls/Ab3Xy9/analytics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shortCode").value("Ab3Xy9"))
                .andExpect(jsonPath("$.clickCount").value(0))
                .andExpect(jsonPath("$.recentClicks").isEmpty());
    }

    @Test
    void returnsNotFoundForAnUnknownShortCode() throws Exception {
        when(analyticsService.analytics("zzzzzz", 30)).thenThrow(new ShortCodeNotFoundException());

        mockMvc.perform(get("/api/v1/urls/zzzzzz/analytics"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Short code was not found"))
                .andExpect(jsonPath("$.clickCount").doesNotExist());
    }

    @Test
    void rejectsADayRangeOutsideTheSupportedWindow() throws Exception {
        when(analyticsService.analytics("UTFq55", 0))
                .thenThrow(new InvalidAnalyticsQueryException("days must be between 1 and 90"));

        mockMvc.perform(get("/api/v1/urls/UTFq55/analytics").param("days", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("days must be between 1 and 90"));
    }

    private static AnalyticsResponse sample(String shortCode, long clicks) {
        return new AnalyticsResponse(
                shortCode,
                clicks,
                30,
                "Asia/Kolkata",
                List.of(new DayClicks("2026-10-31", clicks)),
                List.of(new NamedCount("Unknown", clicks)),
                List.of(new NamedCount("Chrome", clicks)),
                List.of(new NamedCount("Desktop", clicks)),
                List.of(new RecentClick(Instant.parse("2026-10-31T11:00:00Z"), "Unknown", "Chrome", "Desktop"))
        );
    }
}
