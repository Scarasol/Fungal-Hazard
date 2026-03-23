package com.scarasol.fungalhazard.entity.ai.surface;

import net.minecraft.core.BlockPos;

public interface SurfaceWorldView {

    boolean isSolid(BlockPos pos);

    default boolean isEmpty(BlockPos pos) {
        return !isSolid(pos);
    }

    default boolean isClimbable(BlockPos pos) {
        return isSolid(pos);
    }
}
