package com.scarasol.fungalhazard.entity.ai.surface;

import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollower;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerConfig;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerResult;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;
import com.scarasol.fungalhazard.entity.ai.surface.test.GridWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SurfacePathFollowerTickTraceTest {

    @Test
    void capturesStructuredTickTraceOnlyWhenRequested() {
        GridWorldView world = GridWorldView.builder()
                .fill(0, 0, 0, 2, 0, 0)
                .build();
        List<SurfacePathNode> path = List.of(
                new SurfacePathNode(new BlockPos(0, 1, 0), Direction.DOWN),
                new SurfacePathNode(new BlockPos(1, 1, 0), Direction.DOWN)
        );
        SurfaceTraversalBody body = new SurfaceTraversalBody(0.6D, 0.9D);

        SurfacePathFollowerResult traced = new SurfacePathFollower(
                SurfacePathFollowerConfig.v2Default().withTickTrace(true)
        ).follow(world, body, path);
        SurfacePathFollowerResult untraced = new SurfacePathFollower(
                SurfacePathFollowerConfig.v2Default()
        ).follow(world, body, path);

        assertTrue(traced.success());
        assertFalse(traced.tickTrace().isEmpty());
        assertEquals("begin", traced.tickTrace().get(0).phase());
        assertFalse(traced.tickTrace().get(traced.tickTrace().size() - 1).status().isEmpty());
        assertTrue(untraced.tickTrace().isEmpty());
    }
}
