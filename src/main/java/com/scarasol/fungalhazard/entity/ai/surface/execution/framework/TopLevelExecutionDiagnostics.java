package com.scarasol.fungalhazard.entity.ai.surface.execution.framework;

import java.util.List;

public record TopLevelExecutionDiagnostics(
        TopLevelExecutionPathSource pathSource,
        String resolvedPathSignature,
        int resolvedPathNodeCount,
        boolean resolvedPathExecutable,
        String resolvedPathExecutionMessage,
        int resolvedPathFailedEdgeIndex,
        String resolvedPathFailedEdge,
        boolean referencePathAvailable,
        String referencePathSignature,
        int referencePathNodeCount,
        boolean referencePathExecutable,
        String referencePathExecutionMessage,
        boolean resolvedPathMatchesReference,
        PlannerDecisionSummary plannerDecision,
        PlannerTraceSummary plannerTrace,
        TimingSummary timing,
        List<String> executionTrace,
        String executionTickTracePath
) {

    public static TopLevelExecutionDiagnostics empty() {
        return new TopLevelExecutionDiagnostics(
                TopLevelExecutionPathSource.MISSING,
                "",
                -1,
                false,
                "",
                -1,
                "",
                false,
                "",
                -1,
                false,
                "",
                false,
                PlannerDecisionSummary.empty(),
                PlannerTraceSummary.empty(),
                TimingSummary.empty(),
                List.of(),
                ""
        );
    }

    public TopLevelExecutionDiagnostics withTiming(TimingSummary timing) {
        return new TopLevelExecutionDiagnostics(
                pathSource,
                resolvedPathSignature,
                resolvedPathNodeCount,
                resolvedPathExecutable,
                resolvedPathExecutionMessage,
                resolvedPathFailedEdgeIndex,
                resolvedPathFailedEdge,
                referencePathAvailable,
                referencePathSignature,
                referencePathNodeCount,
                referencePathExecutable,
                referencePathExecutionMessage,
                resolvedPathMatchesReference,
                plannerDecision,
                plannerTrace,
                timing,
                executionTrace,
                executionTickTracePath
        );
    }

    public TopLevelExecutionDiagnostics withExecutionTrace(List<String> executionTrace) {
        return new TopLevelExecutionDiagnostics(
                pathSource,
                resolvedPathSignature,
                resolvedPathNodeCount,
                resolvedPathExecutable,
                resolvedPathExecutionMessage,
                resolvedPathFailedEdgeIndex,
                resolvedPathFailedEdge,
                referencePathAvailable,
                referencePathSignature,
                referencePathNodeCount,
                referencePathExecutable,
                referencePathExecutionMessage,
                resolvedPathMatchesReference,
                plannerDecision,
                plannerTrace,
                timing,
                List.copyOf(executionTrace),
                executionTickTracePath
        );
    }

    public TopLevelExecutionDiagnostics withExecutionTickTracePath(String executionTickTracePath) {
        return new TopLevelExecutionDiagnostics(
                pathSource,
                resolvedPathSignature,
                resolvedPathNodeCount,
                resolvedPathExecutable,
                resolvedPathExecutionMessage,
                resolvedPathFailedEdgeIndex,
                resolvedPathFailedEdge,
                referencePathAvailable,
                referencePathSignature,
                referencePathNodeCount,
                referencePathExecutable,
                referencePathExecutionMessage,
                resolvedPathMatchesReference,
                plannerDecision,
                plannerTrace,
                timing,
                executionTrace,
                executionTickTracePath == null ? "" : executionTickTracePath
        );
    }

    public record PlannerDecisionSummary(
            boolean executionAwarePathFound,
            boolean executionAwareTraceGenerated,
            String executionAwareRejectionReason,
            boolean directPathFound,
            boolean directPathAccepted,
            String directPathRejectionReason,
            String directPathSignature,
            String directPathRejectedNode,
            boolean plannerFallbackPathFound,
            boolean plannerFallbackAccepted,
            String plannerFallbackRejectionReason,
            String plannerFallbackPathSignature,
            String plannerFallbackRejectedNode,
            List<String> startSupportedSides,
            List<String> goalSupportedSides,
            List<String> startSideDecisions,
            List<String> goalSideDecisions
    ) {
        public static PlannerDecisionSummary empty() {
            return new PlannerDecisionSummary(
                    false,
                    false,
                    "",
                    false,
                    false,
                    "",
                    "",
                    "",
                    false,
                    false,
                    "",
                    "",
                    "",
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of()
            );
        }
    }

    public record PlannerTraceSummary(
            boolean available,
            String traceFile,
            String startSide,
            String goalSide,
            boolean goalTouched,
            float closestDistanceToGoal,
            int expansionCount,
            int acceptedNeighborCount,
            List<PlannerAttemptSummary> attempts
    ) {
        public static PlannerTraceSummary empty() {
            return new PlannerTraceSummary(false, "", "", "", false, -1.0f, 0, 0, List.of());
        }
    }

    public record PlannerAttemptSummary(
            int attempt,
            String candidatePathSignature,
            boolean candidateExecutable,
            String candidateExecutionMessage,
            String candidateFailedEdge,
            String failureCategory,
            String failureReason,
            String failureNodesSignature,
            long searchNanos,
            long candidateRejectNanos,
            long totalNanos
    ) {
    }

    public record TimingSummary(
            long materializeNanos,
            long resolvePathNanos,
            long diagnosticsNanos,
            long followNanos,
            long executionAwarePlanningNanos,
            long plannerTraceNanos,
            long directAStarNanos,
            long plannerFallbackNanos,
            long plannerSearchNanos,
            long plannerCandidateRejectNanos,
            long plannerOccupancyNanos,
            long plannerOccupancyChecks,
            long plannerTransitionNanos,
            long plannerTransitionChecks
    ) {
        public static TimingSummary empty() {
            return new TimingSummary(0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L);
        }
    }
}
