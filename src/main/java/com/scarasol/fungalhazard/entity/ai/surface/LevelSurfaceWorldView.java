package com.scarasol.fungalhazard.entity.ai.surface;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

public class LevelSurfaceWorldView implements SurfaceWorldView {

    private final ServerLevel level;

    public LevelSurfaceWorldView(ServerLevel level) {
        this.level = level;
    }

    @Override
    public boolean isSolid(BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.getCollisionShape(level, pos).isEmpty();
    }

    public ServerLevel level() {
        return level;
    }
}
