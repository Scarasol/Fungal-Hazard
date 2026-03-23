package com.scarasol.fungalhazard.entity.ai.surface;

import com.scarasol.fungalhazard.entity.ai.surface.reference.inspired.NyfInspiredSurfacePathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.test.GridWorldView;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class SurfacePathColumnTraversalTest {

    @Test
    void bothPathfindersCanTraverseBetweenColumnsThroughGroundAndWalls() {
        GridWorldView world = GridWorldView.builder()
                .fill(0, 0, 0, 8, 0, 8)
                .fill(1, 1, 1, 1, 4, 1)
                .fill(6, 1, 3, 6, 2, 3)
                .build();

        BlockPos start = new BlockPos(1, 5, 1);
        BlockPos goal = new BlockPos(6, 3, 3);

        assertNotNull(SurfacePathPlanner.findBestPath(new SurfaceAStarPathFinder(), world, start, goal));
        assertNotNull(SurfacePathPlanner.findBestPath(new NyfInspiredSurfacePathFinder(), world, start, goal));
    }
}
