package com.scarasol.fungalhazard.entity.ai.surface.execution;

import net.minecraft.world.phys.Vec3;

import java.util.List;

public record SurfacePathFollowerResult(
        SurfacePathFollowerStatus status,
        boolean success,
        int tickCount,
        int pathNodeCount,
        int stepCount,
        double averageStepLength,
        int pauseTicks,
        int maxPauseStreak,
        int recoveryCount,
        int replanCount,
        Vec3 finalPosition,
        String message,
        List<String> executionTrace
) {
}
