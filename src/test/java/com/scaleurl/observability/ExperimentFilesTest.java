package com.scaleurl.observability;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class ExperimentFilesTest {

    @TempDir
    Path directory;

    @Test
    void readsCompletedSummariesAndSkipsMalformedFiles() throws Exception {
        Files.writeString(directory.resolve("health.json"), """
                {
                  "scenario": "health",
                  "finishedAt": "2026-10-31T12:00:00Z",
                  "virtualUsers": 2,
                  "durationMillis": 15000,
                  "totalRequests": 100,
                  "requestsPerSecond": 6.5,
                  "averageLatencyMillis": 1.2,
                  "p95LatencyMillis": 4.0,
                  "p99LatencyMillis": 8.0,
                  "errorRate": 0.0,
                  "successfulRequests": 100,
                  "failedRequests": 0
                }
                """);
        Files.writeString(directory.resolve("broken.json"), "{");

        ExperimentList list = new ExperimentFiles(new JsonMapper(), new ExperimentProperties(directory.toString())).read();

        assertThat(list.note()).isNull();
        assertThat(list.experiments()).hasSize(1);
        assertThat(list.experiments().getFirst().scenario()).isEqualTo("health");
        assertThat(list.experiments().getFirst().totalRequests()).isEqualTo(100L);
        assertThat(list.experiments().getFirst().errorRate()).isEqualTo(0.0);
    }

    @Test
    void reportsAnEmptyDirectoryAsNoStoredExperiments() {
        ExperimentList list = new ExperimentFiles(new JsonMapper(), new ExperimentProperties(directory.toString())).read();

        assertThat(list.experiments()).isEmpty();
        assertThat(list.note()).isEqualTo("No completed experiments are stored.");
    }
}
