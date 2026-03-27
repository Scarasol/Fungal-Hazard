package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.test.GridWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.List;

public final class ExecutionTransitionScenarioFactory {

    private ExecutionTransitionScenarioFactory() {
    }

    public static List<ExecutionTransitionScenario> createAll(SurfaceTraversalBody body) {
        return List.of(
                directFloorTraverse(body),
                floorToWallSameCell(body),
                wallToCeilingSameCell(body),
                sharedSupportOuterCorner(body),
                blockedSharedSupportOuterCorner(body),
                threeFaceCornerStillFollowsTargetSide(body)
        );
    }

    private static ExecutionTransitionScenario directFloorTraverse(SurfaceTraversalBody body) {
        return new ExecutionTransitionScenario(
                "direct_floor_traverse",
                ExecutionScenarioFamily.DIRECT,
                ExecutionCapabilityTier.V1_FOUNDATION,
                GridWorldView.builder()
                        .fill(0, 0, 0, 4, 0, 2)
                        .build(),
                body,
                new SurfacePathNode(new BlockPos(1, 1, 1), Direction.DOWN),
                new SurfacePathNode(new BlockPos(2, 1, 1), Direction.DOWN),
                true
        );
    }

    private static ExecutionTransitionScenario floorToWallSameCell(SurfaceTraversalBody body) {
        return new ExecutionTransitionScenario(
                "floor_to_wall_same_cell_switch",
                ExecutionScenarioFamily.FLOOR_TO_WALL,
                ExecutionCapabilityTier.V1_FOUNDATION,
                GridWorldView.builder()
                        .fill(0, 0, 0, 3, 0, 2)
                        .fill(3, 1, 0, 3, 3, 2)
                        .build(),
                body,
                new SurfacePathNode(new BlockPos(2, 1, 1), Direction.DOWN),
                new SurfacePathNode(new BlockPos(2, 1, 1), Direction.EAST),
                true
        );
    }

    private static ExecutionTransitionScenario wallToCeilingSameCell(SurfaceTraversalBody body) {
        return new ExecutionTransitionScenario(
                "wall_to_ceiling_same_cell_switch",
                ExecutionScenarioFamily.FLOOR_WALL_CEILING,
                ExecutionCapabilityTier.V1_FOUNDATION,
                GridWorldView.builder()
                        .fill(3, 1, 0, 3, 3, 2)
                        .fill(0, 4, 0, 3, 4, 2)
                        .build(),
                body,
                new SurfacePathNode(new BlockPos(2, 3, 1), Direction.EAST),
                new SurfacePathNode(new BlockPos(2, 3, 1), Direction.UP),
                true
        );
    }

    private static ExecutionTransitionScenario sharedSupportOuterCorner(SurfaceTraversalBody body) {
        return new ExecutionTransitionScenario(
                "shared_support_outer_corner",
                ExecutionScenarioFamily.OUTER_CORNER,
                ExecutionCapabilityTier.V1_FOUNDATION,
                GridWorldView.builder()
                        .block(1, 1, 1)
                        .build(),
                body,
                new SurfacePathNode(new BlockPos(0, 1, 1), Direction.EAST),
                new SurfacePathNode(new BlockPos(1, 2, 1), Direction.DOWN),
                true
        );
    }

    private static ExecutionTransitionScenario blockedSharedSupportOuterCorner(SurfaceTraversalBody body) {
        return new ExecutionTransitionScenario(
                "blocked_shared_support_outer_corner",
                ExecutionScenarioFamily.OUTER_CORNER,
                ExecutionCapabilityTier.V1_FOUNDATION,
                GridWorldView.builder()
                        .block(1, 1, 1)
                        .block(0, 2, 1)
                        .build(),
                body,
                new SurfacePathNode(new BlockPos(0, 1, 1), Direction.EAST),
                new SurfacePathNode(new BlockPos(1, 2, 1), Direction.DOWN),
                false
        );
    }

    private static ExecutionTransitionScenario threeFaceCornerStillFollowsTargetSide(SurfaceTraversalBody body) {
        return new ExecutionTransitionScenario(
                "three_face_corner_target_side_still_feasible",
                ExecutionScenarioFamily.THREE_FACE_CORNER,
                ExecutionCapabilityTier.V1_FOUNDATION,
                GridWorldView.builder()
                        .block(1, 0, 1)
                        .block(2, 1, 1)
                        .block(1, 1, 0)
                        .build(),
                body,
                new SurfacePathNode(new BlockPos(1, 1, 1), Direction.DOWN),
                new SurfacePathNode(new BlockPos(1, 1, 1), Direction.EAST),
                true
        );
    }
}
