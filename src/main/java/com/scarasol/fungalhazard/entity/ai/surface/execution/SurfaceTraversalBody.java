package com.scarasol.fungalhazard.entity.ai.surface.execution;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public record SurfaceTraversalBody(double width, double height) {

    public SurfaceTraversalBody {
        if (width <= 0.0D) {
            throw new IllegalArgumentException("width must be positive");
        }
        if (height <= 0.0D) {
            throw new IllegalArgumentException("height must be positive");
        }
    }

    public double halfWidth() {
        return width * 0.5D;
    }

    public double halfHeight() {
        return height * 0.5D;
    }

    public double sizeOnAxis(Direction.Axis axis) {
        return axis == Direction.Axis.Y ? height : width;
    }

    public AABB aabbAt(Vec3 center) {
        return new AABB(
                center.x - halfWidth(),
                center.y - halfHeight(),
                center.z - halfWidth(),
                center.x + halfWidth(),
                center.y + halfHeight(),
                center.z + halfWidth()
        );
    }
}
