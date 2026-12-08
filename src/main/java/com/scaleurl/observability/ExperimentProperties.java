package com.scaleurl.observability;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "scaleurl.experiments")
public record ExperimentProperties(
        @DefaultValue("load-tests/results") String directory
) {
}
