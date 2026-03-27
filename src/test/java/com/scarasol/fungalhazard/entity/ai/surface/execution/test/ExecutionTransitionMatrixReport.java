package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import java.util.List;
import java.util.Map;

public record ExecutionTransitionMatrixReport(
        int totalScenarios,
        int successfulScenarios,
        Map<ExecutionScenarioFamily, ExecutionReadinessReport.FamilySummary> familySummaries,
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
                .filter(result -> result.expectedFeasible() != result.actualFeasible())
                .toList();
    }

    public record ScenarioResult(
            String scenarioName,
            ExecutionScenarioFamily family,
            ExecutionCapabilityTier capabilityTier,
            boolean planFound,
            boolean expectedFeasible,
            boolean actualFeasible,
            String transitionKind,
            int waypointCount,
            String planTrace,
            String failureKind,
            String message
    ) {
    }
}
