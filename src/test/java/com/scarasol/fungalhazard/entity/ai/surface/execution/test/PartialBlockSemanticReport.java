package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import java.util.List;
import java.util.Map;

public record PartialBlockSemanticReport(
        int totalScenarios,
        int successfulScenarios,
        Map<PartialBlockCoverageTag, Integer> tagCoverage,
        List<ScenarioResult> scenarioResults
) {

    public double successRate() {
        if (totalScenarios == 0) {
            return 1.0D;
        }
        return successfulScenarios / (double) totalScenarios;
    }

    public List<ScenarioResult> failures() {
        return scenarioResults.stream()
                .filter(result -> !result.valid())
                .toList();
    }

    public String formatSummary() {
        return "Partial-block semantic report: total=" + totalScenarios
                + " success=" + successfulScenarios
                + " rate=" + String.format("%.3f", successRate());
    }

    public record ScenarioResult(
            String scenarioName,
            PartialBlockScenarioComplexity complexity,
            PartialBlockExpectation expectation,
            List<String> tags,
            boolean valid,
            String message
    ) {
    }
}
