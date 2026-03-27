package com.scarasol.fungalhazard.entity.ai.surface.execution;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

public record LocalWaypoint(Vec3 target, WaypointRole role, EnumSet<Direction> allowedSides) {

    public LocalWaypoint {
        allowedSides = allowedSides.isEmpty() ? EnumSet.noneOf(Direction.class) : EnumSet.copyOf(allowedSides);
    }
}
