package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;
import com.scarasol.fungalhazard.entity.ai.surface.test.SurfacePathScenario;

public record ExecutionReadinessProfile(
        String name,
        ExecutionCapabilityTier targetTier,
        SurfaceTraversalBody body,
        double minimumSuccessRate
) {

    public boolean includes(SurfacePathScenario scenario) {
        return targetTier.includes(scenario.executionTier());
    }
}
