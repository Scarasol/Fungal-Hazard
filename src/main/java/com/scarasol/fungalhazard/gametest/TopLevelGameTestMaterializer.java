package com.scarasol.fungalhazard.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.LinkedHashMap;
import java.util.Map;

final class TopLevelGameTestMaterializer {

    private static final int CLEAR_MARGIN = 3;
    private static final int UPDATE_FLAGS = Block.UPDATE_ALL;

    private TopLevelGameTestMaterializer() {
    }

    static Placement place(ServerLevel level, BlockPos origin, TopLevelGameTestFixture fixture) {
        BlockPos min = minPos(fixture);
        BlockPos max = maxPos(fixture);

        BlockPos worldMin = translate(min, min, origin);
        BlockPos worldMax = translate(max, min, origin);
        BlockPos clearMin = worldMin.offset(-CLEAR_MARGIN, -CLEAR_MARGIN, -CLEAR_MARGIN);
        BlockPos clearMax = worldMax.offset(CLEAR_MARGIN, CLEAR_MARGIN, CLEAR_MARGIN);

        Map<BlockPos, BlockState> snapshot = new LinkedHashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(clearMin, clearMax)) {
            snapshot.put(pos.immutable(), level.getBlockState(pos));
        }

        for (BlockPos pos : snapshot.keySet()) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), UPDATE_FLAGS);
        }
        for (TopLevelGameTestFixture.Placement placement : fixture.placements()) {
            level.setBlock(translate(placement.pos(), min, origin), placement.state(), UPDATE_FLAGS);
        }

        return new Placement(
                level,
                snapshot,
                translate(fixture.startPos(), min, origin),
                fixture.startSide(),
                translate(fixture.goalPos(), min, origin),
                fixture.goalSide(),
                translatePath(fixture.explicitPath(), min, origin),
                translatePath(fixture.referencePath(), min, origin)
        );
    }

    private static BlockPos minPos(TopLevelGameTestFixture fixture) {
        BlockPos min = fixture.startPos();
        min = min(min, fixture.goalPos());
        for (TopLevelGameTestFixture.Placement placement : fixture.placements()) {
            min = min(min, placement.pos());
        }
        return min;
    }

    private static BlockPos maxPos(TopLevelGameTestFixture fixture) {
        BlockPos max = fixture.startPos();
        max = max(max, fixture.goalPos());
        for (TopLevelGameTestFixture.Placement placement : fixture.placements()) {
            max = max(max, placement.pos());
        }
        return max;
    }

    private static BlockPos min(BlockPos left, BlockPos right) {
        return new BlockPos(
                Math.min(left.getX(), right.getX()),
                Math.min(left.getY(), right.getY()),
                Math.min(left.getZ(), right.getZ())
        );
    }

    private static BlockPos max(BlockPos left, BlockPos right) {
        return new BlockPos(
                Math.max(left.getX(), right.getX()),
                Math.max(left.getY(), right.getY()),
                Math.max(left.getZ(), right.getZ())
        );
    }

    private static BlockPos translate(BlockPos localPos, BlockPos localMin, BlockPos origin) {
        return origin.offset(
                localPos.getX() - localMin.getX(),
                localPos.getY() - localMin.getY(),
                localPos.getZ() - localMin.getZ()
        );
    }

    private static java.util.List<com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode> translatePath(
            java.util.List<com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode> path,
            BlockPos min,
            BlockPos origin) {
        if (path.isEmpty()) {
            return java.util.List.of();
        }
        java.util.List<com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode> translated = new java.util.ArrayList<>();
        for (com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode node : path) {
            translated.add(new com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode(
                    translate(node.pos(), min, origin),
                    node.side(),
                    node.region()
            ));
        }
        return java.util.List.copyOf(translated);
    }

    record Placement(
            ServerLevel level,
            Map<BlockPos, BlockState> snapshot,
            BlockPos startPos,
            net.minecraft.core.Direction startSide,
            BlockPos goalPos,
            net.minecraft.core.Direction goalSide,
            java.util.List<com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode> explicitPath,
            java.util.List<com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode> referencePath
    ) implements AutoCloseable {
        @Override
        public void close() {
            for (Map.Entry<BlockPos, BlockState> entry : snapshot.entrySet()) {
                level.setBlock(entry.getKey(), entry.getValue(), UPDATE_FLAGS);
            }
        }
    }
}
