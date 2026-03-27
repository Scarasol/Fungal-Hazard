package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;

public final class ExecutionReadinessProfiles {

    private ExecutionReadinessProfiles() {
    }

    public static ExecutionReadinessProfile v1FoundationSmall() {
        return new ExecutionReadinessProfile(
                "v1-foundation-small",
                ExecutionCapabilityTier.V1_FOUNDATION,
                ExecutionBodyProfiles.SMALL_BODY,
                1.0D
        );
    }

    public static ExecutionReadinessProfile v1FoundationDefault() {
        return new ExecutionReadinessProfile(
                "v1-foundation-default",
                ExecutionCapabilityTier.V1_FOUNDATION,
                ExecutionBodyProfiles.DEFAULT_BODY,
                1.0D
        );
    }

    public static ExecutionReadinessProfile v1FoundationLarge() {
        return new ExecutionReadinessProfile(
                "v1-foundation-large",
                ExecutionCapabilityTier.V1_FOUNDATION,
                ExecutionBodyProfiles.LARGE_BODY,
                1.0D
        );
    }

    public static ExecutionReadinessProfile v2EnhancedSmall() {
        return new ExecutionReadinessProfile(
                "v2-enhanced-small",
                ExecutionCapabilityTier.V2_ENHANCED,
                ExecutionBodyProfiles.SMALL_BODY,
                1.0D
        );
    }

    public static ExecutionReadinessProfile v2EnhancedDefault() {
        return new ExecutionReadinessProfile(
                "v2-enhanced-default",
                ExecutionCapabilityTier.V2_ENHANCED,
                ExecutionBodyProfiles.DEFAULT_BODY,
                1.0D
        );
    }

    public static ExecutionReadinessProfile v2EnhancedLarge() {
        return new ExecutionReadinessProfile(
                "v2-enhanced-large",
                ExecutionCapabilityTier.V2_ENHANCED,
                ExecutionBodyProfiles.LARGE_BODY,
                1.0D
        );
    }
}
