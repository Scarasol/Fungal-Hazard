package com.scarasol.fungalhazard.entity.ai.surface.execution.framework;

public record TopLevelExecutionObservation(
        TopLevelImplementationId implementation,
        String profileName,
        String bodyProfile,
        String speedProfile,
        double stepDistancePerTick,
        String scenarioName,
        TopLevelExecutionObservationStatus status,
        boolean success,
        boolean correct,
        long runtimeNanos,
        int tickCount,
        int pathNodeCount,
        int stepCount,
        double averageStepLength,
        int pauseTicks,
        int maxPauseStreak,
        int recoveryCount,
        int replanCount,
        String message,
        TopLevelExecutionDiagnostics diagnostics
) {

    public static TopLevelExecutionObservation pending(TopLevelImplementationId implementation,
                                                       String profileName,
                                                       String bodyProfile,
                                                       String speedProfile,
                                                       double stepDistancePerTick,
                                                       String scenarioName) {
        return new TopLevelExecutionObservation(
                implementation,
                profileName,
                bodyProfile,
                speedProfile,
                stepDistancePerTick,
                scenarioName,
                TopLevelExecutionObservationStatus.NOT_IMPLEMENTED,
                false,
                false,
                -1L,
                -1,
                -1,
                -1,
                -1.0D,
                -1,
                -1,
                -1,
                -1,
                "adapter not wired",
                TopLevelExecutionDiagnostics.empty()
        );
    }

    public boolean completed() {
        return status == TopLevelExecutionObservationStatus.PASSED
                || status == TopLevelExecutionObservationStatus.FAILED;
    }
}
