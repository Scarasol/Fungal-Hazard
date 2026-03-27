package com.scarasol.fungalhazard.entity.ai.surface.execution;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathPlanner;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathSupport;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceShapeGeometry;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

public final class ExecutionAwareSurfacePathPlanner {

    private static final float SIDE_SWITCH_COST = 0.15f;
    private static final float CORNER_TRANSITION_COST = 1.05f;
    private static final float SAME_SIDE_STEP_COST = 1.15f;
    private static final float NON_FLOOR_NODE_PENALTY = 0.2f;
    private static final float CEILING_NODE_PENALTY = 0.08f;
    private static final int MAX_EXPANSIONS = 4096;

    private final SurfaceWorldView world;
    private final SurfaceTraversalBody body;
    private final LocalTransitionResolver transitionResolver;
    private final SurfaceEdgeValidator edgeValidator;

    public ExecutionAwareSurfacePathPlanner(SurfaceWorldView world,
                                            SurfaceTraversalBody body,
                                            LocalTransitionResolver transitionResolver,
                                            SurfaceEdgeValidator edgeValidator) {
        this.world = world;
        this.body = body;
        this.transitionResolver = transitionResolver;
        this.edgeValidator = edgeValidator;
    }

    @Nullable
    public List<SurfacePathNode> findBestPath(BlockPos startPos, BlockPos goalPos) {
        List<SurfacePathNode> direct = findBetweenAnchors(startPos, goalPos);
        if (direct != null) {
            return direct;
        }

        BlockPos resolvedStart = SurfacePathPlanner.resolveAnchor(world, startPos);
        BlockPos resolvedGoal = SurfacePathPlanner.resolveAnchor(world, goalPos);
        if (resolvedStart == null || resolvedGoal == null) {
            return null;
        }
        if (resolvedStart.equals(startPos) && resolvedGoal.equals(goalPos)) {
            return null;
        }
        return findBetweenAnchors(resolvedStart, resolvedGoal);
    }

    @Nullable
    public List<SurfacePathNode> findBetweenAnchors(BlockPos startPos, BlockPos goalPos) {
        EnumSet<Direction> startSides = SurfacePathSupport.getSupportedSides(world, startPos);
        EnumSet<Direction> goalSides = SurfacePathSupport.getSupportedSides(world, goalPos);
        if (startSides.isEmpty() || goalSides.isEmpty()) {
            return null;
        }

        List<SurfacePathNode> best = null;
        float bestScore = Float.POSITIVE_INFINITY;
        int bestSideChanges = Integer.MAX_VALUE;

        for (Direction startSide : startSides) {
            for (Direction goalSide : goalSides) {
                List<SurfacePathNode> candidate = findBetweenAnchors(startPos, startSide, goalPos, goalSide);
                if (candidate == null) {
                    continue;
                }

                float score = pathScore(candidate);
                int sideChanges = sideChanges(candidate);
                if (best == null
                        || score < bestScore
                        || (Float.compare(score, bestScore) == 0 && sideChanges < bestSideChanges)) {
                    best = candidate;
                    bestScore = score;
                    bestSideChanges = sideChanges;
                }
            }
        }

        return best;
    }

    @Nullable
    public List<SurfacePathNode> findBetweenAnchors(BlockPos startPos,
                                                    Direction startSide,
                                                    BlockPos goalPos,
                                                    Direction goalSide) {
        SurfacePathNode start = new SurfacePathNode(startPos, startSide);
        SurfacePathNode goal = new SurfacePathNode(goalPos, goalSide);

        PriorityQueue<NodeRecord> openSet = new PriorityQueue<>(Comparator.comparingDouble(NodeRecord::fScore));
        Map<SurfacePathNode, SurfacePathNode> cameFrom = new HashMap<>();
        Map<SurfacePathNode, Float> gScore = new HashMap<>();

        gScore.put(start, 0.0f);
        openSet.add(new NodeRecord(start, heuristic(start, goal), 0.0f));

        int expansions = 0;
        while (!openSet.isEmpty() && expansions++ < MAX_EXPANSIONS) {
            NodeRecord record = openSet.poll();
            SurfacePathNode current = record.node();
            float currentScore = gScore.getOrDefault(current, Float.POSITIVE_INFINITY);
            if (record.gScore() > currentScore) {
                continue;
            }

            if (current.equals(goal)) {
                return reconstructPath(cameFrom, current);
            }

            for (Neighbor neighbor : collectNeighbors(current)) {
                float tentative = currentScore + neighbor.cost();
                if (tentative < gScore.getOrDefault(neighbor.node(), Float.POSITIVE_INFINITY)) {
                    cameFrom.put(neighbor.node(), current);
                    gScore.put(neighbor.node(), tentative);
                    openSet.add(new NodeRecord(
                            neighbor.node(),
                            tentative + heuristic(neighbor.node(), goal),
                            tentative
                    ));
                }
            }
        }

        return null;
    }

    private List<Neighbor> collectNeighbors(SurfacePathNode current) {
        List<Neighbor> neighbors = new ArrayList<>();

        for (Direction direction : SurfacePathSupport.tangentialDirections(current.side())) {
            addSameSideNeighbor(neighbors, current, current.pos().relative(direction), 1.0f);
            if (current.side() == Direction.DOWN || current.side() == Direction.UP) {
                addSameSideNeighbor(
                        neighbors,
                        current,
                        current.pos().relative(direction).relative(current.side().getOpposite()),
                        SAME_SIDE_STEP_COST
                );
                addSameSideNeighbor(
                        neighbors,
                        current,
                        current.pos().relative(direction).relative(current.side()),
                        SAME_SIDE_STEP_COST
                );
                addThinPanelBypassNeighbors(neighbors, current, direction);
            } else if (direction.getAxis() == Direction.Axis.Y) {
                addSameSideNeighbor(
                        neighbors,
                        current,
                        current.pos().relative(direction).relative(current.side().getOpposite()),
                        SAME_SIDE_STEP_COST
                );
                addSameSideNeighbor(
                        neighbors,
                        current,
                        current.pos().relative(direction).relative(current.side()),
                        SAME_SIDE_STEP_COST
                );
            }
        }

        for (Direction side : SurfacePathSupport.getSupportedSides(world, current.pos())) {
            if (side != current.side()) {
                addNeighbor(neighbors, current, new SurfacePathNode(current.pos(), side), SIDE_SWITCH_COST);
            }
        }

        neighbors.addAll(collectSurfaceTransitions(current));
        return neighbors;
    }

    private void addSameSideNeighbor(List<Neighbor> neighbors,
                                     SurfacePathNode current,
                                     BlockPos nextPos,
                                     float cost) {
        if (!SurfacePathSupport.supportsSide(world, nextPos, current.side())) {
            return;
        }
        addNeighbor(neighbors, current, new SurfacePathNode(nextPos, current.side()), cost);
    }

    private void addThinPanelBypassNeighbors(List<Neighbor> neighbors,
                                             SurfacePathNode current,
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
            float cost = (travel - 1) + 0.35f;
            addNeighbor(neighbors, current, new SurfacePathNode(cursor, current.side()), cost);
        }
    }

    private void addNeighbor(List<Neighbor> neighbors,
                             SurfacePathNode current,
                             SurfacePathNode target,
                             float cost) {
        float nodePenalty = executionNodePenalty(target);
        if (Float.isInfinite(nodePenalty)) {
            return;
        }
        LocalTransitionPlan plan = transitionResolver.resolve(world, body, current, target);
        if (plan == null || !edgeValidator.validate(world, body, plan).valid()) {
            return;
        }

        for (Neighbor existing : neighbors) {
            if (existing.node().equals(target)) {
                return;
            }
        }
        neighbors.add(new Neighbor(target, cost + nodePenalty));
    }

    private float executionNodePenalty(SurfacePathNode node) {
        if (node.side() == Direction.DOWN) {
            return 0.0f;
        }

        BlockPos supportPos = node.pos().relative(node.side());
        if (!SurfaceShapeGeometry.hasBroadAttachmentFace(world, supportPos, node.side())) {
            return Float.POSITIVE_INFINITY;
        }

        return node.side() == Direction.UP ? CEILING_NODE_PENALTY : NON_FLOOR_NODE_PENALTY;
    }

    private List<Neighbor> collectSurfaceTransitions(SurfacePathNode current) {
        List<Neighbor> neighbors = new ArrayList<>();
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

            SurfacePathNode target = new SurfacePathNode(nextPos, nextSide);
            if (SurfacePathSupport.supportsSide(world, nextPos, nextSide)
                    && isSpecificTransitionPossible(current, target)) {
                addNeighbor(neighbors, current, target, CORNER_TRANSITION_COST);
            }
        }
        return neighbors;
    }

    private boolean isSpecificTransitionPossible(SurfacePathNode current, SurfacePathNode target) {
        int dx = Math.abs(target.pos().getX() - current.pos().getX());
        int dy = Math.abs(target.pos().getY() - current.pos().getY());
        int dz = Math.abs(target.pos().getZ() - current.pos().getZ());
        int distance = dx + dy + dz;

        if (current.side() == target.side()) {
            return distance == 1 && movedAxes(dx, dy, dz).stream().noneMatch(axis -> axis == current.side().getAxis());
        }

        if (current.side().getAxis() == target.side().getAxis()) {
            return false;
        }

        List<Direction.Axis> axes = movedAxes(dx, dy, dz);
        if (distance == 1) {
            Direction.Axis movedAxis = axes.get(0);
            return movedAxis == current.side().getAxis() || movedAxis == target.side().getAxis();
        }

        if (distance == 2 && axes.size() == 2) {
            BlockPos currentSupport = current.pos().relative(current.side());
            BlockPos nextSupport = target.pos().relative(target.side());
            if (!currentSupport.equals(nextSupport)) {
                return false;
            }

            BlockPos exteriorCorner = currentSupport.relative(current.side().getOpposite()).relative(target.side().getOpposite());
            return world.isEmpty(exteriorCorner);
        }

        return false;
    }

    private static float heuristic(SurfacePathNode current, SurfacePathNode goal) {
        int dx = Math.abs(current.pos().getX() - goal.pos().getX());
        int dy = Math.abs(current.pos().getY() - goal.pos().getY());
        int dz = Math.abs(current.pos().getZ() - goal.pos().getZ());
        return dx + dy + dz + (current.side() == goal.side() ? 0.0f : SIDE_SWITCH_COST);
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

    private static float pathScore(List<SurfacePathNode> nodes) {
        if (nodes.size() < 2) {
            return 0.0f;
        }

        float score = 0.0f;
        for (int i = 1; i < nodes.size(); i++) {
            SurfacePathNode previous = nodes.get(i - 1);
            SurfacePathNode current = nodes.get(i);
            int dx = Math.abs(current.pos().getX() - previous.pos().getX());
            int dy = Math.abs(current.pos().getY() - previous.pos().getY());
            int dz = Math.abs(current.pos().getZ() - previous.pos().getZ());
            int distance = dx + dy + dz;

            if (previous.side() == current.side()) {
                score += distance == 1 ? 1.0f : SAME_SIDE_STEP_COST;
            } else if (previous.pos().equals(current.pos())) {
                score += SIDE_SWITCH_COST;
            } else {
                score += CORNER_TRANSITION_COST;
            }
        }
        return score;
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

    private static List<SurfacePathNode> reconstructPath(Map<SurfacePathNode, SurfacePathNode> cameFrom, SurfacePathNode current) {
        List<SurfacePathNode> resolved = new ArrayList<>();
        SurfacePathNode cursor = current;
        while (cursor != null) {
            resolved.add(0, cursor);
            cursor = cameFrom.get(cursor);
        }
        return List.copyOf(resolved);
    }

    private record Neighbor(SurfacePathNode node, float cost) {
    }

    private record NodeRecord(SurfacePathNode node, float fScore, float gScore) {
    }

}
