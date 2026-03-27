package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import java.util.List;
import java.util.Map;

public record PartialBlockExecutionReport(
        String bodyName,
        double bodyWidth,
        double bodyHeight,
        int totalScenarios,
        int successfulScenarios,
        int positiveScenarios,
        int positiveSuccessful,
        int negativeScenarios,
        int negativeSuccessful,
        Map<PartialBlockFamily, ExecutionReadinessReport.FamilySummary> familySummaries,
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
                .filter(result -> !result.passed())
                .toList();
    }

    public String formatSummary() {
        return "Partial-block execution [" + bodyName + "]: total=" + totalScenarios
                + " successful=" + successfulScenarios
                + " successRate=" + successRate()
                + " positive=" + positiveSuccessful + "/" + positiveScenarios
                + " negative=" + negativeSuccessful + "/" + negativeScenarios;
    }

    public String formatFamilyBreakdown() {
        StringBuilder builder = new StringBuilder("Family breakdown:");
        familySummaries.forEach((family, summary) -> builder.append(System.lineSeparator())
                .append(" - ")
                .append(family)
                .append(": total=")
                .append(summary.total())
                .append(" successful=")
                .append(summary.successful())
                .append(" successRate=")
                .append(summary.successRate()));
        return builder.toString();
    }

    public record ScenarioResult(
            String scenarioName,
            PartialBlockScenarioComplexity complexity,
            PartialBlockExpectation expectation,
            boolean pathFound,
            boolean analysisValid,
            boolean passed,
            int failedEdgeIndex,
            int planCount,
            String lastPlanKind,
            String lastPlanTrace,
            String pathSignature,
            String message
    ) {
    }
}
