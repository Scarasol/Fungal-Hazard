package com.scarasol.fungalhazard.entity.ai.surface.execution;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** A local movement target with distinct support rules for travel and arrival. */
public record LocalWaypoint(
        Vec3 target,
        WaypointRole role,
        EnumSet<Direction> travelSides,
        EnumSet<Direction> arrivalSides
) {

    public LocalWaypoint {
        travelSides = copyOf(travelSides);
        arrivalSides = copyOf(arrivalSides);
    }

    private static EnumSet<Direction> copyOf(EnumSet<Direction> sides) {
        return sides.isEmpty() ? EnumSet.noneOf(Direction.class) : EnumSet.copyOf(sides);
    }
}
