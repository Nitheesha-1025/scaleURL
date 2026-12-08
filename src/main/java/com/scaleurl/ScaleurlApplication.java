package com.scaleurl;

import java.time.Clock;
import java.time.ZoneId;
import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import com.scaleurl.analytics.AnalyticsProperties;
import com.scaleurl.analytics.publish.PublishExecutorProperties;
import com.scaleurl.config.CacheProperties;
import com.scaleurl.config.ScaleUrlProperties;
import com.scaleurl.ratelimit.RateLimitProperties;

@SpringBootApplication
@EnableConfigurationProperties({
        ScaleUrlProperties.class,
        CacheProperties.class,
        AnalyticsProperties.class,
        PublishExecutorProperties.class,
        RateLimitProperties.class,
        com.scaleurl.observability.ExperimentProperties.class
})
public class ScaleurlApplication {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    public static void main(String[] args) {
        // PostgreSQL 16 rejects the legacy JVM zone Asia/Calcutta during connection startup.
        TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of("Asia/Kolkata")));
        SpringApplication.run(ScaleurlApplication.class, args);
    }
}
