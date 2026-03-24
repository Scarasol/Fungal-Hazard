package com.scarasol.fungalhazard.entity.ai.surface.benchmark;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.LinkedHashMap;
import java.util.Map;

public final class SurfaceScenarioMaterializer {

    private static final int CLEAR_MARGIN = 3;
    private static final int UPDATE_FLAGS = Block.UPDATE_ALL;

    private SurfaceScenarioMaterializer() {
    }

    public static Placement place(ServerLevel level, BlockPos origin, SurfaceSyntheticScenario scenario) {
        BlockPos localMin = scenario.minBounds();
        BlockPos localMax = scenario.maxBounds();

        BlockPos worldMin = translate(localMin, localMin, origin);
        BlockPos worldMax = translate(localMax, localMin, origin);
        BlockPos clearMin = worldMin.offset(-CLEAR_MARGIN, -CLEAR_MARGIN, -CLEAR_MARGIN);
        BlockPos clearMax = worldMax.offset(CLEAR_MARGIN, CLEAR_MARGIN, CLEAR_MARGIN);

        Map<BlockPos, BlockState> snapshot = new LinkedHashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(clearMin, clearMax)) {
            snapshot.put(pos.immutable(), level.getBlockState(pos));
        }

        for (BlockPos pos : snapshot.keySet()) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), UPDATE_FLAGS);
        }

        BlockState solidState = Blocks.STONE.defaultBlockState();
        for (BlockPos localSolid : scenario.world().solidBlocks()) {
            level.setBlock(translate(localSolid, localMin, origin), solidState, UPDATE_FLAGS);
        }

        return new Placement(
                level,
                snapshot,
                translate(scenario.startPos(), localMin, origin),
                translate(scenario.goalPos(), localMin, origin),
                clearMin,
                clearMax
        );
    }

    private static BlockPos translate(BlockPos localPos, BlockPos localMin, BlockPos origin) {
        return origin.offset(
                localPos.getX() - localMin.getX(),
                localPos.getY() - localMin.getY(),
                localPos.getZ() - localMin.getZ()
        );
    }

    public record Placement(
            ServerLevel level,
            Map<BlockPos, BlockState> snapshot,
            BlockPos startPos,
            BlockPos goalPos,
            BlockPos clearMin,
            BlockPos clearMax
    ) implements AutoCloseable {
        @Override
        public void close() {
            for (Map.Entry<BlockPos, BlockState> entry : snapshot.entrySet()) {
                level.setBlock(entry.getKey(), entry.getValue(), UPDATE_FLAGS);
            }
        }
    }
}
