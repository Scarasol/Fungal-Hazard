package com.scarasol.fungalhazard.entity.ai.surface.execution;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathPlanner;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceAStarSearch;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Body-aware surface A* orchestration. Minecraft-style node evaluation owns
 * occupancy and neighbors; this class owns only search and path selection.
 */
public final class ExecutionAwareSurfacePathPlanner {

    static final int MAX_EXPANSIONS = 4096;

    private final SurfaceWorldView world;
    private final SurfaceNodeEvaluator nodeEvaluator;
    private long searchNanos;

    public ExecutionAwareSurfacePathPlanner(SurfaceWorldView world,
                                            SurfaceTraversalBody body) {
        this.world = world;
        this.nodeEvaluator = new SurfaceNodeEvaluator(world, body);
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
        List<SurfacePathNode> starts = nodeEvaluator.nodesAt(startPos);
        Set<SurfacePathNode> goals = Set.copyOf(nodeEvaluator.nodesAt(goalPos));
        if (starts.isEmpty() || goals.isEmpty()) {
            return null;
        }

        long searchStart = System.nanoTime();
        List<SurfacePathNode> path = SurfaceAStarSearch.findAny(
                starts,
                goals,
                MAX_EXPANSIONS,
                current -> heuristicToAny(current, goals),
                (current, currentScore) -> nodeEvaluator.collectNeighbors(current, null)
        );
        recordSearchNanos(System.nanoTime() - searchStart);
        return path;
    }

    public boolean acceptsCandidatePath(@Nullable List<SurfacePathNode> candidate) {
        if (candidate == null || candidate.isEmpty()) {
            return false;
        }
        SurfacePathNode previous = null;
        for (SurfacePathNode node : candidate) {
            if (!nodeEvaluator.evaluate(node).occupiable()) {
                return false;
            }
            if (previous != null && !nodeEvaluator.corridorAllows(previous, node)) {
                return false;
            }
            previous = node;
        }
        return true;
    }

    public PlannerTimingSnapshot timingSnapshot() {
        SurfaceNodeEvaluator.Timing occupancyTiming = nodeEvaluator.timing();
        return new PlannerTimingSnapshot(searchNanos, occupancyTiming.nanos(), occupancyTiming.checks());
    }

    EnumSet<net.minecraft.core.Direction> supportedSides(BlockPos pos) {
        return nodeEvaluator.supportedSides(pos);
    }

    List<SurfacePathNode> nodesFor(BlockPos pos, net.minecraft.core.Direction side) {
        return nodeEvaluator.nodesFor(pos, side);
    }

    SurfaceNodeEvaluator.Evaluation evaluateNode(SurfacePathNode node) {
        return nodeEvaluator.evaluate(node);
    }

    Vec3 occupancyAnchor(SurfacePathNode node) {
        return nodeEvaluator.anchor(node);
    }

    float heuristic(SurfacePathNode current, SurfacePathNode goal) {
        return (float) nodeEvaluator.anchor(current).distanceTo(nodeEvaluator.anchor(goal));
    }

    List<SurfaceAStarSearch.Neighbor> neighbors(SurfacePathNode current,
                                                @Nullable SurfaceNodeEvaluator.Observer observer) {
        return nodeEvaluator.collectNeighbors(current, observer);
    }

    void recordSearchNanos(long nanos) {
        searchNanos += nanos;
    }

    private float heuristicToAny(SurfacePathNode current, Set<SurfacePathNode> goals) {
        float best = Float.POSITIVE_INFINITY;
        for (SurfacePathNode goal : goals) {
            best = Math.min(best, heuristic(current, goal));
        }
        return best;
    }

    public record PlannerTimingSnapshot(long searchNanos,
                                        long nodeEvaluationNanos,
                                        long nodeEvaluationChecks) {
        public static PlannerTimingSnapshot empty() {
            return new PlannerTimingSnapshot(0L, 0L, 0L);
        }
    }
}
