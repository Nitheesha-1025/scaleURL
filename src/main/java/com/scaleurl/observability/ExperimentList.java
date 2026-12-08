package com.scaleurl.observability;

import java.util.List;

public record ExperimentList(List<ExperimentSummary> experiments, String note) {
}
