package com.scarasol.fungalhazard.entity.ai.surface.test;

import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionCapabilityTier;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionScenarioFamily;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public record SurfacePathScenario(
        String name,
        ExecutionScenarioFamily family,
        ExecutionCapabilityTier executionTier,
        GridWorldView world,
        BlockPos startPos,
        Direction startSide,
        BlockPos goalPos,
        Direction goalSide,
        int minimumLength,
        boolean requireSideChange
) {
}
