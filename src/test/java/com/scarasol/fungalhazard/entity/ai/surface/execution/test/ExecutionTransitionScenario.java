package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.test.GridWorldView;

public record ExecutionTransitionScenario(
        String name,
        ExecutionScenarioFamily family,
        ExecutionCapabilityTier capabilityTier,
        GridWorldView world,
        SurfaceTraversalBody body,
        SurfacePathNode fromNode,
        SurfacePathNode toNode,
        boolean expectedFeasible
) {
}
