package com.scaleurl.analytics.worker;

import java.time.ZoneId;
import java.util.TimeZone;

import com.scaleurl.analytics.AnalyticsAmqpConfig;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Profile;

@SpringBootApplication
@Profile("worker")
@Import(AnalyticsAmqpConfig.class)
public class AnalyticsWorkerApplication {

    public static void main(String[] args) {
        // PostgreSQL 16 rejects the legacy JVM zone Asia/Calcutta during connection startup.
        TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of("Asia/Kolkata")));
        SpringApplication application = new SpringApplication(AnalyticsWorkerApplication.class);
        application.setAdditionalProfiles("worker");
        application.setWebApplicationType(WebApplicationType.NONE);
        application.run(args);
    }
}
