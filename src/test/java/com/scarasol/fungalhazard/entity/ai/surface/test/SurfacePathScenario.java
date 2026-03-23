package com.scarasol.fungalhazard.entity.ai.surface.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public record SurfacePathScenario(
        String name,
        GridWorldView world,
        BlockPos startPos,
        Direction startSide,
        BlockPos goalPos,
        Direction goalSide,
        int minimumLength,
        boolean requireSideChange
) {
}
