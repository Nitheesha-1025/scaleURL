package com.scaleurl.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "scaleurl")
public record ScaleUrlProperties(
        @DefaultValue("http://localhost:8080") String baseUrl
) {

    public ScaleUrlProperties {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalArgumentException("scaleurl.base-url must not be blank");
        }
    }
}
