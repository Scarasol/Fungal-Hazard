package com.scarasol.fungalhazard.entity.ai.surface;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

public final class SurfacePathSupport {

    private SurfacePathSupport() {
    }

    public static EnumSet<Direction> getSupportedSides(SurfaceWorldView world, BlockPos pos) {
        EnumSet<Direction> sides = EnumSet.noneOf(Direction.class);
        if (!world.isTraversableSpace(pos)) {
            return sides;
        }

        for (Direction side : Direction.values()) {
            BlockPos supportPos = pos.relative(side);
            if (SurfaceShapeGeometry.supportsAttachmentFace(world, supportPos, side)) {
                sides.add(side);
            }
        }
        return sides;
    }

    public static boolean supportsSide(SurfaceWorldView world, BlockPos pos, Direction side) {
        return world.isTraversableSpace(pos) && SurfaceShapeGeometry.supportsAttachmentFace(world, pos.relative(side), side);
    }

    public static List<Direction> tangentialDirections(Direction side) {
        List<Direction> directions = new ArrayList<>(4);
        for (Direction direction : Direction.values()) {
            if (direction.getAxis() != side.getAxis()) {
                directions.add(direction);
            }
        }
        return directions;
    }
}
