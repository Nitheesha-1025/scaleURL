package com.scaleurl.observability;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/observability")
public class ObservabilityController {

    private final PerformanceQuery performanceQuery;
    private final InfrastructureService infrastructureService;
    private final ExperimentFiles experimentFiles;

    public ObservabilityController(
            PerformanceQuery performanceQuery,
            InfrastructureService infrastructureService,
            ExperimentFiles experimentFiles
    ) {
        this.performanceQuery = performanceQuery;
        this.infrastructureService = infrastructureService;
        this.experimentFiles = experimentFiles;
    }

    @GetMapping("/performance")
    public PerformanceSnapshot performance() {
        return performanceQuery.snapshot();
    }

    @GetMapping("/infrastructure")
    public InfrastructureSnapshot infrastructure() {
        return infrastructureService.snapshot();
    }

    @GetMapping("/experiments")
    public ExperimentList experiments() {
        return experimentFiles.read();
    }
}
