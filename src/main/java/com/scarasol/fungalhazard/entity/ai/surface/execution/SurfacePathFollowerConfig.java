package com.scarasol.fungalhazard.entity.ai.surface.execution;

public record SurfacePathFollowerConfig(
        double stepDistancePerTick,
        double waypointReachDistance,
        int stallTimeoutTicks,
        int maxTicks,
        double minimumProgressPerTick,
        int maxRecoveryAttemptsPerEdge,
        boolean allowEdgeRebuildRecovery,
        boolean allowLogicalRollbackRecovery,
        boolean allowExplicitInvalidation,
        boolean allowGlobalReplanRecovery,
        boolean captureTickTrace
) {

    public SurfacePathFollowerConfig {
        if (stepDistancePerTick <= 0.0D) {
            throw new IllegalArgumentException("stepDistancePerTick must be positive");
        }
        if (waypointReachDistance <= 0.0D) {
            throw new IllegalArgumentException("waypointReachDistance must be positive");
        }
        if (stallTimeoutTicks <= 0) {
            throw new IllegalArgumentException("stallTimeoutTicks must be positive");
        }
        if (maxTicks <= 0) {
            throw new IllegalArgumentException("maxTicks must be positive");
        }
        if (minimumProgressPerTick < 0.0D) {
            throw new IllegalArgumentException("minimumProgressPerTick cannot be negative");
        }
        if (maxRecoveryAttemptsPerEdge <= 0) {
            throw new IllegalArgumentException("maxRecoveryAttemptsPerEdge must be positive");
        }
    }

    public static SurfacePathFollowerConfig v1Default() {
        return new SurfacePathFollowerConfig(
                0.25D,
                0.08D,
                8,
                512,
                1.0E-4D,
                1,
                false,
                false,
                false,
                false,
                false
        );
    }

    public static SurfacePathFollowerConfig v2Default() {
        return new SurfacePathFollowerConfig(
                0.25D,
                0.08D,
                8,
                512,
                1.0E-4D,
                3,
                true,
                true,
                true,
                true,
                false
        );
    }

    public SurfacePathFollowerConfig withStepDistancePerTick(double stepDistancePerTick) {
        return new SurfacePathFollowerConfig(
                stepDistancePerTick,
                waypointReachDistance,
                stallTimeoutTicks,
                maxTicks,
                minimumProgressPerTick,
                maxRecoveryAttemptsPerEdge,
                allowEdgeRebuildRecovery,
                allowLogicalRollbackRecovery,
                allowExplicitInvalidation,
                allowGlobalReplanRecovery,
                captureTickTrace
        );
    }

    public SurfacePathFollowerConfig withTickTrace(boolean captureTickTrace) {
        return new SurfacePathFollowerConfig(
                stepDistancePerTick,
                waypointReachDistance,
                stallTimeoutTicks,
                maxTicks,
                minimumProgressPerTick,
                maxRecoveryAttemptsPerEdge,
                allowEdgeRebuildRecovery,
                allowLogicalRollbackRecovery,
                allowExplicitInvalidation,
                allowGlobalReplanRecovery,
                captureTickTrace
        );
    }
}
