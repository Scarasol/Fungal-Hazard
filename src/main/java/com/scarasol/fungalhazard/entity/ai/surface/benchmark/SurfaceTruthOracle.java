package com.scarasol.fungalhazard.entity.ai.surface.benchmark;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathSupport;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class SurfaceTruthOracle {

    private SurfaceTruthOracle() {
    }

    public static OracleResult solve(SurfaceWorldView world, BlockPos startPos, BlockPos goalPos) {
        EnumSet<Direction> startSides = SurfacePathSupport.getSupportedSides(world, startPos);
        EnumSet<Direction> goalSides = SurfacePathSupport.getSupportedSides(world, goalPos);
        if (startSides.isEmpty() || goalSides.isEmpty()) {
            return OracleResult.unreachable();
        }

        ArrayDeque<State> queue = new ArrayDeque<>();
        Map<State, State> cameFrom = new HashMap<>();
        Map<State, Integer> distance = new HashMap<>();

        for (Direction startSide : startSides) {
            State state = new State(startPos, startSide);
            queue.addLast(state);
            distance.put(state, 0);
        }

        State bestGoal = null;
        while (!queue.isEmpty()) {
            State current = queue.removeFirst();
            if (current.pos().equals(goalPos) && goalSides.contains(current.side())) {
                bestGoal = current;
                break;
            }

            for (State next : neighbors(world, current)) {
                if (distance.containsKey(next)) {
                    continue;
                }
                distance.put(next, distance.get(current) + 1);
                cameFrom.put(next, current);
                queue.addLast(next);
            }
        }

        if (bestGoal == null) {
            return OracleResult.unreachable();
        }

        List<SurfacePathNode> path = reconstruct(cameFrom, bestGoal);
        return new OracleResult(true, path.size(), path);
    }

    private static List<State> neighbors(SurfaceWorldView world, State current) {
        List<State> neighbors = new ArrayList<>();

        for (Direction tangent : SurfacePathSupport.tangentialDirections(current.side())) {
            BlockPos nextPos = current.pos().relative(tangent);
            if (SurfacePathSupport.supportsSide(world, nextPos, current.side())) {
                neighbors.add(new State(nextPos, current.side()));
            }
        }

        for (Direction nextSide : SurfacePathSupport.getSupportedSides(world, current.pos())) {
            if (nextSide != current.side()) {
                neighbors.add(new State(current.pos(), nextSide));
            }
        }

        BlockPos sharedSupport = current.pos().relative(current.side());
        for (Direction nextSide : Direction.values()) {
            if (nextSide == current.side() || nextSide.getAxis() == current.side().getAxis()) {
                continue;
            }

            BlockPos nextPos = sharedSupport.relative(nextSide.getOpposite());
            if (nextPos.equals(current.pos())) {
                continue;
            }

            if (!SurfacePathSupport.supportsSide(world, nextPos, nextSide)) {
                continue;
            }

            BlockPos nextSupport = nextPos.relative(nextSide);
            if (!sharedSupport.equals(nextSupport)) {
                continue;
            }

            BlockPos exteriorCorner = sharedSupport.relative(current.side().getOpposite()).relative(nextSide.getOpposite());
            if (world.isEmpty(exteriorCorner)) {
                neighbors.add(new State(nextPos, nextSide));
            }
        }

        return neighbors;
    }

    private static List<SurfacePathNode> reconstruct(Map<State, State> cameFrom, State goal) {
        List<SurfacePathNode> path = new ArrayList<>();
        State cursor = goal;
        while (cursor != null) {
            path.add(0, new SurfacePathNode(cursor.pos(), cursor.side()));
            cursor = cameFrom.get(cursor);
        }
        return path;
    }

    private record State(BlockPos pos, Direction side) {
    }

    public record OracleResult(boolean reachable, int shortestNodeCount, @Nullable List<SurfacePathNode> path) {
        public static OracleResult unreachable() {
            return new OracleResult(false, -1, null);
        }

        public int shortestStepCount() {
            return reachable && shortestNodeCount > 0 ? shortestNodeCount - 1 : -1;
        }
    }
}
