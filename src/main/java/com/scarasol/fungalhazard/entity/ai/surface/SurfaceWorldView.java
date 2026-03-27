package com.scarasol.fungalhazard.entity.ai.surface;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.shapes.VoxelShape;

public interface SurfaceWorldView {

    VoxelShape collisionShape(BlockPos pos);

    default boolean isSolid(BlockPos pos) {
        return !collisionShape(pos).isEmpty();
    }

    default boolean isTraversableSpace(BlockPos pos) {
        return collisionShape(pos).isEmpty();
    }

    default boolean isEmpty(BlockPos pos) {
        return !isSolid(pos);
    }

    default boolean isClimbable(BlockPos pos) {
        return isSolid(pos);
    }
}
