package com.scarasol.fungalhazard.entity.ai.surface;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public interface SurfacePathFinder {

    @Nullable
    List<SurfacePathNode> findPath(SurfaceWorldView world, BlockPos startPos, Direction startSide, BlockPos goalPos, Direction goalSide);
}
