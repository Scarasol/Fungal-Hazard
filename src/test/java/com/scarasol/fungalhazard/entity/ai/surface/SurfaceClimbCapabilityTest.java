package com.scarasol.fungalhazard.entity.ai.surface;

import com.scarasol.fungalhazard.entity.ai.surface.test.GridWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SurfaceClimbCapabilityTest {

    private final SurfaceAStarPathFinder candidate = new SurfaceAStarPathFinder();

    @Test
    void climbsOverLongBarrierInsteadOfRunningToTheEnd() {
        GridWorldView world = GridWorldView.builder()
                .fill(0, 0, 0, 30, 0, 10)
                .fill(2, 1, 5, 28, 2, 5)
                .build();

        List<SurfacePathNode> path = candidate.findPath(
                world,
                new BlockPos(15, 1, 2),
                Direction.DOWN,
                new BlockPos(15, 1, 8),
                Direction.DOWN
        );

        assertNotNull(path, "Barrier scenario should be reachable");
        assertTrue(maxY(path) >= 3, "Path should climb onto the barrier instead of staying on the ground");
        assertTrue(path.size() <= 14, "Path is detouring too far instead of crossing the obstacle: " + path.size());
    }

    @Test
    void climbsTreeLikeVerticalStructure() {
        GridWorldView world = GridWorldView.builder()
                .fill(0, 0, 0, 10, 0, 10)
                .fill(5, 1, 5, 5, 4, 5)
                .fill(4, 5, 4, 6, 5, 6)
                .fill(5, 6, 5, 5, 6, 5)
                .build();

        List<SurfacePathNode> path = candidate.findPath(
                world,
                new BlockPos(5, 1, 3),
                Direction.DOWN,
                new BlockPos(5, 7, 5),
                Direction.DOWN
        );

        assertNotNull(path, "Tree scenario should be reachable");
        assertTrue(maxY(path) >= 7, "Path should reach the top of the tree structure");
        assertTrue(hasWallTraversal(path), "Path should actually climb the tree, not stay on flat ground");
    }

    private static int maxY(List<SurfacePathNode> path) {
        int max = Integer.MIN_VALUE;
        for (SurfacePathNode node : path) {
            max = Math.max(max, node.pos().getY());
        }
        return max;
    }

    private static boolean hasWallTraversal(List<SurfacePathNode> path) {
        for (SurfacePathNode node : path) {
            if (node.side().getAxis().isHorizontal()) {
                return true;
            }
        }
        return false;
    }
}
