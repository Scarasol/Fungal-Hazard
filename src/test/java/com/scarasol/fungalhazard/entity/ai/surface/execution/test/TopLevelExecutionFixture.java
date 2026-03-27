package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.List;

public record TopLevelExecutionFixture(
        String scenarioName,
        SurfaceWorldView world,
        BlockPos startPos,
        Direction startSide,
        BlockPos goalPos,
        Direction goalSide,
        List<SurfacePathNode> explicitPath,
        List<SurfacePathNode> referencePath
) {

    public TopLevelExecutionFixture {
        explicitPath = List.copyOf(explicitPath);
        referencePath = List.copyOf(referencePath);
    }

    public static TopLevelExecutionFixture planned(String scenarioName,
                                                   SurfaceWorldView world,
                                                   BlockPos startPos,
                                                   Direction startSide,
                                                   BlockPos goalPos,
                                                   Direction goalSide) {
        return new TopLevelExecutionFixture(scenarioName, world, startPos, startSide, goalPos, goalSide, List.of(), List.of());
    }

    public static TopLevelExecutionFixture planned(String scenarioName,
                                                   SurfaceWorldView world,
                                                   BlockPos startPos,
                                                   Direction startSide,
                                                   BlockPos goalPos,
                                                   Direction goalSide,
                                                   List<SurfacePathNode> referencePath) {
        return new TopLevelExecutionFixture(scenarioName, world, startPos, startSide, goalPos, goalSide, List.of(), referencePath);
    }

    public static TopLevelExecutionFixture explicit(String scenarioName,
                                                    SurfaceWorldView world,
                                                    SurfacePathNode startNode,
                                                    SurfacePathNode... remaining) {
        List<SurfacePathNode> path = new java.util.ArrayList<>();
        path.add(startNode);
        path.addAll(List.of(remaining));
        SurfacePathNode goalNode = path.get(path.size() - 1);
        return new TopLevelExecutionFixture(
                scenarioName,
                world,
                startNode.pos(),
                startNode.side(),
                goalNode.pos(),
                goalNode.side(),
                path,
                path
        );
    }

    public boolean usesExplicitPath() {
        return !explicitPath.isEmpty();
    }

    public boolean hasReferencePath() {
        return !referencePath.isEmpty();
    }
}
