package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public enum PartialBlockType {
    FULL_BLOCK(PartialBlockFamily.FULL_BLOCK, shapeBox(0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D)),
    BOTTOM_SLAB(PartialBlockFamily.HALF_SLAB, shapeBox(0.0D, 0.0D, 0.0D, 1.0D, 0.5D, 1.0D)),
    TOP_SLAB(PartialBlockFamily.HALF_SLAB, shapeBox(0.0D, 0.5D, 0.0D, 1.0D, 1.0D, 1.0D)),
    STAIR_EAST(PartialBlockFamily.STAIR, Shapes.or(
            shapeBox(0.0D, 0.0D, 0.0D, 1.0D, 0.5D, 1.0D),
            shapeBox(0.5D, 0.5D, 0.0D, 1.0D, 1.0D, 1.0D)
    )),
    STAIR_NORTH(PartialBlockFamily.STAIR, Shapes.or(
            shapeBox(0.0D, 0.0D, 0.0D, 1.0D, 0.5D, 1.0D),
            shapeBox(0.0D, 0.5D, 0.0D, 1.0D, 1.0D, 0.5D)
    )),
    TRAPDOOR_FLOOR(PartialBlockFamily.TRAPDOOR, shapeBox(0.0D, 0.0D, 0.0D, 1.0D, 0.1875D, 1.0D)),
    TRAPDOOR_CEILING(PartialBlockFamily.TRAPDOOR, shapeBox(0.0D, 0.8125D, 0.0D, 1.0D, 1.0D, 1.0D)),
    // Vanilla OPEN=true, FACING=NORTH occupies the south edge of the block (z = 13..16), not the north edge.
    TRAPDOOR_WALL_NORTH(PartialBlockFamily.TRAPDOOR, shapeBox(0.0D, 0.0D, 0.8125D, 1.0D, 1.0D, 1.0D)),
    FENCE_CROSS(PartialBlockFamily.FENCE, shapeBox(0.375D, 0.0D, 0.375D, 0.625D, 1.5D, 0.625D)),
    IRON_BARS_POST(PartialBlockFamily.IRON_BARS, shapeBox(0.4375D, 0.0D, 0.4375D, 0.5625D, 1.0D, 0.5625D)),
    IRON_BARS_EW(PartialBlockFamily.IRON_BARS, Shapes.or(
            shapeBox(0.4375D, 0.0D, 0.4375D, 0.5625D, 1.0D, 0.5625D),
            shapeBox(0.0D, 0.0D, 0.4375D, 1.0D, 1.0D, 0.5625D)
    )),
    IRON_BARS_CROSS(PartialBlockFamily.IRON_BARS, Shapes.or(
            shapeBox(0.4375D, 0.0D, 0.4375D, 0.5625D, 1.0D, 0.5625D),
            shapeBox(0.4375D, 0.0D, 0.0D, 0.5625D, 1.0D, 1.0D),
            shapeBox(0.0D, 0.0D, 0.4375D, 1.0D, 1.0D, 0.5625D)
    ));

    private final PartialBlockFamily family;
    private final VoxelShape shape;

    PartialBlockType(PartialBlockFamily family, VoxelShape shape) {
        this.family = family;
        this.shape = shape;
    }

    public PartialBlockFamily family() {
        return family;
    }

    public VoxelShape shape() {
        return shape;
    }

    private static VoxelShape shapeBox(double minX, double minY, double minZ,
                                       double maxX, double maxY, double maxZ) {
        return Shapes.box(minX, minY, minZ, maxX, maxY, maxZ);
    }
}
