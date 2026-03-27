package com.scarasol.fungalhazard.entity.ai.surface.execution;

import net.minecraft.world.phys.Vec3;

public record SurfacePathFollowerSnapshot(
        SurfacePathFollowerStatus status,
        int edgeIndex,
        int waypointIndex,
        boolean hasActivePlan,
        boolean hasNextPlan,
        boolean hasFallbackPlan,
        Vec3 currentPosition,
        AttachmentState attachmentState,
        TransitionKind activeKind
) {
}
