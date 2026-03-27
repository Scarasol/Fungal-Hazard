package com.scarasol.fungalhazard.gametest;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

record TopLevelGameTestFixture(
        String scenarioName,
        List<Placement> placements,
        BlockPos startPos,
        Direction startSide,
        BlockPos goalPos,
        Direction goalSide,
        List<SurfacePathNode> explicitPath,
        List<SurfacePathNode> referencePath
) {

    TopLevelGameTestFixture {
        placements = List.copyOf(placements);
        explicitPath = List.copyOf(explicitPath);
        referencePath = List.copyOf(referencePath);
    }

    boolean usesExplicitPath() {
        return !explicitPath.isEmpty();
    }

    static Placement block(int x, int y, int z, BlockState state) {
        return new Placement(new BlockPos(x, y, z), state);
    }

    record Placement(BlockPos pos, BlockState state) {
    }
}
