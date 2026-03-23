package com.scarasol.fungalhazard.entity.ai.surface;

import com.scarasol.fungalhazard.entity.ai.surface.test.GridWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SurfaceCornerCutRegressionTest {

    private final SurfaceAStarPathFinder candidate = new SurfaceAStarPathFinder();

    @Test
    void doesNotCutThroughBlockedDiagonalCorner() {
        GridWorldView world = GridWorldView.builder()
                .fill(0, 0, 0, 4, 0, 4)
                .fill(2, 1, 3, 2, 3, 3)
                .fill(1, 1, 2, 1, 3, 2)
                .build();

        List<SurfacePathNode> path = candidate.findPath(
                world,
                new BlockPos(2, 1, 2),
                Direction.SOUTH,
                new BlockPos(1, 1, 3),
                Direction.EAST
        );

        assertNotNull(path, "Blocked diagonal corner should still have an alternate route");
        assertTrue(path.size() > 2, "Path should not directly jump through the blocked diagonal corner");
        assertNoBlockedSharedSupportTransitions(world, path);
    }

    private static void assertNoBlockedSharedSupportTransitions(SurfaceWorldView world, List<SurfacePathNode> path) {
        for (int i = 1; i < path.size(); i++) {
            SurfacePathNode previous = path.get(i - 1);
            SurfacePathNode current = path.get(i);

            if (previous.side() == current.side()) {
                continue;
            }

            int dx = Math.abs(current.pos().getX() - previous.pos().getX());
            int dy = Math.abs(current.pos().getY() - previous.pos().getY());
            int dz = Math.abs(current.pos().getZ() - previous.pos().getZ());
            if (dx + dy + dz != 2) {
                continue;
            }

            BlockPos previousSupport = previous.pos().relative(previous.side());
            BlockPos currentSupport = current.pos().relative(current.side());
            if (!previousSupport.equals(currentSupport)) {
                continue;
            }

            BlockPos exteriorCorner = previousSupport
                    .relative(previous.side().getOpposite())
                    .relative(current.side().getOpposite());
            assertTrue(world.isEmpty(exteriorCorner),
                    () -> "Blocked corner transition detected between " + previous + " and " + current + " via " + exteriorCorner);
        }
    }
}
