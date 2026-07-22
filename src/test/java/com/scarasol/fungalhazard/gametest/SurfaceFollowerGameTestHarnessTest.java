package com.scarasol.fungalhazard.gametest;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollower;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerConfig;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;
import com.scarasol.fungalhazard.entity.ai.surface.test.GridWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SurfaceFollowerGameTestHarnessTest {

    private static final SurfaceTraversalBody BODY = new SurfaceTraversalBody(0.7D, 0.5D);
    private static final List<SurfacePathNode> TWO_NODE_PATH = List.of(
            new SurfacePathNode(new BlockPos(0, 1, 0), Direction.DOWN),
            new SurfacePathNode(new BlockPos(1, 1, 0), Direction.DOWN)
    );

    @Test
    void measuresOnlyFollowerCallsAndExcludesObserverWork() {
        GridWorldView world = GridWorldView.builder()
                .fill(0, 0, 0, 1, 0, 0)
                .build();
        SurfacePathFollowerConfig config = SurfacePathFollowerConfig.v1Default();
        AtomicLong clock = new AtomicLong();
        AtomicInteger observations = new AtomicInteger();

        SurfaceFollowerGameTestHarness.Run run = SurfaceFollowerGameTestHarness.run(
                new SurfacePathFollower(config),
                world,
                BODY,
                TWO_NODE_PATH,
                (before, beforeResult, after, afterResult) -> {
                    observations.incrementAndGet();
                    clock.addAndGet(1_000L);
                    return Map.of("scope", "test-observer");
                },
                () -> clock.getAndAdd(10L)
        );

        assertTrue(run.result().success());
        assertEquals((run.result().tickCount() + 1L) * 10L, run.productionNanos());
        assertEquals(run.result().tickCount() + 1, observations.get());
        assertEquals(run.result().tickCount() + 1, run.tickTrace().size());
    }

    @Test
    void continuousAnalysisRejectsAFullEdgeWhoseTickPrefixCannotMove() {
        SurfaceWorldView prefixBlockingWorld = new SurfaceWorldView() {
            @Override
            public VoxelShape collisionShape(BlockPos pos) {
                return pos.getY() == 0 && pos.getZ() == 0 && pos.getX() >= 0 && pos.getX() <= 1
                        ? Shapes.block()
                        : Shapes.empty();
            }

            @Override
            public boolean canMove(AABB box, Vec3 delta) {
                if (Math.abs(delta.x) > 1.0E-6D && Math.abs(delta.x) < 0.5D) {
                    return false;
                }
                return SurfaceWorldView.super.canMove(box, delta);
            }
        };

        SurfaceFollowerGameTestHarness.Analysis analysis = SurfaceFollowerGameTestHarness.analyze(
                prefixBlockingWorld,
                BODY,
                TWO_NODE_PATH,
                SurfacePathFollowerConfig.v2Default()
        );

        assertFalse(analysis.executable());
        assertEquals(0, analysis.failedEdgeIndex());
        assertTrue(analysis.message().contains("COLLISION"), analysis.message());
    }
}
