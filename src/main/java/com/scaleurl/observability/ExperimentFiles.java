package com.scaleurl.observability;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class ExperimentFiles {

    static final int MAX_FILES = 50;
    static final int MAX_BYTES = 65_536;

    private final JsonMapper mapper;
    private final Path directory;

    public ExperimentFiles(JsonMapper mapper, ExperimentProperties properties) {
        this.mapper = mapper;
        this.directory = Path.of(properties.directory());
    }

    public ExperimentList read() {
        if (!Files.isDirectory(directory)) {
            return new ExperimentList(List.of(), "No completed experiments are stored.");
        }
        List<ExperimentSummary> summaries = new ArrayList<>();
        try (Stream<Path> files = Files.list(directory)) {
            List<Path> json = files
                    .filter(path -> path.getFileName().toString().endsWith(".json"))
                    .filter(path -> Files.isRegularFile(path))
                    .sorted(Comparator.comparing(this::modified).reversed())
                    .limit(MAX_FILES)
                    .toList();
            for (Path path : json) {
                ExperimentSummary summary = readOne(path);
                if (summary != null) {
                    summaries.add(summary);
                }
            }
        } catch (IOException ex) {
            return new ExperimentList(List.of(), "Experiment results could not be read.");
        }
        summaries.sort(Comparator.comparing(ExperimentSummary::finishedAt).reversed());
        if (summaries.isEmpty()) {
            return new ExperimentList(List.of(), "No completed experiments are stored.");
        }
        return new ExperimentList(List.copyOf(summaries), null);
    }

    private ExperimentSummary readOne(Path path) {
        try {
            if (Files.size(path) > MAX_BYTES) {
                return null;
            }
            JsonNode node = mapper.readTree(path.toFile());
            if (node == null || !node.hasNonNull("scenario") || !node.hasNonNull("finishedAt")) {
                return null;
            }
            return new ExperimentSummary(
                    node.get("scenario").asText(),
                    Instant.parse(node.get("finishedAt").asText()),
                    integer(node, "virtualUsers"),
                    longValue(node, "durationMillis"),
                    longValue(node, "totalRequests"),
                    doubleValue(node, "requestsPerSecond"),
                    doubleValue(node, "averageLatencyMillis"),
                    doubleValue(node, "p95LatencyMillis"),
                    doubleValue(node, "p99LatencyMillis"),
                    doubleValue(node, "errorRate"),
                    longValue(node, "successfulRequests"),
                    longValue(node, "failedRequests")
            );
        } catch (RuntimeException | IOException ex) {
            return null;
        }
    }

    private Instant modified(Path path) {
        try {
            return Files.getLastModifiedTime(path).toInstant();
        } catch (IOException ex) {
            return Instant.EPOCH;
        }
    }

    private static Integer integer(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || !value.isNumber()) {
            return null;
        }
        return value.asInt();
    }

    private static Long longValue(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || !value.isNumber()) {
            return null;
        }
        return value.asLong();
    }

    private static Double doubleValue(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || !value.isNumber()) {
            return null;
        }
        return value.asDouble();
    }
}
