package com.scarasol.fungalhazard.entity.ai.surface;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** A surface node identifies one connected body-center region on a contact face. */
public record SurfacePathNode(BlockPos pos, Direction side, int region) {

    public static final int ANY_REGION = -1;

    public SurfacePathNode(BlockPos pos, Direction side) {
        this(pos, side, ANY_REGION);
    }

    public SurfacePathNode withRegion(int region) {
        return new SurfacePathNode(pos, side, region);
    }
}
