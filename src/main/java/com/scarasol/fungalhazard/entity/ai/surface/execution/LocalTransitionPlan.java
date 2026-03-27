package com.scarasol.fungalhazard.entity.ai.surface.execution;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public record LocalTransitionPlan(
        TransitionKind kind,
        SurfacePathNode fromNode,
        SurfacePathNode toNode,
        Vec3 startPoint,
        List<LocalWaypoint> waypoints
) {

    public LocalTransitionPlan {
        waypoints = List.copyOf(waypoints);
    }
}
