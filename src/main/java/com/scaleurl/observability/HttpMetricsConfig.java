package com.scaleurl.observability;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

@Configuration
public class HttpMetricsConfig {

    @Bean
    FilterRegistrationBean<HttpMetricsFilter> httpMetricsFilter(HttpRequestMetrics metrics) {
        FilterRegistrationBean<HttpMetricsFilter> registration = new FilterRegistrationBean<>(new HttpMetricsFilter(metrics));
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }
}
