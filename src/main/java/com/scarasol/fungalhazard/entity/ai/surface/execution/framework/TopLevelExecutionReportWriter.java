package com.scarasol.fungalhazard.entity.ai.surface.execution.framework;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Iterator;
import java.util.Map;

public final class TopLevelExecutionReportWriter {

    private TopLevelExecutionReportWriter() {
    }

    public static Path writeReport(Path outputDirectory, String name, TopLevelExecutionComparisonReport report) {
        try {
            Files.createDirectories(outputDirectory);
            Path path = outputDirectory.resolve(sanitize(name) + ".json");
            Files.writeString(path, reportJson(report), StandardCharsets.UTF_8);
            return path.toAbsolutePath();
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to write top-level execution report", exception);
        }
    }

    private static String reportJson(TopLevelExecutionComparisonReport report) {
        StringBuilder builder = new StringBuilder();
        builder.append("{\n");
        field(builder, 1, "kind", "top-level-execution-comparison", true);
        field(builder, 1, "generatedAt", Instant.now().toString(), true);
        builder.append(indent(1)).append("\"profile\": {\n");
        field(builder, 2, "name", report.profile().name(), true);
        field(builder, 2, "tier", report.profile().tier().name(), false);
        builder.append(indent(1)).append("},\n");
        builder.append(indent(1)).append("\"scope\": {\n");
        field(builder, 2, "bodyProfile", report.bodyProfile(), true);
        field(builder, 2, "speedProfile", report.speedProfile(), true);
        numberField(builder, 2, "stepDistancePerTick", report.stepDistancePerTick(), false);
        builder.append(indent(1)).append("},\n");
        builder.append(indent(1)).append("\"scenarios\": [\n");
        Iterator<TopLevelExecutionScenario> scenarioIterator = report.scenarios().iterator();
        while (scenarioIterator.hasNext()) {
            TopLevelExecutionScenario scenario = scenarioIterator.next();
            builder.append(indent(2)).append("{\n");
            field(builder, 3, "name", scenario.name(), true);
            field(builder, 3, "family", scenario.family().name(), true);
            field(builder, 3, "minimumTier", scenario.minimumTier().name(), true);
            booleanField(builder, 3, "requiresGameTest", scenario.requiresGameTest(), true);
            field(builder, 3, "sourceKey", scenario.sourceKey(), true);
            field(builder, 3, "description", scenario.description(), true);
            stringArrayField(builder, 3, "requiredMetrics", scenario.requiredMetrics().stream().map(Enum::name).toList(), false);
            builder.append(indent(2)).append("}");
            if (scenarioIterator.hasNext()) {
                builder.append(',');
            }
            builder.append('\n');
        }
        builder.append(indent(1)).append("],\n");
        builder.append(indent(1)).append("\"summaries\": [\n");
        Iterator<Map.Entry<TopLevelImplementationId, TopLevelExecutionComparisonReport.ImplementationSummary>> summaryIterator = report.implementationSummaries().entrySet().iterator();
        while (summaryIterator.hasNext()) {
            Map.Entry<TopLevelImplementationId, TopLevelExecutionComparisonReport.ImplementationSummary> entry = summaryIterator.next();
            TopLevelExecutionComparisonReport.ImplementationSummary summary = entry.getValue();
            builder.append(indent(2)).append("{\n");
            field(builder, 3, "implementation", entry.getKey().name(), true);
            numberField(builder, 3, "totalObservations", summary.totalObservations(), true);
            numberField(builder, 3, "completedObservations", summary.completedObservations(), true);
            numberField(builder, 3, "passedObservations", summary.passedObservations(), true);
            numberField(builder, 3, "evaluatedObservations", summary.evaluatedObservations(), true);
            numberField(builder, 3, "correctObservations", summary.correctObservations(), true);
            numberField(builder, 3, "passRate", summary.passRate(), true);
            numberField(builder, 3, "correctnessRate", summary.correctnessRate(), true);
            numberField(builder, 3, "averageTicks", summary.averageTicks(), true);
            numberField(builder, 3, "averageStepLength", summary.averageStepLength(), true);
            numberField(builder, 3, "averageRuntimeMillis", summary.averageRuntimeMillis(), false);
            builder.append(indent(2)).append("}");
            if (summaryIterator.hasNext()) {
                builder.append(',');
            }
            builder.append('\n');
        }
        builder.append(indent(1)).append("],\n");
        builder.append(indent(1)).append("\"observations\": [\n");
        Iterator<TopLevelExecutionObservation> observationIterator = report.observations().iterator();
        while (observationIterator.hasNext()) {
            TopLevelExecutionObservation observation = observationIterator.next();
            builder.append(indent(2)).append("{\n");
            field(builder, 3, "implementation", observation.implementation().name(), true);
            field(builder, 3, "profileName", observation.profileName(), true);
            field(builder, 3, "bodyProfile", observation.bodyProfile(), true);
            field(builder, 3, "speedProfile", observation.speedProfile(), true);
            numberField(builder, 3, "stepDistancePerTick", observation.stepDistancePerTick(), true);
            field(builder, 3, "scenarioName", observation.scenarioName(), true);
            field(builder, 3, "status", observation.status().name(), true);
            booleanField(builder, 3, "success", observation.success(), true);
            booleanField(builder, 3, "correctnessEvaluated", observation.correctnessEvaluated(), true);
            booleanField(builder, 3, "correct", observation.correct(), true);
            numberField(builder, 3, "runtimeNanos", observation.runtimeNanos(), true);
            numberField(builder, 3, "tickCount", observation.tickCount(), true);
            numberField(builder, 3, "pathNodeCount", observation.pathNodeCount(), true);
            numberField(builder, 3, "stepCount", observation.stepCount(), true);
            numberField(builder, 3, "averageStepLength", observation.averageStepLength(), true);
            numberField(builder, 3, "pauseTicks", observation.pauseTicks(), true);
            numberField(builder, 3, "maxPauseStreak", observation.maxPauseStreak(), true);
            numberField(builder, 3, "recoveryCount", observation.recoveryCount(), true);
            numberField(builder, 3, "replanCount", observation.replanCount(), true);
            numberField(builder, 3, "recoveryAttemptCount", observation.recoveryAttemptCount(), true);
            numberField(builder, 3, "replanAttemptCount", observation.replanAttemptCount(), true);
            booleanField(builder, 3, "staticReplanViolation", observation.staticRecoveryOrReplanAttempted(), true);
            field(builder, 3, "message", observation.message(), true);
            builder.append(indent(3)).append("\"timing\": {\n");
            numberField(builder, 4, "materializeNanos", observation.diagnostics().timing().materializeNanos(), true);
            numberField(builder, 4, "resolvePathNanos", observation.diagnostics().timing().resolvePathNanos(), true);
            numberField(builder, 4, "diagnosticsNanos", observation.diagnostics().timing().diagnosticsNanos(), true);
            numberField(builder, 4, "followNanos", observation.diagnostics().timing().followNanos(), true);
            numberField(builder, 4, "executionAwarePlanningNanos", observation.diagnostics().timing().executionAwarePlanningNanos(), true);
            numberField(builder, 4, "plannerTraceNanos", observation.diagnostics().timing().plannerTraceNanos(), true);
            numberField(builder, 4, "directAStarNanos", observation.diagnostics().timing().directAStarNanos(), true);
            numberField(builder, 4, "plannerFallbackNanos", observation.diagnostics().timing().plannerFallbackNanos(), true);
            numberField(builder, 4, "plannerSearchNanos", observation.diagnostics().timing().plannerSearchNanos(), true);
            numberField(builder, 4, "plannerCandidateRejectNanos", observation.diagnostics().timing().plannerCandidateRejectNanos(), true);
            numberField(builder, 4, "plannerOccupancyNanos", observation.diagnostics().timing().plannerOccupancyNanos(), true);
            numberField(builder, 4, "plannerOccupancyChecks", observation.diagnostics().timing().plannerOccupancyChecks(), true);
            numberField(builder, 4, "plannerTransitionNanos", observation.diagnostics().timing().plannerTransitionNanos(), true);
            numberField(builder, 4, "plannerTransitionChecks", observation.diagnostics().timing().plannerTransitionChecks(), false);
            builder.append(indent(3)).append("},\n");
            builder.append(indent(3)).append("\"diagnostics\": {\n");
            field(builder, 4, "pathSource", observation.diagnostics().pathSource().name(), true);
            field(builder, 4, "resolvedPathSignature", observation.diagnostics().resolvedPathSignature(), true);
            numberField(builder, 4, "resolvedPathNodeCount", observation.diagnostics().resolvedPathNodeCount(), true);
            booleanField(builder, 4, "resolvedPathExecutable", observation.diagnostics().resolvedPathExecutable(), true);
            field(builder, 4, "resolvedPathExecutionMessage", observation.diagnostics().resolvedPathExecutionMessage(), true);
            numberField(builder, 4, "resolvedPathFailedEdgeIndex", observation.diagnostics().resolvedPathFailedEdgeIndex(), true);
            field(builder, 4, "resolvedPathFailedEdge", observation.diagnostics().resolvedPathFailedEdge(), true);
            booleanField(builder, 4, "referencePathAvailable", observation.diagnostics().referencePathAvailable(), true);
            field(builder, 4, "referencePathSignature", observation.diagnostics().referencePathSignature(), true);
            numberField(builder, 4, "referencePathNodeCount", observation.diagnostics().referencePathNodeCount(), true);
            booleanField(builder, 4, "referencePathExecutable", observation.diagnostics().referencePathExecutable(), true);
            field(builder, 4, "referencePathExecutionMessage", observation.diagnostics().referencePathExecutionMessage(), true);
            booleanField(builder, 4, "resolvedPathMatchesReference", observation.diagnostics().resolvedPathMatchesReference(), true);
            stringArrayField(builder, 4, "executionTrace", observation.diagnostics().executionTrace(), true);
            field(builder, 4, "executionTickTracePath", observation.diagnostics().executionTickTracePath(), true);
            builder.append(indent(4)).append("\"plannerDecision\": {\n");
            booleanField(builder, 5, "executionAwarePathFound", observation.diagnostics().plannerDecision().executionAwarePathFound(), true);
            booleanField(builder, 5, "executionAwareTraceGenerated", observation.diagnostics().plannerDecision().executionAwareTraceGenerated(), true);
            field(builder, 5, "executionAwareRejectionReason", observation.diagnostics().plannerDecision().executionAwareRejectionReason(), true);
            booleanField(builder, 5, "directPathFound", observation.diagnostics().plannerDecision().directPathFound(), true);
            booleanField(builder, 5, "directPathAccepted", observation.diagnostics().plannerDecision().directPathAccepted(), true);
            field(builder, 5, "directPathRejectionReason", observation.diagnostics().plannerDecision().directPathRejectionReason(), true);
            field(builder, 5, "directPathSignature", observation.diagnostics().plannerDecision().directPathSignature(), true);
            field(builder, 5, "directPathRejectedNode", observation.diagnostics().plannerDecision().directPathRejectedNode(), true);
            booleanField(builder, 5, "plannerFallbackPathFound", observation.diagnostics().plannerDecision().plannerFallbackPathFound(), true);
            booleanField(builder, 5, "plannerFallbackAccepted", observation.diagnostics().plannerDecision().plannerFallbackAccepted(), true);
            field(builder, 5, "plannerFallbackRejectionReason", observation.diagnostics().plannerDecision().plannerFallbackRejectionReason(), true);
            field(builder, 5, "plannerFallbackPathSignature", observation.diagnostics().plannerDecision().plannerFallbackPathSignature(), true);
            field(builder, 5, "plannerFallbackRejectedNode", observation.diagnostics().plannerDecision().plannerFallbackRejectedNode(), true);
            stringArrayField(builder, 5, "startSupportedSides", observation.diagnostics().plannerDecision().startSupportedSides(), true);
            stringArrayField(builder, 5, "goalSupportedSides", observation.diagnostics().plannerDecision().goalSupportedSides(), true);
            stringArrayField(builder, 5, "startSideDecisions", observation.diagnostics().plannerDecision().startSideDecisions(), true);
            stringArrayField(builder, 5, "goalSideDecisions", observation.diagnostics().plannerDecision().goalSideDecisions(), false);
            builder.append(indent(4)).append("},\n");
            builder.append(indent(4)).append("\"plannerTrace\": {\n");
            booleanField(builder, 5, "available", observation.diagnostics().plannerTrace().available(), true);
            field(builder, 5, "traceFile", observation.diagnostics().plannerTrace().traceFile(), true);
            field(builder, 5, "startSide", observation.diagnostics().plannerTrace().startSide(), true);
            field(builder, 5, "goalSide", observation.diagnostics().plannerTrace().goalSide(), true);
            booleanField(builder, 5, "goalTouched", observation.diagnostics().plannerTrace().goalTouched(), true);
            numberField(builder, 5, "closestDistanceToGoal", observation.diagnostics().plannerTrace().closestDistanceToGoal(), true);
            numberField(builder, 5, "expansionCount", observation.diagnostics().plannerTrace().expansionCount(), true);
            numberField(builder, 5, "acceptedNeighborCount", observation.diagnostics().plannerTrace().acceptedNeighborCount(), true);
            builder.append(indent(5)).append("\"attempts\": [\n");
            Iterator<TopLevelExecutionDiagnostics.PlannerAttemptSummary> plannerAttemptIterator =
                    observation.diagnostics().plannerTrace().attempts().iterator();
            while (plannerAttemptIterator.hasNext()) {
                TopLevelExecutionDiagnostics.PlannerAttemptSummary attempt = plannerAttemptIterator.next();
                builder.append(indent(6)).append("{\n");
                numberField(builder, 7, "attempt", attempt.attempt(), true);
                field(builder, 7, "candidatePathSignature", attempt.candidatePathSignature(), true);
                booleanField(builder, 7, "candidateExecutable", attempt.candidateExecutable(), true);
                field(builder, 7, "candidateExecutionMessage", attempt.candidateExecutionMessage(), true);
                field(builder, 7, "candidateFailedEdge", attempt.candidateFailedEdge(), true);
                field(builder, 7, "failureCategory", attempt.failureCategory(), true);
                field(builder, 7, "failureReason", attempt.failureReason(), true);
                field(builder, 7, "failureNodesSignature", attempt.failureNodesSignature(), true);
                numberField(builder, 7, "searchNanos", attempt.searchNanos(), true);
                numberField(builder, 7, "candidateRejectNanos", attempt.candidateRejectNanos(), true);
                numberField(builder, 7, "totalNanos", attempt.totalNanos(), false);
                builder.append(indent(6)).append("}");
                if (plannerAttemptIterator.hasNext()) {
                    builder.append(',');
                }
                builder.append('\n');
            }
            builder.append(indent(5)).append("]\n");
            builder.append(indent(4)).append("}\n");
            builder.append(indent(3)).append("}\n");
            builder.append(indent(2)).append("}");
            if (observationIterator.hasNext()) {
                builder.append(',');
            }
            builder.append('\n');
        }
        builder.append(indent(1)).append("]\n");
        builder.append("}\n");
        return builder.toString();
    }

    private static void stringArrayField(StringBuilder builder, int indentLevel, String name, Iterable<String> values, boolean trailingComma) {
        builder.append(indent(indentLevel)).append('"').append(name).append("\": [\n");
        Iterator<String> iterator = values.iterator();
        while (iterator.hasNext()) {
            builder.append(indent(indentLevel + 1)).append('"').append(escape(iterator.next())).append('"');
            if (iterator.hasNext()) {
                builder.append(',');
            }
            builder.append('\n');
        }
        builder.append(indent(indentLevel)).append(']');
        if (trailingComma) {
            builder.append(',');
        }
        builder.append('\n');
    }

    private static void field(StringBuilder builder, int indentLevel, String name, String value, boolean trailingComma) {
        builder.append(indent(indentLevel))
                .append('"').append(name).append("\": ")
                .append('"').append(escape(value)).append('"');
        if (trailingComma) {
            builder.append(',');
        }
        builder.append('\n');
    }

    private static void numberField(StringBuilder builder, int indentLevel, String name, double value, boolean trailingComma) {
        builder.append(indent(indentLevel))
                .append('"').append(name).append("\": ")
                .append(Double.toString(value));
        if (trailingComma) {
            builder.append(',');
        }
        builder.append('\n');
    }

    private static void numberField(StringBuilder builder, int indentLevel, String name, long value, boolean trailingComma) {
        builder.append(indent(indentLevel))
                .append('"').append(name).append("\": ")
                .append(value);
        if (trailingComma) {
            builder.append(',');
        }
        builder.append('\n');
    }

    private static void booleanField(StringBuilder builder, int indentLevel, String name, boolean value, boolean trailingComma) {
        builder.append(indent(indentLevel))
                .append('"').append(name).append("\": ")
                .append(value);
        if (trailingComma) {
            builder.append(',');
        }
        builder.append('\n');
    }

    private static String sanitize(String value) {
        return value.replaceAll("[^a-zA-Z0-9._-]+", "-");
    }

    private static String indent(int level) {
        return "  ".repeat(level);
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n")
                .replace("\t", "\\t");
    }
}
