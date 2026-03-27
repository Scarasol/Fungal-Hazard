package com.scarasol.fungalhazard.entity.ai.surface;

import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionCapabilityTier;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionScenarioFamily;
import com.scarasol.fungalhazard.entity.ai.surface.reference.inspired.NyfInspiredSurfacePathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.test.GridWorldView;
import com.scarasol.fungalhazard.entity.ai.surface.test.SurfacePathScenario;
import com.scarasol.fungalhazard.entity.ai.surface.test.SurfacePathSimilarity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SurfacePathFinderTest {

    private final SurfacePathFinder candidate = new SurfaceAStarPathFinder();
    private final SurfacePathFinder reference = new NyfInspiredSurfacePathFinder();

    @Test
    void floorToWallCornerScenarioMatchesReferenceShape() {
        SurfacePathScenario scenario = new SurfacePathScenario(
                "floor_to_wall_corner",
                ExecutionScenarioFamily.FLOOR_TO_WALL,
                ExecutionCapabilityTier.V1_FOUNDATION,
                GridWorldView.builder()
                        .fill(0, 0, 0, 4, 0, 2)
                        .fill(4, 1, 0, 4, 4, 2)
                        .build(),
                new BlockPos(1, 1, 1),
                Direction.DOWN,
                new BlockPos(3, 3, 1),
                Direction.EAST,
                4,
                true
        );

        assertScenario(scenario, 0.70D);
    }

    @Test
    void floorWallCeilingScenarioReachesTargetWithSideChanges() {
        SurfacePathScenario scenario = new SurfacePathScenario(
                "floor_wall_ceiling",
                ExecutionScenarioFamily.FLOOR_WALL_CEILING,
                ExecutionCapabilityTier.V1_FOUNDATION,
                GridWorldView.builder()
                        .fill(0, 0, 0, 4, 0, 2)
                        .fill(4, 1, 0, 4, 3, 2)
                        .fill(0, 4, 0, 4, 4, 2)
                        .build(),
                new BlockPos(1, 1, 1),
                Direction.DOWN,
                new BlockPos(2, 3, 1),
                Direction.UP,
                5,
                true
        );

        assertScenario(scenario, 0.60D);
    }

    @Test
    void wallTraverseScenarioStaysOnWall() {
        SurfacePathScenario scenario = new SurfacePathScenario(
                "wall_traverse",
                ExecutionScenarioFamily.WALL_TRAVERSE,
                ExecutionCapabilityTier.V1_FOUNDATION,
                GridWorldView.builder()
                        .fill(0, 0, 0, 0, 4, 4)
                        .build(),
                new BlockPos(1, 1, 1),
                Direction.WEST,
                new BlockPos(1, 3, 3),
                Direction.WEST,
                4,
                false
        );

        assertScenario(scenario, 0.60D);
    }

    @Test
    void innerCornerScenarioFindsConcaveTurn() {
        SurfacePathScenario scenario = new SurfacePathScenario(
                "inner_corner",
                ExecutionScenarioFamily.INNER_CORNER,
                ExecutionCapabilityTier.V2_ENHANCED,
                GridWorldView.builder()
                        .fill(0, 0, 0, 4, 0, 4)
                        .fill(2, 1, 0, 2, 3, 2)
                        .fill(2, 1, 2, 4, 3, 2)
                        .build(),
                new BlockPos(1, 1, 1),
                Direction.DOWN,
                new BlockPos(3, 2, 3),
                Direction.NORTH,
                5,
                true
        );

        assertScenario(scenario, 0.55D);
    }

    private void assertScenario(SurfacePathScenario scenario, double minSimilarity) {
        List<SurfacePathNode> candidatePath = candidate.findPath(
                scenario.world(),
                scenario.startPos(),
                scenario.startSide(),
                scenario.goalPos(),
                scenario.goalSide()
        );
        List<SurfacePathNode> referencePath = reference.findPath(
                scenario.world(),
                scenario.startPos(),
                scenario.startSide(),
                scenario.goalPos(),
                scenario.goalSide()
        );

        assertNotNull(candidatePath, () -> "Candidate path missing for " + scenario.name());
        assertTrue(candidatePath.size() >= scenario.minimumLength(), () -> "Candidate path too short for " + scenario.name());
        assertTrue(candidatePath.get(0).equals(new SurfacePathNode(scenario.startPos(), scenario.startSide())));
        assertTrue(candidatePath.get(candidatePath.size() - 1).equals(new SurfacePathNode(scenario.goalPos(), scenario.goalSide())));

        if (scenario.requireSideChange()) {
            assertTrue(hasSideChange(candidatePath), () -> "Candidate path never changed side for " + scenario.name());
        }

        if (referencePath != null) {
            assertTrue(referencePath.size() >= scenario.minimumLength(), () -> "Reference path too short for " + scenario.name());
            if (scenario.requireSideChange()) {
                assertTrue(hasSideChange(referencePath), () -> "Reference path never changed side for " + scenario.name());
            }

            double similarity = SurfacePathSimilarity.similarity(candidatePath, referencePath);
            assertTrue(similarity >= minSimilarity, () -> "Path similarity too low for " + scenario.name() + ": " + similarity);
        }
    }

    private static boolean hasSideChange(List<SurfacePathNode> path) {
        for (int i = 1; i < path.size(); i++) {
            if (path.get(i - 1).side() != path.get(i).side()) {
                return true;
            }
        }
        return false;
    }
}
