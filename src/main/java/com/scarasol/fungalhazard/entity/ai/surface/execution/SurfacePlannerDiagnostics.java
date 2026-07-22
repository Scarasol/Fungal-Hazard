package com.scarasol.fungalhazard.entity.ai.surface.execution;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceAStarSearch;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceAStarSearch.Neighbor;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceNodeEvaluator.Observer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Opt-in planner diagnostics used by the in-game trace view and external test
 * adapters. Normal path searches do not allocate trace records.
 */
public final class SurfacePlannerDiagnostics {

    private final ExecutionAwareSurfacePathPlanner planner;

    public SurfacePlannerDiagnostics(ExecutionAwareSurfacePathPlanner planner) {
        this.planner = planner;
    }

    public PlannerTraceResult traceBetweenAnchors(BlockPos startPos,
                                                  Direction startSide,
                                                  BlockPos goalPos,
                                                  Direction goalSide) {
        List<SurfacePathNode> starts = planner.nodesFor(startPos, startSide);
        Set<SurfacePathNode> goals = Set.copyOf(planner.nodesFor(goalPos, goalSide));
        TraceCollector traceCollector = new TraceCollector();
        traceCollector.beginAttempt(0);

        long searchStart = System.nanoTime();
        List<SurfacePathNode> candidate = findCandidatePath(starts, goals, traceCollector);
        long searchNanos = System.nanoTime() - searchStart;
        planner.recordSearchNanos(searchNanos);
        traceCollector.recordAttemptResult(candidate, candidate == null ? "search-exhausted" : "", searchNanos);
        return new PlannerTraceResult(candidate, traceCollector.expansions(), traceCollector.attempts());
    }

    @Nullable
    public PlannerTraceSelection traceBestBetweenAnchors(BlockPos startPos, BlockPos goalPos) {
        List<PlannerTraceSelection> selections = traceAllBetweenAnchors(startPos, goalPos);
        return selections.isEmpty() ? null : selections.get(0);
    }

    public List<PlannerTraceSelection> traceAllBetweenAnchors(BlockPos startPos, BlockPos goalPos) {
        EnumSet<Direction> startSides = planner.supportedSides(startPos);
        EnumSet<Direction> goalSides = planner.supportedSides(goalPos);
        if (startSides.isEmpty() || goalSides.isEmpty()) {
            return List.of();
        }

        List<PlannerTraceSelection> selections = new ArrayList<>();
        for (Direction startSide : startSides) {
            for (Direction goalSide : goalSides) {
                PlannerTraceResult trace = traceBetweenAnchors(startPos, startSide, goalPos, goalSide);
                selections.add(summarizeTrace(startPos, startSide, goalPos, goalSide, trace));
            }
        }
        selections.sort((left, right) -> {
            int compare = compareTraceSelection(left, right);
            if (compare != 0) {
                return compare;
            }
            compare = left.startSide().compareTo(right.startSide());
            if (compare != 0) {
                return compare;
            }
            return left.goalSide().compareTo(right.goalSide());
        });
        return List.copyOf(selections);
    }

    public CandidatePathAssessment inspectCandidatePath(@Nullable List<SurfacePathNode> candidate) {
        if (candidate == null || candidate.isEmpty()) {
            return new CandidatePathAssessment(false, "", "", "missing-candidate-path");
        }
        for (SurfacePathNode node : candidate) {
            SurfaceNodeEvaluator.Evaluation evaluation = planner.evaluateNode(node);
            if (!evaluation.occupiable()) {
                String reason = evaluation.reason() == null || evaluation.reason().isBlank()
                        ? "target-node-unoccupiable"
                        : "target-node-unoccupiable:" + evaluation.reason();
                return new CandidatePathAssessment(false, pathSignature(candidate), nodeSignature(node), reason);
            }
        }
        return new CandidatePathAssessment(true, pathSignature(candidate), "", "");
    }

    public SupportedSideSnapshot inspectSupportedSides(BlockPos pos) {
        EnumSet<Direction> supported = planner.supportedSides(pos);
        List<String> supportedNames = supported.stream()
                .map(Direction::getName)
                .sorted()
                .toList();
        List<String> decisions = new ArrayList<>();
        for (Direction side : Direction.values()) {
            SurfaceNodeEvaluator.Evaluation evaluation = planner.evaluateNode(new SurfacePathNode(pos, side));
            decisions.add(side.getName() + "=" + (evaluation.occupiable()
                    ? "ok"
                    : (evaluation.reason() == null || evaluation.reason().isBlank() ? "blocked" : evaluation.reason())));
        }
        return new SupportedSideSnapshot(supportedNames, List.copyOf(decisions));
    }

    @Nullable
    private List<SurfacePathNode> findCandidatePath(List<SurfacePathNode> starts,
                                                    Set<SurfacePathNode> goals,
                                                    TraceCollector traceCollector) {
        return SurfaceAStarSearch.findAny(
                starts,
                goals,
                ExecutionAwareSurfacePathPlanner.MAX_EXPANSIONS,
                current -> {
                    float best = Float.POSITIVE_INFINITY;
                    for (SurfacePathNode goal : goals) {
                        best = Math.min(best, planner.heuristic(current, goal));
                    }
                    return best;
                },
                (current, currentScore) -> {
                    TraceExpansionBuilder expansion = traceCollector.beginExpansion(current, currentScore);
                    Observer observer = new Observer() {
                        @Override
                        public void accepted(String source, SurfacePathNode target, float cost) {
                            expansion.addNeighbor(source, target, cost, transitionDetail(current, target));
                        }

                        @Override
                        public void rejected(String source, SurfacePathNode target, String reason) {
                            expansion.addRejectedNeighbor(source, target, reason);
                        }
                    };
                    List<Neighbor> neighbors = planner.neighbors(current, observer);
                    traceCollector.finishExpansion(expansion);
                    return neighbors;
                }
        );
    }

    private String transitionDetail(SurfacePathNode from, SurfacePathNode to) {
        Vec3 fromAnchor = planner.occupancyAnchor(from);
        Vec3 toAnchor = planner.occupancyAnchor(to);
        return "edgeCheck=configuration-space-portal"
                + ";fromAnchor=" + formatVec(fromAnchor)
                + ";toAnchor=" + formatVec(toAnchor)
                + ";anchorDelta=" + formatVec(toAnchor.subtract(fromAnchor));
    }

    private PlannerTraceSelection summarizeTrace(BlockPos startPos,
                                                 Direction startSide,
                                                 BlockPos goalPos,
                                                 Direction goalSide,
                                                 PlannerTraceResult trace) {
        SurfacePathNode goalNode = new SurfacePathNode(goalPos, goalSide);
        float closestDistance = Float.POSITIVE_INFINITY;
        boolean goalTouched = false;
        int totalNeighbors = 0;

        for (TraceExpansion expansion : trace.expansions()) {
            closestDistance = Math.min(closestDistance, planner.heuristic(expansion.node(), goalNode));
            if (sameFace(expansion.node(), goalNode)) {
                goalTouched = true;
            }
            for (TraceNeighbor neighbor : expansion.neighbors()) {
                totalNeighbors++;
                closestDistance = Math.min(closestDistance, planner.heuristic(neighbor.node(), goalNode));
                if (sameFace(neighbor.node(), goalNode)) {
                    goalTouched = true;
                }
            }
        }

        if (trace.path() != null && !trace.path().isEmpty()) {
            goalTouched = true;
            closestDistance = 0.0F;
        }
        if (Float.isInfinite(closestDistance)) {
            closestDistance = planner.heuristic(new SurfacePathNode(startPos, startSide), goalNode);
        }

        return new PlannerTraceSelection(
                startPos,
                startSide,
                goalPos,
                goalSide,
                trace,
                goalTouched,
                closestDistance,
                trace.expansions().size(),
                totalNeighbors
        );
    }

    private static boolean sameFace(SurfacePathNode left, SurfacePathNode right) {
        return left.pos().equals(right.pos()) && left.side() == right.side();
    }

    private static int compareTraceSelection(PlannerTraceSelection left, PlannerTraceSelection right) {
        if (left.goalTouched() != right.goalTouched()) {
            return left.goalTouched() ? -1 : 1;
        }
        int distanceCompare = Float.compare(left.closestDistanceToGoal(), right.closestDistanceToGoal());
        if (distanceCompare != 0) {
            return distanceCompare;
        }
        int expansionCompare = Integer.compare(right.expansionCount(), left.expansionCount());
        if (expansionCompare != 0) {
            return expansionCompare;
        }
        return Integer.compare(right.acceptedNeighborCount(), left.acceptedNeighborCount());
    }

    private static String nodeSignature(SurfacePathNode node) {
        return "(" + node.pos().getX() + "," + node.pos().getY() + "," + node.pos().getZ() + "):"
                + node.side().getName() + "#" + node.region();
    }

    private static String formatVec(Vec3 point) {
        return "(%.3f,%.3f,%.3f)".formatted(point.x, point.y, point.z);
    }

    private static String pathSignature(List<SurfacePathNode> nodes) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < nodes.size(); i++) {
            if (i > 0) {
                builder.append(" -> ");
            }
            builder.append(nodeSignature(nodes.get(i)));
        }
        return builder.toString();
    }

    public record PlannerTraceResult(@Nullable List<SurfacePathNode> path,
                                     List<TraceExpansion> expansions,
                                     List<TraceAttempt> attempts) {
    }

    public record PlannerTraceSelection(BlockPos startPos,
                                        Direction startSide,
                                        BlockPos goalPos,
                                        Direction goalSide,
                                        PlannerTraceResult trace,
                                        boolean goalTouched,
                                        float closestDistanceToGoal,
                                        int expansionCount,
                                        int acceptedNeighborCount) {
    }

    public record TraceExpansion(int attempt,
                                 SurfacePathNode node,
                                 float gScore,
                                 List<TraceNeighbor> neighbors,
                                 List<TraceRejectedNeighbor> rejectedNeighbors) {
    }

    public record TraceNeighbor(String source,
                                SurfacePathNode node,
                                float cost,
                                String detail) {
    }

    public record TraceRejectedNeighbor(String source,
                                        SurfacePathNode node,
                                        String reason) {
    }

    public record TraceAttempt(int attempt,
                               @Nullable List<SurfacePathNode> candidatePath,
                               String failureReason,
                               List<SurfacePathNode> failureNodes,
                               long searchNanos,
                               long totalNanos) {
    }

    public record CandidatePathAssessment(boolean accepted,
                                          String pathSignature,
                                          String rejectedNodeSignature,
                                          String rejectionReason) {
    }

    public record SupportedSideSnapshot(List<String> supportedSides,
                                        List<String> sideDecisions) {
    }

    private static final class TraceCollector {
        private final List<TraceExpansion> expansions = new ArrayList<>();
        private final List<TraceAttempt> attempts = new ArrayList<>();
        private int currentAttempt;

        private void beginAttempt(int attempt) {
            this.currentAttempt = attempt;
        }

        private TraceExpansionBuilder beginExpansion(SurfacePathNode node, float gScore) {
            return new TraceExpansionBuilder(currentAttempt, node, gScore);
        }

        private void finishExpansion(TraceExpansionBuilder builder) {
            expansions.add(builder.build());
        }

        private void recordAttemptResult(@Nullable List<SurfacePathNode> candidatePath,
                                         String failureReason,
                                         long searchNanos) {
            attempts.add(new TraceAttempt(
                    currentAttempt,
                    candidatePath == null ? null : List.copyOf(candidatePath),
                    failureReason,
                    List.of(),
                    searchNanos,
                    searchNanos
            ));
        }

        private List<TraceExpansion> expansions() {
            return List.copyOf(expansions);
        }

        private List<TraceAttempt> attempts() {
            return List.copyOf(attempts);
        }
    }

    private static final class TraceExpansionBuilder {
        private final int attempt;
        private final SurfacePathNode node;
        private final float gScore;
        private final List<TraceNeighbor> neighbors = new ArrayList<>();
        private final List<TraceRejectedNeighbor> rejectedNeighbors = new ArrayList<>();

        private TraceExpansionBuilder(int attempt, SurfacePathNode node, float gScore) {
            this.attempt = attempt;
            this.node = node;
            this.gScore = gScore;
        }

        private void addNeighbor(String source, SurfacePathNode node, float cost, String detail) {
            neighbors.add(new TraceNeighbor(source, node, cost, detail));
        }

        private void addRejectedNeighbor(String source, SurfacePathNode node, String reason) {
            rejectedNeighbors.add(new TraceRejectedNeighbor(source, node, reason));
        }

        private TraceExpansion build() {
            return new TraceExpansion(attempt, node, gScore, List.copyOf(neighbors), List.copyOf(rejectedNeighbors));
        }
    }
}
