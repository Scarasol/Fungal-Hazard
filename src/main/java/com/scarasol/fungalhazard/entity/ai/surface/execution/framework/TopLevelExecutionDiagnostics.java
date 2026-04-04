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
        PlannerTraceSummary plannerTrace,
        TimingSummary timing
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
                PlannerTraceSummary.empty(),
                TimingSummary.empty()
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
                plannerTrace,
                timing
        );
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
            String failureCategory,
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
            return new TimingSummary(0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L);
        }
    }
}
