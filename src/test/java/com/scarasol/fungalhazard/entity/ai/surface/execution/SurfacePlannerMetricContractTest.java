package com.scarasol.fungalhazard.entity.ai.surface.execution;

import com.scarasol.fungalhazard.entity.ai.surface.SurfaceAStarSearch;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.test.GridWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SurfacePlannerMetricContractTest {

    @Test
    void euclideanHeuristicIsConsistentWithCanonicalPortalCosts() {
        GridWorldView world = GridWorldView.builder()
                .fill(-1, 0, -1, 4, 0, 1)
                .build();
        ExecutionAwareSurfacePathPlanner planner = new ExecutionAwareSurfacePathPlanner(
                world,
                new SurfaceTraversalBody(0.7D, 0.5D)
        );
        SurfacePathNode start = planner.nodesFor(new BlockPos(1, 1, 0), Direction.DOWN).get(0);
        SurfacePathNode goal = planner.nodesFor(new BlockPos(3, 1, 0), Direction.DOWN).get(0);
        List<SurfaceAStarSearch.Neighbor> neighbors = planner.neighbors(start, null);
        SurfaceAStarSearch.Neighbor forward = neighbors.stream()
                .filter(candidate -> candidate.node().pos().equals(new BlockPos(2, 1, 0)))
                .filter(candidate -> candidate.node().side() == Direction.DOWN)
                .findFirst()
                .orElse(null);

        assertNotNull(forward, "the adjacent floor region must remain connected");
        assertTrue(forward.cost() > 0.1F, "a one-block transition must not collapse to epsilon cost");
        assertTrue(
                planner.heuristic(start, goal)
                        <= forward.cost() + planner.heuristic(forward.node(), goal) + 1.0E-5F,
                "the Euclidean heuristic must be consistent with the graph edge metric"
        );
    }
}
