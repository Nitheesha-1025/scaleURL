package com.scaleurl.analytics;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/urls")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/{shortCode:[0-9A-Za-z]+}/analytics")
    public AnalyticsResponse analytics(
            @PathVariable String shortCode,
            @RequestParam(name = "days", defaultValue = "30") int days
    ) {
        return analyticsService.analytics(shortCode, days);
    }
}
