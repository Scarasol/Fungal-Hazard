package com.scarasol.fungalhazard.entity.ai.surface;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Comparator;

public final class SurfacePathPlanner {

    private SurfacePathPlanner() {
    }

    @Nullable
    public static BlockPos resolveAnchor(SurfaceWorldView world, BlockPos pos) {
        if (!SurfacePathSupport.getSupportedSides(world, pos).isEmpty()) {
            return pos;
        }

        BlockPos above = pos.above();
        if (!SurfacePathSupport.getSupportedSides(world, above).isEmpty()) {
            return above;
        }

        BlockPos best = null;
        int bestScore = Integer.MAX_VALUE;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos candidate = pos.offset(dx, dy, dz);
                    if (SurfacePathSupport.getSupportedSides(world, candidate).isEmpty()) {
                        continue;
                    }

                    int score = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
                    if (best == null || score < bestScore || (score == bestScore && isBetterAnchor(candidate, best, pos))) {
                        best = candidate;
                        bestScore = score;
                    }
                }
            }
        }

        return best;
    }

    private static boolean isBetterAnchor(BlockPos candidate, BlockPos currentBest, BlockPos original) {
        int candidateDy = Math.abs(candidate.getY() - original.getY());
        int currentDy = Math.abs(currentBest.getY() - original.getY());
        if (candidateDy != currentDy) {
            return candidateDy < currentDy;
        }
        int candidateHorizontal = Math.abs(candidate.getX() - original.getX()) + Math.abs(candidate.getZ() - original.getZ());
        int currentHorizontal = Math.abs(currentBest.getX() - original.getX()) + Math.abs(currentBest.getZ() - original.getZ());
        return candidateHorizontal < currentHorizontal;
    }

    @Nullable
    public static PlannedSurfacePath findBestPath(SurfacePathFinder pathFinder, SurfaceWorldView world, BlockPos startPos, BlockPos goalPos) {
        EnumSet<Direction> startSides = SurfacePathSupport.getSupportedSides(world, startPos);
        EnumSet<Direction> goalSides = SurfacePathSupport.getSupportedSides(world, goalPos);

        if (startSides.isEmpty() || goalSides.isEmpty()) {
            return null;
        }

        PlannedSurfacePath best = null;
        for (Direction startSide : startSides) {
            for (Direction goalSide : goalSides) {
                List<SurfacePathNode> path = pathFinder.findPath(world, startPos, startSide, goalPos, goalSide);
                if (path == null || path.isEmpty()) {
                    continue;
                }

                PlannedSurfacePath candidate = new PlannedSurfacePath(startSide, goalSide, path);
                if (best == null || compare(candidate, best) < 0) {
                    best = candidate;
                }
            }
        }

        return best;
    }

    private static int compare(PlannedSurfacePath left, PlannedSurfacePath right) {
        int lengthCompare = Integer.compare(left.nodes().size(), right.nodes().size());
        if (lengthCompare != 0) {
            return lengthCompare;
        }
        return Integer.compare(sideChanges(left.nodes()), sideChanges(right.nodes()));
    }

    private static int sideChanges(List<SurfacePathNode> nodes) {
        int changes = 0;
        for (int i = 1; i < nodes.size(); i++) {
            if (nodes.get(i - 1).side() != nodes.get(i).side()) {
                changes++;
            }
        }
        return changes;
    }

    public record PlannedSurfacePath(Direction startSide, Direction goalSide, List<SurfacePathNode> nodes) {
    }
}
