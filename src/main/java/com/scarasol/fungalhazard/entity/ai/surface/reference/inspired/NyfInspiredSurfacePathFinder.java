package com.scarasol.fungalhazard.entity.ai.surface.reference.inspired;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathSupport;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

public class NyfInspiredSurfacePathFinder implements SurfacePathFinder {

    private static final int MAX_EXPANSIONS = 4096;

    @Override
    @Nullable
    public List<SurfacePathNode> findPath(SurfaceWorldView world, BlockPos startPos, Direction startSide, BlockPos goalPos, Direction goalSide) {
        EnumSet<Direction> startSides = SurfacePathSupport.getSupportedSides(world, startPos);
        EnumSet<Direction> goalSides = SurfacePathSupport.getSupportedSides(world, goalPos);
        if (!startSides.contains(startSide) || !goalSides.contains(goalSide)) {
            return null;
        }

        PositionState start = new PositionState(startPos, startSides);
        PositionState goal = new PositionState(goalPos, goalSides);

        PriorityQueue<NodeRecord> openSet = new PriorityQueue<>(Comparator.comparingDouble(NodeRecord::fScore));
        Map<BlockPos, BlockPos> cameFrom = new HashMap<>();
        Map<BlockPos, Float> gScore = new HashMap<>();
        Map<BlockPos, EnumSet<Direction>> availableSides = new HashMap<>();

        gScore.put(start.pos(), 0.0f);
        availableSides.put(start.pos(), start.sides());
        openSet.add(new NodeRecord(start, heuristic(start.pos(), goal.pos()), 0.0f));

        int expansions = 0;
        while (!openSet.isEmpty() && expansions++ < MAX_EXPANSIONS) {
            NodeRecord record = openSet.poll();
            PositionState current = record.state();

            float currentScore = gScore.getOrDefault(current.pos(), Float.POSITIVE_INFINITY);
            if (record.gScore() > currentScore) {
                continue;
            }

            if (current.pos().equals(goal.pos())) {
                List<BlockPos> positions = reconstructPositions(cameFrom, current.pos());
                return assignSides(positions, availableSides, startSide, goalSide);
            }

            for (PositionState neighbor : collectNeighbors(world, current)) {
                float tentative = currentScore + 1.0f;
                if (tentative < gScore.getOrDefault(neighbor.pos(), Float.POSITIVE_INFINITY)) {
                    cameFrom.put(neighbor.pos(), current.pos());
                    gScore.put(neighbor.pos(), tentative);
                    availableSides.put(neighbor.pos(), neighbor.sides());
                    openSet.add(new NodeRecord(neighbor, tentative + heuristic(neighbor.pos(), goal.pos()), tentative));
                }
            }
        }

        return null;
    }

    private static float heuristic(BlockPos current, BlockPos goal) {
        return Math.abs(current.getX() - goal.getX()) + Math.abs(current.getY() - goal.getY()) + Math.abs(current.getZ() - goal.getZ());
    }

    private static List<PositionState> collectNeighbors(SurfaceWorldView world, PositionState current) {
        List<PositionState> neighbors = new ArrayList<>();
        Set<BlockPos> candidatePositions = new HashSet<>();
        for (Direction direction : Direction.values()) {
            candidatePositions.add(current.pos().relative(direction));
        }
        for (Direction side : current.sides()) {
            for (Direction nextSide : Direction.values()) {
                if (nextSide == side || nextSide.getAxis() == side.getAxis()) {
                    continue;
                }
                candidatePositions.addAll(getTransitionTargets(current.pos(), side, nextSide));
            }
        }

        for (BlockPos nextPos : candidatePositions) {
            EnumSet<Direction> nextSides = SurfacePathSupport.getSupportedSides(world, nextPos);
            if (nextSides.isEmpty()) {
                continue;
            }

            if (isTransitionPossible(current.pos(), current.sides(), nextPos, nextSides)) {
                neighbors.add(new PositionState(nextPos, nextSides));
            }
        }
        return neighbors;
    }

    private static boolean isTransitionPossible(BlockPos currentPos, EnumSet<Direction> currentSides, BlockPos nextPos, EnumSet<Direction> nextSides) {
        for (Direction currentSide : currentSides) {
            for (Direction nextSide : nextSides) {
                if (isSpecificTransitionPossible(currentPos, currentSide, nextPos, nextSide)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static List<BlockPos> getTransitionTargets(BlockPos currentPos, Direction currentSide, Direction nextSide) {
        Set<BlockPos> targets = new HashSet<>();

        if (currentSide == Direction.DOWN && nextSide.getAxis().isHorizontal()) {
            targets.add(currentPos.above());
            targets.add(currentPos.relative(nextSide.getOpposite()).below());
        } else if (currentSide.getAxis().isHorizontal() && nextSide == Direction.DOWN) {
            targets.add(currentPos.below());
            targets.add(currentPos.relative(currentSide).above());
        } else if (currentSide == Direction.UP && nextSide.getAxis().isHorizontal()) {
            targets.add(currentPos.below());
            targets.add(currentPos.relative(nextSide.getOpposite()).above());
        } else if (currentSide.getAxis().isHorizontal() && nextSide == Direction.UP) {
            targets.add(currentPos.above());
            targets.add(currentPos.relative(currentSide).below());
        }

        for (Direction move : SurfacePathSupport.tangentialDirections(currentSide)) {
            if (move.getAxis() != nextSide.getAxis()) {
                targets.add(currentPos.relative(move).relative(nextSide.getOpposite()));
            }
        }

        return new ArrayList<>(targets);
    }

    private static List<BlockPos> reconstructPositions(Map<BlockPos, BlockPos> cameFrom, BlockPos current) {
        List<BlockPos> positions = new ArrayList<>();
        BlockPos cursor = current;
        while (cursor != null) {
            positions.add(0, cursor);
            cursor = cameFrom.get(cursor);
        }
        return positions;
    }

    private static List<SurfacePathNode> assignSides(List<BlockPos> positions, Map<BlockPos, EnumSet<Direction>> availableSides, Direction startSide, Direction goalSide) {
        if (positions.isEmpty()) {
            return List.of();
        }

        ArrayDeque<SideState> queue = new ArrayDeque<>();
        Set<SideState> visited = new HashSet<>();

        SideState initial = new SideState(0, startSide, null);
        queue.add(initial);
        visited.add(initial.withoutPrevious());

        SideState end = null;
        while (!queue.isEmpty()) {
            SideState current = queue.removeFirst();
            BlockPos pos = positions.get(current.index());
            EnumSet<Direction> sides = availableSides.getOrDefault(pos, EnumSet.noneOf(Direction.class));
            if (!sides.contains(current.side())) {
                continue;
            }

            if (current.index() == positions.size() - 1 && current.side() == goalSide) {
                end = current;
                break;
            }

            if (current.index() + 1 < positions.size()) {
                BlockPos nextPos = positions.get(current.index() + 1);
                EnumSet<Direction> nextSides = availableSides.getOrDefault(nextPos, EnumSet.noneOf(Direction.class));
                for (Direction nextSide : nextSides) {
                    if (isSpecificTransitionPossible(pos, current.side(), nextPos, nextSide)) {
                        SideState next = new SideState(current.index() + 1, nextSide, current);
                        SideState marker = next.withoutPrevious();
                        if (visited.add(marker)) {
                            queue.addLast(next);
                        }
                    }
                }
            }
        }

        if (end == null) {
            return null;
        }

        List<SurfacePathNode> path = new ArrayList<>();
        SideState cursor = end;
        while (cursor != null) {
            path.add(0, new SurfacePathNode(positions.get(cursor.index()), cursor.side()));
            cursor = cursor.previous();
        }
        return path;
    }

    private static boolean isSpecificTransitionPossible(BlockPos currentPos, Direction currentSide, BlockPos nextPos, Direction nextSide) {
        int dx = Math.abs(nextPos.getX() - currentPos.getX());
        int dy = Math.abs(nextPos.getY() - currentPos.getY());
        int dz = Math.abs(nextPos.getZ() - currentPos.getZ());
        int distance = dx + dy + dz;
        if (currentSide == nextSide) {
            return distance == 1 && movedAxes(dx, dy, dz).stream().noneMatch(axis -> axis == currentSide.getAxis());
        }
        if (currentSide.getAxis() == nextSide.getAxis()) {
            return false;
        }

        List<Direction.Axis> axes = movedAxes(dx, dy, dz);
        if (distance == 1) {
            Direction.Axis movedAxis = axes.get(0);
            return movedAxis == currentSide.getAxis() || movedAxis == nextSide.getAxis();
        }

        if (distance == 2 && axes.size() == 2) {
            return axes.contains(currentSide.getAxis()) && axes.contains(nextSide.getAxis());
        }

        return false;
    }

    private static List<Direction.Axis> movedAxes(int dx, int dy, int dz) {
        List<Direction.Axis> axes = new ArrayList<>(3);
        if (dx != 0) {
            axes.add(Direction.Axis.X);
        }
        if (dy != 0) {
            axes.add(Direction.Axis.Y);
        }
        if (dz != 0) {
            axes.add(Direction.Axis.Z);
        }
        return axes;
    }

    private record PositionState(BlockPos pos, EnumSet<Direction> sides) {
    }

    private record NodeRecord(PositionState state, float fScore, float gScore) {
    }

    private record SideState(int index, Direction side, @Nullable SideState previous) {
        private SideState withoutPrevious() {
            return new SideState(index, side, null);
        }
    }
}
