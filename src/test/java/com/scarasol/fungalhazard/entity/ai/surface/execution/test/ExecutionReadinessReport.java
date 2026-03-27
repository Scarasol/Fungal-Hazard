package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import java.util.List;
import java.util.Map;

public record ExecutionReadinessReport(
        ExecutionReadinessProfile profile,
        int totalScenarios,
        int successfulScenarios,
        Map<ExecutionScenarioFamily, FamilySummary> familySummaries,
        List<ScenarioResult> scenarioResults,
        List<String> failures
) {

    public double successRate() {
        if (totalScenarios == 0) {
            return 1.0D;
        }
        return successfulScenarios / (double) totalScenarios;
    }

    public String formatSummary() {
        return "Execution readiness profile " + profile.name()
                + ": total=" + totalScenarios
                + " success=" + successfulScenarios
                + " rate=" + String.format("%.3f", successRate());
    }

    public String formatFamilyBreakdown() {
        StringBuilder builder = new StringBuilder("Family breakdown for ").append(profile.name()).append(':');
        familySummaries.forEach((family, summary) -> builder.append(System.lineSeparator())
                .append(" - ")
                .append(family)
                .append(": total=")
                .append(summary.total())
                .append(" success=")
                .append(summary.successful())
                .append(" rate=")
                .append(String.format("%.3f", summary.successRate())));
        return builder.toString();
    }

    public record FamilySummary(int total, int successful) {
        public double successRate() {
            if (total == 0) {
                return 1.0D;
            }
            return successful / (double) total;
        }
    }

    public record ScenarioResult(
            String scenarioName,
            ExecutionScenarioFamily family,
            ExecutionCapabilityTier capabilityTier,
            boolean pathFound,
            boolean valid,
            int failedEdgeIndex,
            int planCount,
            String lastPlanKind,
            String lastPlanTrace,
            String pathSignature,
            String message
    ) {
    }
}
