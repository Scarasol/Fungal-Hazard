package com.scarasol.fungalhazard.entity.ai.surface.execution;

import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public record SurfacePathFollowerTickTrace(
        int tick,
        String phase,
        String status,
        int edgeIndex,
        int waypointIndex,
        Vec3 position,
        @Nullable Vec3 target,
        double distanceToTarget,
        String transitionKind,
        String primarySide,
        boolean transitioning,
        int recoveryCount,
        int replanCount,
        String message
) {
}
