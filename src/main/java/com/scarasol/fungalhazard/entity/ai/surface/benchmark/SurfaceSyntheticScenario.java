package com.scarasol.fungalhazard.entity.ai.surface.benchmark;

import net.minecraft.core.BlockPos;

public record SurfaceSyntheticScenario(
        String name,
        String category,
        VoxelSurfaceWorldView world,
        BlockPos startPos,
        BlockPos goalPos
) {
    public BlockPos minBounds() {
        return new BlockPos(
                Math.min(world.minBounds().getX(), Math.min(startPos.getX(), goalPos.getX())),
                Math.min(world.minBounds().getY(), Math.min(startPos.getY(), goalPos.getY())),
                Math.min(world.minBounds().getZ(), Math.min(startPos.getZ(), goalPos.getZ()))
        );
    }

    public BlockPos maxBounds() {
        return new BlockPos(
                Math.max(world.maxBounds().getX(), Math.max(startPos.getX(), goalPos.getX())),
                Math.max(world.maxBounds().getY(), Math.max(startPos.getY(), goalPos.getY())),
                Math.max(world.maxBounds().getZ(), Math.max(startPos.getZ(), goalPos.getZ()))
        );
    }
}
