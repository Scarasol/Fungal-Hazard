package com.scarasol.fungalhazard.entity.ai.surface;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class LevelSurfaceWorldView implements SurfaceWorldView {

    private final ServerLevel level;

    public LevelSurfaceWorldView(ServerLevel level) {
        this.level = level;
    }

    @Override
    public VoxelShape collisionShape(BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        VoxelShape shape = state.getCollisionShape(level, pos);
        return shape.isEmpty() ? Shapes.empty() : shape;
    }

    public ServerLevel level() {
        return level;
    }
}
