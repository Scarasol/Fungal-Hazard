package com.scarasol.fungalhazard.entity.ai.surface;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

public class SurfaceAStarPathFinder implements SurfacePathFinder {

    private static final float SIDE_SWITCH_COST = 0.15f;
    private static final float CORNER_TRANSITION_COST = 1.05f;
    private static final float SAME_SIDE_STEP_COST = 1.15f;
    private static final int MAX_EXPANSIONS = 4096;

    @Override
    @Nullable
    public List<SurfacePathNode> findPath(SurfaceWorldView world, BlockPos startPos, Direction startSide, BlockPos goalPos, Direction goalSide) {
        if (!SurfacePathSupport.supportsSide(world, startPos, startSide) || !SurfacePathSupport.supportsSide(world, goalPos, goalSide)) {
            return null;
        }

        SearchState start = new SearchState(startPos, startSide);
        SearchState goal = new SearchState(goalPos, goalSide);

        PriorityQueue<NodeRecord> openSet = new PriorityQueue<>(Comparator.comparingDouble(NodeRecord::fScore));
        Map<SearchState, SearchState> cameFrom = new HashMap<>();
        Map<SearchState, Float> gScore = new HashMap<>();

        gScore.put(start, 0.0f);
        openSet.add(new NodeRecord(start, heuristic(start, goal)));

        int expansions = 0;
        while (!openSet.isEmpty() && expansions++ < MAX_EXPANSIONS) {
            NodeRecord record = openSet.poll();
            SearchState current = record.state();

            float currentScore = gScore.getOrDefault(current, Float.POSITIVE_INFINITY);
            if (record.gScore() > currentScore) {
                continue;
            }

            if (current.equals(goal)) {
                return reconstructPath(cameFrom, current);
            }

            for (SearchEdge edge : collectNeighbors(world, current)) {
                SearchState neighbor = edge.target();
                float tentative = currentScore + edge.cost();
                if (tentative < gScore.getOrDefault(neighbor, Float.POSITIVE_INFINITY)) {
                    cameFrom.put(neighbor, current);
                    gScore.put(neighbor, tentative);
                    openSet.add(new NodeRecord(neighbor, tentative + heuristic(neighbor, goal), tentative));
                }
            }
        }

        return null;
    }

    private static float heuristic(SearchState current, SearchState goal) {
        int dx = Math.abs(current.pos().getX() - goal.pos().getX());
        int dy = Math.abs(current.pos().getY() - goal.pos().getY());
        int dz = Math.abs(current.pos().getZ() - goal.pos().getZ());
        return dx + dy + dz + (current.side() == goal.side() ? 0.0f : SIDE_SWITCH_COST);
    }

    private static List<SearchEdge> collectNeighbors(SurfaceWorldView world, SearchState current) {
        List<SearchEdge> neighbors = new ArrayList<>();

        for (Direction direction : SurfacePathSupport.tangentialDirections(current.side())) {
            addSameSideNeighbor(world, neighbors, current, current.pos().relative(direction), 1.0f);
            if (current.side() == Direction.DOWN || current.side() == Direction.UP) {
                addSameSideNeighbor(world, neighbors, current, current.pos().relative(direction).relative(current.side().getOpposite()), SAME_SIDE_STEP_COST);
                addSameSideNeighbor(world, neighbors, current, current.pos().relative(direction).relative(current.side()), SAME_SIDE_STEP_COST);
                addThinPanelBypassNeighbors(world, neighbors, current, direction);
            } else if (direction.getAxis() == Direction.Axis.Y) {
                addSameSideNeighbor(world, neighbors, current, current.pos().relative(direction).relative(current.side().getOpposite()), SAME_SIDE_STEP_COST);
                addSameSideNeighbor(world, neighbors, current, current.pos().relative(direction).relative(current.side()), SAME_SIDE_STEP_COST);
            }
        }

        EnumSet<Direction> supportedSides = SurfacePathSupport.getSupportedSides(world, current.pos());
        for (Direction side : supportedSides) {
            if (side != current.side()) {
                neighbors.add(new SearchEdge(new SearchState(current.pos(), side), SIDE_SWITCH_COST));
            }
        }

        neighbors.addAll(collectSurfaceTransitions(world, current));

        return neighbors;
    }

    private static void addSameSideNeighbor(SurfaceWorldView world,
                                            List<SearchEdge> neighbors,
                                            SearchState current,
                                            BlockPos nextPos,
                                            float cost) {
        if (SurfacePathSupport.supportsSide(world, nextPos, current.side())) {
            SearchState target = new SearchState(nextPos, current.side());
            for (SearchEdge existing : neighbors) {
                if (existing.target().equals(target)) {
                    return;
                }
            }
            neighbors.add(new SearchEdge(target, cost));
        }
    }

    private static void addThinPanelBypassNeighbors(SurfaceWorldView world,
                                                    List<SearchEdge> neighbors,
                                                    SearchState current,
                                                    Direction direction) {
        if (current.side() != Direction.DOWN) {
            return;
        }

        BlockPos intervening = current.pos().relative(direction);
        if (!SurfaceShapeGeometry.isTraversableThinOccupant(world.collisionShape(intervening))) {
            return;
        }

        BlockPos cursor = intervening;
        for (int travel = 2; travel <= 3; travel++) {
            cursor = cursor.relative(direction);
            if (!SurfacePathSupport.supportsSide(world, cursor, current.side())) {
                break;
            }

            SearchState target = new SearchState(cursor, current.side());
            boolean duplicate = false;
            for (SearchEdge existing : neighbors) {
                if (existing.target().equals(target)) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate) {
                neighbors.add(new SearchEdge(target, (travel - 1) + 0.35f));
            }
        }
    }

    private static List<SearchEdge> collectSurfaceTransitions(SurfaceWorldView world, SearchState current) {
        List<SearchEdge> neighbors = new ArrayList<>();
        Direction currentSide = current.side();
        BlockPos sharedSupport = current.pos().relative(currentSide);
        for (Direction nextSide : Direction.values()) {
            if (nextSide == currentSide || nextSide.getAxis() == currentSide.getAxis()) {
                continue;
            }

            BlockPos nextPos = sharedSupport.relative(nextSide.getOpposite());
            if (nextPos.equals(current.pos())) {
                continue;
            }

            if (SurfacePathSupport.supportsSide(world, nextPos, nextSide)
                    && isSpecificTransitionPossible(world, current.pos(), currentSide, nextPos, nextSide)) {
                neighbors.add(new SearchEdge(new SearchState(nextPos, nextSide), CORNER_TRANSITION_COST));
            }
        }

        return neighbors;
    }

    private static boolean isSpecificTransitionPossible(SurfaceWorldView world, BlockPos currentPos, Direction currentSide, BlockPos nextPos, Direction nextSide) {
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

        if (distance == 2 && axes.size() == 2 && world != null) {
            BlockPos currentSupport = currentPos.relative(currentSide);
            BlockPos nextSupport = nextPos.relative(nextSide);
            if (!currentSupport.equals(nextSupport)) {
                return false;
            }

            BlockPos exteriorCorner = currentSupport.relative(currentSide.getOpposite()).relative(nextSide.getOpposite());
            return world.isEmpty(exteriorCorner);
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

    private static List<SurfacePathNode> reconstructPath(Map<SearchState, SearchState> cameFrom, SearchState current) {
        List<SurfacePathNode> path = new ArrayList<>();
        SearchState cursor = current;
        while (cursor != null) {
            path.add(0, new SurfacePathNode(cursor.pos(), cursor.side()));
            cursor = cameFrom.get(cursor);
        }
        return path;
    }

    private record SearchState(BlockPos pos, Direction side) {
    }

    private record SearchEdge(SearchState target, float cost) {
    }

    private record NodeRecord(SearchState state, float fScore, float gScore) {
        private NodeRecord(SearchState state, float fScore) {
            this(state, fScore, 0.0f);
        }
    }
}
