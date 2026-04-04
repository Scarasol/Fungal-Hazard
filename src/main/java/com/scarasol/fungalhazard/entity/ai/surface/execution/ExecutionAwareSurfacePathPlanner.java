package com.scarasol.fungalhazard.entity.ai.surface.execution;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathPlanner;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathSupport;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceShapeGeometry;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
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

public final class ExecutionAwareSurfacePathPlanner {

    private static final float SIDE_SWITCH_COST = 0.15f;
    private static final float CORNER_TRANSITION_COST = 1.05f;
    private static final float SAME_SIDE_STEP_COST = 1.15f;
    private static final float NON_FLOOR_NODE_PENALTY = 0.2f;
    private static final float CEILING_NODE_PENALTY = 0.08f;
    private static final int MAX_EXPANSIONS = 4096;
    private static final int MAX_CEILING_UNDERPASS_BYPASS_DISTANCE = 10;

    private final SurfaceWorldView world;
    private final SurfaceTraversalBody body;
    private final LocalTransitionResolver transitionResolver;
    private final SurfaceEdgeValidator edgeValidator;
    private final TargetPointResolver targetPointResolver;
    private final Map<BlockPos, EnumSet<Direction>> supportedSidesCache = new HashMap<>();
    private final Map<SurfacePathNode, NodeOccupancyDecision> occupiableNodeCache = new HashMap<>();
    private final Map<SurfacePathNode, Float> nodePenaltyCache = new HashMap<>();
    private final Map<TransitionKey, TransitionDecision> transitionAcceptanceCache = new HashMap<>();
    private Set<SurfacePathNode> activeBannedNodes = Set.of();
    private long occupancyNanos;
    private long occupancyChecks;
    private long transitionNanos;
    private long transitionChecks;
    private long candidateRejectNanos;
    private long searchNanos;

    public ExecutionAwareSurfacePathPlanner(SurfaceWorldView world,
                                            SurfaceTraversalBody body,
                                            LocalTransitionResolver transitionResolver,
                                            SurfaceEdgeValidator edgeValidator) {
        this.world = world;
        this.body = body;
        this.transitionResolver = transitionResolver;
        this.edgeValidator = edgeValidator;
        this.targetPointResolver = new TargetPointResolver();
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

    public PlannerTimingSnapshot timingSnapshot() {
        return new PlannerTimingSnapshot(
                searchNanos,
                candidateRejectNanos,
                occupancyNanos,
                occupancyChecks,
                transitionNanos,
                transitionChecks
        );
    }

    @Nullable
    public List<SurfacePathNode> findBetweenAnchors(BlockPos startPos, BlockPos goalPos) {
        EnumSet<Direction> startSides = getSupportedSidesForBody(startPos);
        EnumSet<Direction> goalSides = getSupportedSidesForBody(goalPos);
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
        return findBetweenAnchorsInternal(startPos, startSide, goalPos, goalSide, null);
    }

    public PlannerTraceResult traceBetweenAnchors(BlockPos startPos,
                                                  Direction startSide,
                                                  BlockPos goalPos,
                                                  Direction goalSide) {
        TraceCollector traceCollector = new TraceCollector();
        List<SurfacePathNode> path = findBetweenAnchorsInternal(startPos, startSide, goalPos, goalSide, traceCollector);
        return new PlannerTraceResult(path, traceCollector.expansions(), traceCollector.attempts());
    }

    @Nullable
    public PlannerTraceSelection traceBestBetweenAnchors(BlockPos startPos, BlockPos goalPos) {
        EnumSet<Direction> startSides = getSupportedSidesForBody(startPos);
        EnumSet<Direction> goalSides = getSupportedSidesForBody(goalPos);
        if (startSides.isEmpty() || goalSides.isEmpty()) {
            return null;
        }

        PlannerTraceSelection best = null;
        for (Direction startSide : startSides) {
            for (Direction goalSide : goalSides) {
                PlannerTraceResult trace = traceBetweenAnchors(startPos, startSide, goalPos, goalSide);
                PlannerTraceSelection candidate = summarizeTrace(startPos, startSide, goalPos, goalSide, trace);
                if (best == null || compareTraceSelection(candidate, best) < 0) {
                    best = candidate;
                }
            }
        }
        return best;
    }

    @Nullable
    private List<SurfacePathNode> findBetweenAnchorsInternal(BlockPos startPos,
                                                             Direction startSide,
                                                             BlockPos goalPos,
                                                             Direction goalSide,
                                                             @Nullable TraceCollector traceCollector) {
        SurfacePathNode start = new SurfacePathNode(startPos, startSide);
        SurfacePathNode goal = new SurfacePathNode(goalPos, goalSide);

        Set<SurfacePathNode> bannedNodes = new HashSet<>();
        Set<SurfacePathNode> previousBanned = activeBannedNodes;
        try {
            for (int attempt = 0; attempt < 6; attempt++) {
                activeBannedNodes = bannedNodes;
                if (traceCollector != null) {
                    traceCollector.beginAttempt(attempt);
                }
                long searchStart = System.nanoTime();
                List<SurfacePathNode> candidate = findCandidatePath(start, goal, traceCollector);
                long attemptSearchNanos = System.nanoTime() - searchStart;
                searchNanos += attemptSearchNanos;
                if (candidate == null) {
                    if (traceCollector != null) {
                        traceCollector.recordAttemptResult(
                                null,
                                new CandidateRejection(CandidateFailureCategory.SEARCH_EXHAUSTED, List.of()),
                                attemptSearchNanos,
                                0L
                        );
                    }
                    return null;
                }

                long rejectStart = System.nanoTime();
                CandidateRejection rejection = findRejectedCandidateSegment(candidate, start, goal);
                long attemptRejectNanos = System.nanoTime() - rejectStart;
                candidateRejectNanos += attemptRejectNanos;
                if (rejection == null || rejection.nodes().isEmpty()) {
                    if (traceCollector != null) {
                        traceCollector.recordAttemptResult(candidate, null, attemptSearchNanos, attemptRejectNanos);
                    }
                    return candidate;
                }
                if (traceCollector != null) {
                    traceCollector.recordAttemptResult(candidate, rejection, attemptSearchNanos, attemptRejectNanos);
                }
                bannedNodes.addAll(rejection.nodes());
            }
            return null;
        } finally {
            activeBannedNodes = previousBanned;
        }
    }

    public boolean acceptsCandidatePath(List<SurfacePathNode> candidate) {
        if (candidate == null || candidate.isEmpty()) {
            return false;
        }
        SurfacePathNode start = candidate.get(0);
        SurfacePathNode goal = candidate.get(candidate.size() - 1);
        long rejectStart = System.nanoTime();
        CandidateRejection rejection = findRejectedCandidateSegment(candidate, start, goal);
        candidateRejectNanos += System.nanoTime() - rejectStart;
        return (rejection == null || rejection.nodes().isEmpty()) && isExecutableCandidatePath(candidate);
    }

    private boolean isExecutableCandidatePath(List<SurfacePathNode> candidate) {
        if (candidate.size() < 2) {
            return true;
        }

        for (int i = 0; i < candidate.size() - 1; i++) {
            SurfacePathNode from = candidate.get(i);
            SurfacePathNode to = candidate.get(i + 1);
            if (!isTransitionAccepted(from, to)) {
                return false;
            }
        }
        return true;
    }

    @Nullable
    private CandidateRejection findRejectedCandidateSegment(List<SurfacePathNode> candidate,
                                                            SurfacePathNode start,
                                                            SurfacePathNode goal) {
        List<SurfacePathNode> rejectedNodes = findRejectedNarrowRidgeNodes(candidate, start, goal);
        if (rejectedNodes != null && !rejectedNodes.isEmpty()) {
            return new CandidateRejection(CandidateFailureCategory.LOW_CLEARANCE, rejectedNodes);
        }

        rejectedNodes = findRejectedLowerWallNotchDetourNodes(candidate, start, goal);
        if (rejectedNodes != null && !rejectedNodes.isEmpty()) {
            return new CandidateRejection(CandidateFailureCategory.NARROW_DETOUR, rejectedNodes);
        }

        rejectedNodes = findRejectedNarrowBelowBaselineUnderpassDetourNodes(candidate, start, goal);
        if (rejectedNodes != null && !rejectedNodes.isEmpty()) {
            return new CandidateRejection(CandidateFailureCategory.NARROW_DETOUR, rejectedNodes);
        }

        rejectedNodes = findRejectedStepShellDetourNodes(candidate, start, goal);
        if (rejectedNodes != null && !rejectedNodes.isEmpty()) {
            return new CandidateRejection(CandidateFailureCategory.LOW_CLEARANCE, rejectedNodes);
        }

        rejectedNodes = findRejectedCappedSideGoalDetourNodes(candidate, start, goal);
        if (rejectedNodes != null && !rejectedNodes.isEmpty()) {
            return new CandidateRejection(CandidateFailureCategory.CAPPED_EXIT, rejectedNodes);
        }

        rejectedNodes = findRejectedThinWallFalseCorridorNodes(candidate, start, goal);
        if (rejectedNodes != null && !rejectedNodes.isEmpty()) {
            return new CandidateRejection(CandidateFailureCategory.FALSE_CORRIDOR, rejectedNodes);
        }

        return null;
    }

    @Nullable
    private List<SurfacePathNode> findCandidatePath(SurfacePathNode start, SurfacePathNode goal) {
        return findCandidatePath(start, goal, null);
    }

    @Nullable
    private List<SurfacePathNode> findCandidatePath(SurfacePathNode start,
                                                    SurfacePathNode goal,
                                                    @Nullable TraceCollector traceCollector) {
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

            TraceExpansionBuilder expansion = traceCollector == null
                    ? null
                    : traceCollector.beginExpansion(current, currentScore);
            for (Neighbor neighbor : collectNeighbors(current, expansion)) {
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
            if (traceCollector != null && expansion != null) {
                traceCollector.finishExpansion(expansion);
            }
        }

        return null;
    }

    private List<Neighbor> collectNeighbors(SurfacePathNode current) {
        return collectNeighbors(current, null);
    }

    private List<Neighbor> collectNeighbors(SurfacePathNode current,
                                            @Nullable TraceExpansionBuilder trace) {
        List<Neighbor> neighbors = new ArrayList<>();

        for (Direction direction : SurfacePathSupport.tangentialDirections(current.side())) {
            addSameSideNeighbor(neighbors, current, current.pos().relative(direction), 1.0f, "same-side", trace);
            if (current.side() == Direction.DOWN || current.side() == Direction.UP) {
                addSameSideNeighbor(
                        neighbors,
                        current,
                        current.pos().relative(direction).relative(current.side().getOpposite()),
                        SAME_SIDE_STEP_COST,
                        "same-side-step-out",
                        trace
                );
                addSameSideNeighbor(
                        neighbors,
                        current,
                        current.pos().relative(direction).relative(current.side()),
                        SAME_SIDE_STEP_COST,
                        "same-side-step-in",
                        trace
                );
                addThinPanelBypassNeighbors(neighbors, current, direction, trace);
                addCeilingUnderpassNeighbors(neighbors, current, direction, trace);
                addStraightCeilingUnderpassBypassNeighbor(neighbors, current, direction, trace);
            } else if (direction.getAxis() == Direction.Axis.Y) {
                addSameSideNeighbor(
                        neighbors,
                        current,
                        current.pos().relative(direction).relative(current.side().getOpposite()),
                        SAME_SIDE_STEP_COST,
                        "same-side-step-out",
                        trace
                );
                addSameSideNeighbor(
                        neighbors,
                        current,
                        current.pos().relative(direction).relative(current.side()),
                        SAME_SIDE_STEP_COST,
                        "same-side-step-in",
                        trace
                );
            }
        }

        for (Direction side : getSupportedSidesForBody(current.pos())) {
            if (side != current.side()) {
                addNeighbor(neighbors, current, new SurfacePathNode(current.pos(), side), SIDE_SWITCH_COST, "side-switch", trace);
            }
        }

        neighbors.addAll(collectSurfaceTransitions(current, trace));
        return neighbors;
    }

    private void addSameSideNeighbor(List<Neighbor> neighbors,
                                     SurfacePathNode current,
                                     BlockPos nextPos,
                                     float cost,
                                     String source,
                                     @Nullable TraceExpansionBuilder trace) {
        if (!supportsSideForBody(nextPos, current.side())) {
            return;
        }
        addNeighbor(neighbors, current, new SurfacePathNode(nextPos, current.side()), cost, source, trace);
    }

    private void addThinPanelBypassNeighbors(List<Neighbor> neighbors,
                                             SurfacePathNode current,
                                             Direction direction,
                                             @Nullable TraceExpansionBuilder trace) {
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
            if (!supportsSideForBody(cursor, current.side())) {
                break;
            }
            float cost = (travel - 1) + 0.35f;
            addNeighbor(neighbors, current, new SurfacePathNode(cursor, current.side()), cost, "thin-panel-bypass", trace);
        }
    }

    private void addNeighbor(List<Neighbor> neighbors,
                             SurfacePathNode current,
                             SurfacePathNode target,
                             float cost,
                             String source,
                             @Nullable TraceExpansionBuilder trace) {
        if (activeBannedNodes.contains(target)) {
            if (trace != null) {
                trace.addRejectedNeighbor(source, target, "active-banned");
            }
            return;
        }
        NodeOccupancyDecision occupancyDecision = nodeOccupancyDecision(target);
        if (!occupancyDecision.occupiable()) {
            if (trace != null) {
                trace.addRejectedNeighbor(source, target, occupancyDecision.reason());
            }
            return;
        }
        float nodePenalty = executionNodePenalty(target);
        if (Float.isInfinite(nodePenalty)) {
            if (trace != null) {
                trace.addRejectedNeighbor(source, target, "node-penalty-infinite");
            }
            return;
        }
        TransitionDecision transitionDecision = transitionDecision(current, target);
        if (!transitionDecision.accepted()) {
            if (trace != null) {
                trace.addRejectedNeighbor(source, target, transitionDecision.reason());
            }
            return;
        }

        for (Neighbor existing : neighbors) {
            if (existing.node().equals(target)) {
                return;
            }
        }
        neighbors.add(new Neighbor(target, cost + nodePenalty));
        if (trace != null) {
            trace.addNeighbor(source, target, cost + nodePenalty);
        }
    }

    private void addStraightCeilingUnderpassBypassNeighbor(List<Neighbor> neighbors,
                                                           SurfacePathNode current,
                                                           Direction direction,
                                                           @Nullable TraceExpansionBuilder trace) {
        if (current.side() != Direction.DOWN || direction.getAxis() == Direction.Axis.Y) {
            return;
        }

        Direction.Axis moveAxis = direction.getAxis();
        BlockPos cursor = current.pos().relative(direction);
        if (supportsSideForBody(cursor, Direction.DOWN)) {
            return;
        }

        if (!supportsUnderpassRowForBody(cursor, moveAxis)) {
            return;
        }

        int blockedSpan = 0;
        for (; blockedSpan < MAX_CEILING_UNDERPASS_BYPASS_DISTANCE; blockedSpan++) {
            if (supportsSideForBody(cursor, Direction.DOWN)) {
                break;
            }

            if (!supportsUnderpassRowForBody(cursor, moveAxis)) {
                return;
            }

            cursor = cursor.relative(direction);
        }

        if (blockedSpan == 0 || blockedSpan >= MAX_CEILING_UNDERPASS_BYPASS_DISTANCE) {
            return;
        }
        if (!supportsSideForBody(cursor, Direction.DOWN)) {
            return;
        }

        float cost = blockedSpan + CORNER_TRANSITION_COST * 2.0f + 0.2f;
        addNeighbor(neighbors, current, new SurfacePathNode(cursor, Direction.DOWN), cost, "ceiling-underpass-bypass", trace);
    }

    private boolean supportsUnderpassRowForBody(BlockPos floorPos, Direction.Axis moveAxis) {
        BlockPos supportPos = floorPos.below();
        if (!hasBroadAttachmentSupport(supportPos, Direction.UP)) {
            return false;
        }

        Direction.Axis lateralAxis = perpendicularAxis(moveAxis);
        double referenceSurface = SurfaceShapeGeometry.attachmentSurfaceCoordinate(world, supportPos, Direction.UP);
        Direction positive = lateralAxis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
        Direction negative = lateralAxis == Direction.Axis.X ? Direction.WEST : Direction.NORTH;

        BlockPos minSupport = supportPos;
        while (hasBroadAttachmentSupportAtSurface(minSupport.relative(negative), Direction.UP, referenceSurface)) {
            minSupport = minSupport.relative(negative);
        }

        BlockPos maxSupport = supportPos;
        while (hasBroadAttachmentSupportAtSurface(maxSupport.relative(positive), Direction.UP, referenceSurface)) {
            maxSupport = maxSupport.relative(positive);
        }

        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        for (BlockPos cursor = minSupport;; cursor = cursor.relative(positive)) {
            List<AABB> boxes = SurfaceShapeGeometry.translatedBoxes(world, cursor);
            if (boxes.isEmpty()) {
                return false;
            }
            min = Math.min(min, minCoordinate(boxes, lateralAxis));
            max = Math.max(max, maxCoordinate(boxes, lateralAxis));
            if (cursor.equals(maxSupport)) {
                break;
            }
        }

        double intervalMin = min + body.halfWidth();
        double intervalMax = max - body.halfWidth();
        if (intervalMin > intervalMax + 1.0E-6D) {
            return false;
        }

        double chosenLateral = Math.max(intervalMin, Math.min(intervalMax, axisValue(blockCenter(floorPos), lateralAxis)));
        double underY = referenceSurface - body.halfHeight();
        Vec3 anchor = switch (moveAxis) {
            case X -> new Vec3(axisValue(blockCenter(floorPos), Direction.Axis.X), underY, chosenLateral);
            case Z -> new Vec3(chosenLateral, underY, axisValue(blockCenter(floorPos), Direction.Axis.Z));
            case Y -> throw new IllegalStateException("underpass move axis cannot be vertical");
        };

        return !SurfaceShapeGeometry.collides(world, body.aabbAt(anchor));
    }

    private float executionNodePenalty(SurfacePathNode node) {
        Float cached = nodePenaltyCache.get(node);
        if (cached != null) {
            return cached;
        }

        float penalty;
        if (node.side() == Direction.DOWN) {
            penalty = 0.0f;
        } else {
            BlockPos supportPos = node.pos().relative(node.side());
            if (!SurfaceShapeGeometry.hasBroadAttachmentFace(world, supportPos, node.side())) {
                penalty = Float.POSITIVE_INFINITY;
            } else {
                penalty = node.side() == Direction.UP ? CEILING_NODE_PENALTY : NON_FLOOR_NODE_PENALTY;
            }
        }

        nodePenaltyCache.put(node, penalty);
        return penalty;
    }

    @Nullable
    private List<SurfacePathNode> findRejectedNarrowRidgeNodes(List<SurfacePathNode> path,
                                                               SurfacePathNode start,
                                                               SurfacePathNode goal) {
        if (body.width() <= 0.8D || start.side() != Direction.DOWN || goal.side() != Direction.DOWN) {
            return null;
        }

        int baselineY = Math.min(start.pos().getY(), goal.pos().getY());
        for (int i = 1; i < path.size() - 1; i++) {
            SurfacePathNode node = path.get(i);
            if (!isRejectableNarrowRidgeNode(path, i, baselineY)) {
                continue;
            }

            int startIndex = i;
            while (startIndex > 0) {
                SurfacePathNode previous = path.get(startIndex - 1);
                if (previous.side() == Direction.DOWN && previous.pos().getY() <= baselineY) {
                    break;
                }
                startIndex--;
            }

            int endIndex = i;
            while (endIndex + 1 < path.size()) {
                SurfacePathNode next = path.get(endIndex + 1);
                if (next.side() == Direction.DOWN && next.pos().getY() <= baselineY) {
                    break;
                }
                endIndex++;
            }

            return List.copyOf(path.subList(startIndex, endIndex + 1));
        }
        return null;
    }

    private boolean isRejectableNarrowRidgeNode(List<SurfacePathNode> path, int index, int baselineY) {
        SurfacePathNode node = path.get(index);
        int perpendicularSpan = narrowestPerpendicularSpan(path, index);
        if (perpendicularSpan == Integer.MAX_VALUE) {
            return false;
        }

        BlockPos supportPos = node.pos().relative(node.side());
        if (node.side() == Direction.UP) {
            // Ceiling-underpass routes intentionally use narrow upside support.
            // Rejecting all narrow UP segments blocks the generic "detour under the ceiling"
            // behavior we want for larger bodies, so keep the ridge rejection focused on
            // elevated floor / wall ridges instead.
            return false;
        }
        if (node.side() == Direction.DOWN) {
            if (!hasBroadAttachmentSupport(supportPos, Direction.DOWN)) {
                return false;
            }
            return node.pos().getY() > baselineY && perpendicularSpan < requiredBroadSpan();
        }
        if (!isBroadFullCubeSupport(supportPos)) {
            return false;
        }
        return node.pos().getY() > baselineY && perpendicularSpan < 2;
    }

    @Nullable
    private List<SurfacePathNode> findRejectedNarrowBodyDetourNodes(List<SurfacePathNode> path,
                                                                    SurfacePathNode start,
                                                                    SurfacePathNode goal) {
        int requiredSpan = requiredBroadSpan();
        if (requiredSpan <= 1 || start.side() != Direction.DOWN || goal.side() != Direction.DOWN) {
            return null;
        }

        Direction.Axis primaryAxis = dominantHorizontalAxis(start.pos(), goal.pos());
        if (primaryAxis == null) {
            return null;
        }
        Direction.Axis lateralAxis = perpendicularAxis(primaryAxis);
        int baselineY = Math.min(start.pos().getY(), goal.pos().getY());
        int originLateral = coordinateOnAxis(start.pos(), lateralAxis);

        for (int i = 1; i < path.size() - 1; i++) {
            SurfacePathNode node = path.get(i);
            if (node.side() != Direction.DOWN || node.pos().getY() != baselineY) {
                continue;
            }
            if (coordinateOnAxis(node.pos(), lateralAxis) == originLateral) {
                continue;
            }

            Direction.Axis movementAxis = dominantHorizontalAxisAround(path, i);
            if (movementAxis != primaryAxis) {
                continue;
            }

            BlockPos supportPos = node.pos().below();
            if (!hasBroadAttachmentSupport(supportPos, Direction.DOWN)) {
                continue;
            }

            int span = usableAttachmentSpanAlongAxis(node.pos(), Direction.DOWN, lateralAxis);
            if (span >= requiredSpan) {
                continue;
            }

            int startIndex = i;
            while (startIndex > 0 && isBaselineDetourNode(path.get(startIndex - 1), baselineY, lateralAxis, originLateral)) {
                startIndex--;
            }

            int endIndex = i;
            while (endIndex + 1 < path.size()
                    && isBaselineDetourNode(path.get(endIndex + 1), baselineY, lateralAxis, originLateral)) {
                endIndex++;
            }

            return List.copyOf(path.subList(startIndex, endIndex + 1));
        }

        return null;
    }

    @Nullable
    private List<SurfacePathNode> findRejectedLowerWallNotchDetourNodes(List<SurfacePathNode> path,
                                                                        SurfacePathNode start,
                                                                        SurfacePathNode goal) {
        int requiredSpan = requiredBroadSpan();
        if (requiredSpan <= 2 || start.side() != Direction.DOWN || goal.side() != Direction.DOWN) {
            return null;
        }

        Direction.Axis primaryAxis = dominantHorizontalAxis(start.pos(), goal.pos());
        if (primaryAxis == null) {
            return null;
        }
        Direction.Axis lateralAxis = perpendicularAxis(primaryAxis);
        int baselineY = Math.min(start.pos().getY(), goal.pos().getY());
        int originLateral = coordinateOnAxis(start.pos(), lateralAxis);

        for (int i = 1; i < path.size() - 1; i++) {
            if (!isLowerWallNotchDetourNode(path.get(i), baselineY, lateralAxis, originLateral)) {
                continue;
            }

            int startIndex = i;
            while (startIndex > 0 && isLowerWallNotchDetourNode(path.get(startIndex - 1), baselineY, lateralAxis, originLateral)) {
                startIndex--;
            }

            int endIndex = i;
            while (endIndex + 1 < path.size()
                    && isLowerWallNotchDetourNode(path.get(endIndex + 1), baselineY, lateralAxis, originLateral)) {
                endIndex++;
            }

            if (!usesPrimaryAxisMotion(path, startIndex, endIndex, primaryAxis)) {
                i = endIndex;
                continue;
            }

            int lateralSpan = detourLateralSpan(path, startIndex, endIndex, lateralAxis, originLateral);
            if (lateralSpan < requiredSpan) {
                return List.copyOf(path.subList(startIndex, endIndex + 1));
            }
            i = endIndex;
        }

        return null;
    }

    @Nullable
    private List<SurfacePathNode> findRejectedNarrowBelowBaselineUnderpassDetourNodes(List<SurfacePathNode> path,
                                                                                       SurfacePathNode start,
                                                                                       SurfacePathNode goal) {
        int requiredSpan = requiredBroadSpan();
        if (requiredSpan <= 2 || start.side() != Direction.DOWN || goal.side() != Direction.DOWN) {
            return null;
        }

        Direction.Axis primaryAxis = dominantHorizontalAxis(start.pos(), goal.pos());
        if (primaryAxis == null) {
            return null;
        }
        Direction.Axis lateralAxis = perpendicularAxis(primaryAxis);
        int baselineY = Math.min(start.pos().getY(), goal.pos().getY());

        for (int startIndex = 1; startIndex < path.size() - 1; startIndex++) {
            if (!isBelowBaselineUnderpassNode(path.get(startIndex), baselineY)) {
                continue;
            }

            int endIndex = startIndex;
            while (endIndex + 1 < path.size() - 1
                    && isBelowBaselineUnderpassNode(path.get(endIndex + 1), baselineY)) {
                endIndex++;
            }

            if (!usesPrimaryAxisMotion(path, startIndex, endIndex, primaryAxis)) {
                startIndex = endIndex;
                continue;
            }

            if (!containsCeilingNode(path, startIndex, endIndex)) {
                startIndex = endIndex;
                continue;
            }

            int lateralSpan = detourLateralSpan(path, startIndex, endIndex, lateralAxis,
                    coordinateOnAxis(start.pos(), lateralAxis));
            if (lateralSpan <= 1) {
                startIndex = endIndex;
                continue;
            }
            if (lateralSpan < requiredSpan) {
                return List.copyOf(path.subList(startIndex, endIndex + 1));
            }
            startIndex = endIndex;
        }

        return null;
    }

    @Nullable
    private List<SurfacePathNode> findRejectedStepShellDetourNodes(List<SurfacePathNode> path,
                                                                   SurfacePathNode start,
                                                                   SurfacePathNode goal) {
        if (body.width() <= 0.8D || start.side() != Direction.DOWN || goal.side() != Direction.DOWN) {
            return null;
        }

        for (int startIndex = 1; startIndex < path.size() - 1; startIndex++) {
            if (path.get(startIndex).side() == Direction.DOWN) {
                continue;
            }

            int endIndex = startIndex;
            while (endIndex + 1 < path.size() - 1 && path.get(endIndex + 1).side() != Direction.DOWN) {
                endIndex++;
            }

            int entryIndex = startIndex - 1;
            int exitIndex = endIndex + 1;
            if (!isRejectableStepShellDetour(path, entryIndex, startIndex, endIndex, exitIndex)) {
                startIndex = endIndex;
                continue;
            }

            return List.copyOf(path.subList(startIndex, exitIndex));
        }
        return null;
    }

    private boolean isRejectableStepShellDetour(List<SurfacePathNode> path,
                                                int entryIndex,
                                                int clusterStart,
                                                int clusterEnd,
                                                int exitIndex) {
        if (entryIndex < 0 || exitIndex >= path.size()) {
            return false;
        }

        SurfacePathNode entry = path.get(entryIndex);
        SurfacePathNode exit = path.get(exitIndex);
        if (entry.side() != Direction.DOWN || exit.side() != Direction.DOWN) {
            return false;
        }

        if (exit.pos().getY() <= entry.pos().getY()) {
            return false;
        }

        if (clusterEnd - clusterStart + 1 > 5) {
            return false;
        }

        if (!segmentUsesOnlyBroadFullCubeSupport(path, entryIndex, exitIndex)) {
            return false;
        }

        int narrowestSpan = Integer.MAX_VALUE;
        for (int i = entryIndex; i <= exitIndex; i++) {
            narrowestSpan = Math.min(narrowestSpan, narrowestPerpendicularSpan(path, i));
        }
        boolean cappedSegment = false;
        for (int i = entryIndex; i <= exitIndex; i++) {
            if (hasImmediateCap(path.get(i))) {
                cappedSegment = true;
                break;
            }
        }
        if (!cappedSegment) {
            return false;
        }
        if (narrowestSpan < 3) {
            return true;
        }
        return isRejectableLowClearanceShell(path, entryIndex, clusterStart, clusterEnd, exitIndex);
    }

    private boolean isRejectableLowClearanceShell(List<SurfacePathNode> path,
                                                  int entryIndex,
                                                  int clusterStart,
                                                  int clusterEnd,
                                                  int exitIndex) {
        SurfacePathNode entry = path.get(entryIndex);
        SurfacePathNode exit = path.get(exitIndex);
        if (exit.pos().getY() != entry.pos().getY() + 1) {
            return false;
        }
        if (clusterEnd - clusterStart + 1 > 6) {
            return false;
        }

        int dx = Math.abs(exit.pos().getX() - entry.pos().getX());
        int dz = Math.abs(exit.pos().getZ() - entry.pos().getZ());
        if (dx + dz < 2 || dx > 1 || dz > 4) {
            return false;
        }

        boolean hasHorizontalWallShell = false;
        for (int i = clusterStart; i <= clusterEnd; i++) {
            Direction side = path.get(i).side();
            if (side != Direction.UP && side != Direction.DOWN) {
                hasHorizontalWallShell = true;
                break;
            }
        }
        return hasHorizontalWallShell;
    }

    private boolean segmentUsesOnlyBroadFullCubeSupport(List<SurfacePathNode> path, int startIndex, int endIndex) {
        for (int i = startIndex; i <= endIndex; i++) {
            SurfacePathNode node = path.get(i);
            if (!isBroadFullCubeSupport(node.pos().relative(node.side()))) {
                return false;
            }
        }
        return true;
    }

    @Nullable
    private List<SurfacePathNode> findRejectedCappedSideGoalDetourNodes(List<SurfacePathNode> path,
                                                                        SurfacePathNode start,
                                                                        SurfacePathNode goal) {
        if (body.width() <= 0.8D || start.side() != Direction.DOWN || goal.side().getAxis() == Direction.Axis.Y) {
            return null;
        }
        if (goal.side() == Direction.DOWN) {
            return null;
        }
        if (goal.pos().getY() <= start.pos().getY()) {
            return null;
        }

        int firstNonDown = -1;
        for (int i = 1; i < path.size(); i++) {
            if (path.get(i).side() != Direction.DOWN) {
                firstNonDown = i;
                break;
            }
        }
        if (firstNonDown < 0) {
            return null;
        }

        boolean capped = false;
        int upOrWallSteps = 0;
        for (int i = firstNonDown; i < path.size(); i++) {
            SurfacePathNode node = path.get(i);
            if (node.side() != Direction.DOWN) {
                upOrWallSteps++;
            }
            if (hasImmediateCap(node)) {
                capped = true;
            }
        }
        if (!capped || upOrWallSteps < 3) {
            return null;
        }

        return List.copyOf(path.subList(firstNonDown, path.size()));
    }

    @Nullable
    private List<SurfacePathNode> findRejectedThinWallFalseCorridorNodes(List<SurfacePathNode> path,
                                                                         SurfacePathNode start,
                                                                         SurfacePathNode goal) {
        if (body.width() <= 0.8D
                || start.side().getAxis() == Direction.Axis.Y
                || goal.side().getAxis() == Direction.Axis.Y
                || start.side() != goal.side()) {
            return null;
        }

        int downStart = -1;
        int downEnd = -1;
        for (int i = 0; i < path.size(); i++) {
            if (path.get(i).side() == Direction.DOWN) {
                if (downStart < 0) {
                    downStart = i;
                }
                downEnd = i;
            }
        }
        if (downStart < 0 || downEnd - downStart + 1 < 3) {
            return null;
        }

        for (int i = 0; i < downStart; i++) {
            if (path.get(i).side() != start.side()) {
                return null;
            }
        }
        for (int i = downEnd + 1; i < path.size(); i++) {
            if (path.get(i).side() != goal.side()) {
                return null;
            }
        }

        int thinAdjacentCount = 0;
        for (int i = downStart; i <= downEnd; i++) {
            SurfacePathNode node = path.get(i);
            if (!isBroadFullCubeSupport(node.pos().below())) {
                return null;
            }
            if (hasAdjacentTraversableThinOccupant(node.pos())) {
                thinAdjacentCount++;
            }
        }

        return thinAdjacentCount >= 2
                ? List.copyOf(path.subList(downStart, downEnd + 1))
                : null;
    }

    private boolean hasAdjacentTraversableThinOccupant(BlockPos pos) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (SurfaceShapeGeometry.isTraversableThinOccupant(world.collisionShape(pos.relative(direction)))) {
                return true;
            }
        }
        return false;
    }

    private boolean hasImmediateCap(SurfacePathNode node) {
        BlockPos pos = node.pos();
        if (world.isSolid(pos.above())) {
            return true;
        }

        BlockPos supportPos = pos.relative(node.side());
        return world.isSolid(supportPos.above());
    }

    private int narrowestPerpendicularSpan(List<SurfacePathNode> path, int index) {
        SurfacePathNode node = path.get(index);
        BlockPos supportPos = node.pos().relative(node.side());
        int narrowest = Integer.MAX_VALUE;

        if (index > 0) {
            Direction.Axis axis = horizontalAxisBetween(path.get(index - 1), path.get(index));
            if (axis != null) {
                narrowest = Math.min(narrowest, broadSpanAlongAxis(supportPos, perpendicularAxis(axis)));
            }
        }
        if (index + 1 < path.size()) {
            Direction.Axis axis = horizontalAxisBetween(path.get(index), path.get(index + 1));
            if (axis != null) {
                narrowest = Math.min(narrowest, broadSpanAlongAxis(supportPos, perpendicularAxis(axis)));
            }
        }
        return narrowest;
    }

    @Nullable
    private Direction.Axis horizontalAxisBetween(SurfacePathNode first, SurfacePathNode second) {
        int dx = second.pos().getX() - first.pos().getX();
        int dz = second.pos().getZ() - first.pos().getZ();
        if (dx != 0) {
            return Direction.Axis.X;
        }
        if (dz != 0) {
            return Direction.Axis.Z;
        }
        return null;
    }

    private Direction.Axis perpendicularAxis(Direction.Axis axis) {
        return axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
    }

    private int broadSpanAlongAxis(BlockPos supportPos, Direction.Axis axis) {
        Direction positive = axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
        Direction negative = axis == Direction.Axis.X ? Direction.WEST : Direction.NORTH;
        int span = 1;

        BlockPos cursor = supportPos;
        while (isBroadFullCubeSupport(cursor.relative(positive))) {
            cursor = cursor.relative(positive);
            span++;
        }

        cursor = supportPos;
        while (isBroadFullCubeSupport(cursor.relative(negative))) {
            cursor = cursor.relative(negative);
            span++;
        }

        return span;
    }

    private int broadAttachmentSpanAlongAxis(BlockPos supportPos, Direction side, Direction.Axis axis) {
        if (!hasBroadAttachmentSupport(supportPos, side)) {
            return 0;
        }

        double referenceSurface = SurfaceShapeGeometry.attachmentSurfaceCoordinate(world, supportPos, side);
        Direction positive = axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
        Direction negative = axis == Direction.Axis.X ? Direction.WEST : Direction.NORTH;
        int span = 1;

        BlockPos cursor = supportPos;
        while (hasBroadAttachmentSupportAtSurface(cursor.relative(positive), side, referenceSurface)) {
            cursor = cursor.relative(positive);
            span++;
        }

        cursor = supportPos;
        while (hasBroadAttachmentSupportAtSurface(cursor.relative(negative), side, referenceSurface)) {
            cursor = cursor.relative(negative);
            span++;
        }

        return span;
    }

    private int usableAttachmentSpanAlongAxis(BlockPos pos, Direction side, Direction.Axis axis) {
        if (!supportsSideForBody(pos, side)) {
            return 0;
        }

        BlockPos supportPos = pos.relative(side);
        double referenceSurface = SurfaceShapeGeometry.attachmentSurfaceCoordinate(world, supportPos, side);
        Direction positive = axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
        Direction negative = axis == Direction.Axis.X ? Direction.WEST : Direction.NORTH;
        int span = 1;

        BlockPos cursor = pos;
        while (hasUsableAttachmentAtSurface(cursor.relative(positive), side, referenceSurface)) {
            cursor = cursor.relative(positive);
            span++;
        }

        cursor = pos;
        while (hasUsableAttachmentAtSurface(cursor.relative(negative), side, referenceSurface)) {
            cursor = cursor.relative(negative);
            span++;
        }

        return span;
    }

    private boolean isBroadFullCubeSupport(BlockPos supportPos) {
        if (!world.isSolid(supportPos)) {
            return false;
        }
        List<net.minecraft.world.phys.AABB> boxes = SurfaceShapeGeometry.translatedBoxes(world, supportPos);
        if (boxes.size() != 1) {
            return false;
        }
        net.minecraft.world.phys.AABB box = boxes.get(0);
        return Math.abs(box.minX - supportPos.getX()) <= 1.0E-6D
                && Math.abs(box.minY - supportPos.getY()) <= 1.0E-6D
                && Math.abs(box.minZ - supportPos.getZ()) <= 1.0E-6D
                && Math.abs(box.maxX - (supportPos.getX() + 1.0D)) <= 1.0E-6D
                && Math.abs(box.maxY - (supportPos.getY() + 1.0D)) <= 1.0E-6D
                && Math.abs(box.maxZ - (supportPos.getZ() + 1.0D)) <= 1.0E-6D;
    }

    private boolean hasBroadAttachmentSupport(BlockPos supportPos, Direction side) {
        return SurfaceShapeGeometry.hasBroadAttachmentFace(world, supportPos, side);
    }

    private boolean hasBroadAttachmentSupportAtSurface(BlockPos supportPos, Direction side, double referenceSurface) {
        if (!hasBroadAttachmentSupport(supportPos, side)) {
            return false;
        }
        return Math.abs(SurfaceShapeGeometry.attachmentSurfaceCoordinate(world, supportPos, side) - referenceSurface) <= 1.0E-6D;
    }

    private boolean hasUsableAttachmentAtSurface(BlockPos pos, Direction side, double referenceSurface) {
        BlockPos supportPos = pos.relative(side);
        return hasBroadAttachmentSupportAtSurface(supportPos, side, referenceSurface)
                && supportsSideForBody(pos, side);
    }

    private List<Neighbor> collectSurfaceTransitions(SurfacePathNode current,
                                                     @Nullable TraceExpansionBuilder trace) {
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
            if (supportsSideForBody(nextPos, nextSide)
                    && isSpecificTransitionPossible(current, target)) {
                addNeighbor(neighbors, current, target, CORNER_TRANSITION_COST, "surface-transition", trace);
            }
        }
        return neighbors;
    }

    private void addCeilingUnderpassNeighbors(List<Neighbor> neighbors,
                                              SurfacePathNode current,
                                              Direction direction,
                                              @Nullable TraceExpansionBuilder trace) {
        if (direction.getAxis() == Direction.Axis.Y) {
            return;
        }

        if (current.side() == Direction.DOWN) {
            BlockPos sameColumnUnder = current.pos().below().below();
            if (supportsSideForBody(sameColumnUnder, Direction.UP)) {
                addNeighbor(neighbors, current, new SurfacePathNode(sameColumnUnder, Direction.UP), CORNER_TRANSITION_COST + 0.24f, "ceiling-underpass-same-column", trace);
            }
            BlockPos sameLevelTarget = current.pos().relative(direction);
            if (supportsSideForBody(sameLevelTarget, Direction.UP)) {
                addNeighbor(neighbors, current, new SurfacePathNode(sameLevelTarget, Direction.UP), CORNER_TRANSITION_COST + 0.15f, "ceiling-underpass-same-level", trace);
            }
            BlockPos targetPos = current.pos().relative(direction).below();
            if (supportsSideForBody(targetPos, Direction.UP)) {
                addNeighbor(neighbors, current, new SurfacePathNode(targetPos, Direction.UP), CORNER_TRANSITION_COST + 0.2f, "ceiling-underpass-entry", trace);
            }
            BlockPos underBridgeTarget = current.pos().relative(direction).below().below();
            if (supportsSideForBody(underBridgeTarget, Direction.UP)) {
                addNeighbor(neighbors, current, new SurfacePathNode(underBridgeTarget, Direction.UP), CORNER_TRANSITION_COST + 0.28f, "ceiling-underpass-under-bridge", trace);
            }
            return;
        }

        if (current.side() == Direction.UP) {
            BlockPos sameLevelExit = current.pos().relative(direction);
            if (supportsSideForBody(sameLevelExit, Direction.DOWN)) {
                addNeighbor(neighbors, current, new SurfacePathNode(sameLevelExit, Direction.DOWN), CORNER_TRANSITION_COST + 0.15f, "ceiling-underpass-exit-same-level", trace);
            }
            BlockPos verticalExit = current.pos().above().above();
            addNeighbor(neighbors, current, new SurfacePathNode(verticalExit, Direction.DOWN), CORNER_TRANSITION_COST + 0.25f, "ceiling-underpass-exit-vertical", trace);
            BlockPos targetPos = current.pos().relative(direction).above().above();
            addNeighbor(neighbors, current, new SurfacePathNode(targetPos, Direction.DOWN), CORNER_TRANSITION_COST + 0.2f, "ceiling-underpass-exit-forward", trace);
        }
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

    @Nullable
    private Direction.Axis dominantHorizontalAxis(BlockPos first, BlockPos second) {
        int dx = Math.abs(second.getX() - first.getX());
        int dz = Math.abs(second.getZ() - first.getZ());
        if (dx == 0 && dz == 0) {
            return null;
        }
        return dx >= dz ? Direction.Axis.X : Direction.Axis.Z;
    }

    @Nullable
    private Direction.Axis dominantHorizontalAxisAround(List<SurfacePathNode> path, int index) {
        if (index > 0) {
            Direction.Axis axis = horizontalAxisBetween(path.get(index - 1), path.get(index));
            if (axis != null) {
                return axis;
            }
        }
        if (index + 1 < path.size()) {
            return horizontalAxisBetween(path.get(index), path.get(index + 1));
        }
        return null;
    }

    private boolean isBaselineDetourNode(SurfacePathNode node,
                                         int baselineY,
                                         Direction.Axis lateralAxis,
                                         int originLateral) {
        return node.side() == Direction.DOWN
                && node.pos().getY() == baselineY
                && coordinateOnAxis(node.pos(), lateralAxis) != originLateral;
    }

    private boolean isLowerWallNotchDetourNode(SurfacePathNode node,
                                               int baselineY,
                                               Direction.Axis lateralAxis,
                                               int originLateral) {
        return node.side().getAxis() != Direction.Axis.Y
                && node.pos().getY() < baselineY
                && coordinateOnAxis(node.pos(), lateralAxis) != originLateral;
    }

    private boolean isBelowBaselineUnderpassNode(SurfacePathNode node, int baselineY) {
        return node.side() != Direction.DOWN && node.pos().getY() < baselineY;
    }

    private boolean containsCeilingNode(List<SurfacePathNode> path, int startIndex, int endIndex) {
        for (int i = startIndex; i <= endIndex; i++) {
            if (path.get(i).side() == Direction.UP) {
                return true;
            }
        }
        return false;
    }

    private boolean usesPrimaryAxisMotion(List<SurfacePathNode> path,
                                          int startIndex,
                                          int endIndex,
                                          Direction.Axis primaryAxis) {
        for (int i = startIndex; i <= endIndex; i++) {
            Direction.Axis axis = dominantHorizontalAxisAround(path, i);
            if (axis == primaryAxis) {
                return true;
            }
        }
        return false;
    }

    private int detourLateralSpan(List<SurfacePathNode> path,
                                  int startIndex,
                                  int endIndex,
                                  Direction.Axis lateralAxis,
                                  int originLateral) {
        int min = originLateral;
        int max = originLateral;
        for (int i = startIndex; i <= endIndex; i++) {
            int coordinate = coordinateOnAxis(path.get(i).pos(), lateralAxis);
            min = Math.min(min, coordinate);
            max = Math.max(max, coordinate);
        }
        return max - min + 1;
    }

    private int coordinateOnAxis(BlockPos pos, Direction.Axis axis) {
        return switch (axis) {
            case X -> pos.getX();
            case Y -> pos.getY();
            case Z -> pos.getZ();
        };
    }

    private static Vec3 blockCenter(BlockPos pos) {
        return new Vec3(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
    }

    private static double axisValue(Vec3 point, Direction.Axis axis) {
        return switch (axis) {
            case X -> point.x;
            case Y -> point.y;
            case Z -> point.z;
        };
    }

    private static double minCoordinate(List<AABB> boxes, Direction.Axis axis) {
        double min = Double.POSITIVE_INFINITY;
        for (AABB box : boxes) {
            min = Math.min(min, axisMin(box, axis));
        }
        return min;
    }

    private static double maxCoordinate(List<AABB> boxes, Direction.Axis axis) {
        double max = Double.NEGATIVE_INFINITY;
        for (AABB box : boxes) {
            max = Math.max(max, axisMax(box, axis));
        }
        return max;
    }

    private static double axisMin(AABB box, Direction.Axis axis) {
        return switch (axis) {
            case X -> box.minX;
            case Y -> box.minY;
            case Z -> box.minZ;
        };
    }

    private static double axisMax(AABB box, Direction.Axis axis) {
        return switch (axis) {
            case X -> box.maxX;
            case Y -> box.maxY;
            case Z -> box.maxZ;
        };
    }

    private int requiredBroadSpan() {
        return Math.max(1, (int) Math.ceil(body.width() - 1.0E-6D));
    }

    private EnumSet<Direction> getSupportedSidesForBody(BlockPos pos) {
        EnumSet<Direction> cached = supportedSidesCache.get(pos);
        if (cached != null) {
            return cached.isEmpty() ? EnumSet.noneOf(Direction.class) : EnumSet.copyOf(cached);
        }

        EnumSet<Direction> supported = EnumSet.noneOf(Direction.class);
        for (Direction side : Direction.values()) {
            if (supportsSideForBody(pos, side)) {
                supported.add(side);
            }
        }
        supportedSidesCache.put(pos, supported.isEmpty() ? EnumSet.noneOf(Direction.class) : EnumSet.copyOf(supported));
        return supported;
    }

    private boolean supportsSideForBody(BlockPos pos, Direction side) {
        return isOccupiableNode(new SurfacePathNode(pos, side));
    }

    private boolean isOccupiableNode(SurfacePathNode node) {
        NodeOccupancyDecision cached = occupiableNodeCache.get(node);
        if (cached != null) {
            return cached.occupiable();
        }

        NodeOccupancyDecision decision = computeOccupiableNode(node);
        occupiableNodeCache.put(node, decision);
        return decision.occupiable();
    }

    private NodeOccupancyDecision nodeOccupancyDecision(SurfacePathNode node) {
        NodeOccupancyDecision cached = occupiableNodeCache.get(node);
        if (cached != null) {
            return cached;
        }

        NodeOccupancyDecision decision = computeOccupiableNode(node);
        occupiableNodeCache.put(node, decision);
        return decision;
    }

    private NodeOccupancyDecision computeOccupiableNode(SurfacePathNode node) {
        long start = System.nanoTime();
        occupancyChecks++;
        try {
            BlockPos pos = node.pos();
            Direction side = node.side();
            BlockPos supportPos = pos.relative(side);
            if (!SurfaceShapeGeometry.supportsAttachmentFace(world, supportPos, side)) {
                return new NodeOccupancyDecision(false, "missing-attachment-face");
            }

            Vec3 anchorPoint = targetPointResolver.resolveAnchorPoint(world, new SurfacePathNode(pos, side), body);
            if (!isAnchorNearNode(pos, side, anchorPoint)) {
                return new NodeOccupancyDecision(false, "anchor-out-of-bounds");
            }

            AABB anchorBox = body.aabbAt(anchorPoint);
            if (!SurfaceShapeGeometry.collides(world, anchorBox)
                    || isSmallConfinedSlabTunnelNode(pos, side, anchorBox)) {
                return new NodeOccupancyDecision(true, "");
            }
            return new NodeOccupancyDecision(false, "anchor-collision");
        } finally {
            occupancyNanos += System.nanoTime() - start;
        }
    }

    private boolean isAnchorNearNode(BlockPos pos, Direction side, Vec3 anchorPoint) {
        double minX = pos.getX() - body.halfWidth() - 1.0E-3D;
        double maxX = pos.getX() + 1.0D + body.halfWidth() + 1.0E-3D;
        double minY = pos.getY() - body.halfHeight() - 0.501D;
        double maxY = pos.getY() + 1.0D + body.halfHeight() + 1.0E-3D;
        double minZ = pos.getZ() - body.halfWidth() - 1.0E-3D;
        double maxZ = pos.getZ() + 1.0D + body.halfWidth() + 1.0E-3D;

        if (side == Direction.DOWN) {
            minY = pos.getY() - body.halfHeight() - 1.0D - 1.0E-3D;
        } else if (side == Direction.UP) {
            maxY = pos.getY() + 1.0D + body.halfHeight() + 1.0D + 1.0E-3D;
        }

        return anchorPoint.x >= minX && anchorPoint.x <= maxX
                && anchorPoint.y >= minY && anchorPoint.y <= maxY
                && anchorPoint.z >= minZ && anchorPoint.z <= maxZ;
    }

    private boolean isSmallConfinedSlabTunnelNode(BlockPos pos, Direction side, AABB anchorBox) {
        if (side != Direction.DOWN || body.width() > 0.75D || body.height() > 0.55D) {
            return false;
        }

        BlockPos supportPos = pos.below();
        List<AABB> supportBoxes = SurfaceShapeGeometry.translatedBoxes(world, supportPos);
        List<AABB> ceilingBoxes = SurfaceShapeGeometry.translatedBoxes(world, pos);
        if (supportBoxes.size() != 1 || ceilingBoxes.size() != 1) {
            return false;
        }

        AABB support = supportBoxes.get(0);
        AABB ceiling = ceilingBoxes.get(0);
        if (!isBroadHalfBlock(support, supportPos.getY(), false)
                || !isBroadHalfBlock(ceiling, pos.getY(), true)) {
            return false;
        }

        double floorY = support.maxY;
        double ceilingY = ceiling.minY;
        double epsilon = 1.0E-6D;
        return ceilingY - floorY + epsilon >= body.height()
                && anchorBox.minX >= pos.getX() - epsilon
                && anchorBox.maxX <= pos.getX() + 1.0D + epsilon
                && anchorBox.minZ >= pos.getZ() - epsilon
                && anchorBox.maxZ <= pos.getZ() + 1.0D + epsilon
                && anchorBox.minY >= floorY - epsilon
                && anchorBox.maxY <= ceilingY + epsilon;
    }

    private boolean isBroadHalfBlock(AABB box, int blockY, boolean topHalf) {
        double expectedMinY = topHalf ? blockY + 0.5D : blockY;
        double expectedMaxY = topHalf ? blockY + 1.0D : blockY + 0.5D;
        double epsilon = 1.0E-6D;
        return Math.abs(box.minX - Math.floor(box.minX)) <= epsilon
                && Math.abs(box.maxX - (Math.floor(box.minX) + 1.0D)) <= epsilon
                && Math.abs(box.minZ - Math.floor(box.minZ)) <= epsilon
                && Math.abs(box.maxZ - (Math.floor(box.minZ) + 1.0D)) <= epsilon
                && Math.abs(box.minY - expectedMinY) <= epsilon
                && Math.abs(box.maxY - expectedMaxY) <= epsilon;
    }

    private boolean isTransitionAccepted(SurfacePathNode from, SurfacePathNode to) {
        return transitionDecision(from, to).accepted();
    }

    private TransitionDecision transitionDecision(SurfacePathNode from, SurfacePathNode to) {
        TransitionKey key = new TransitionKey(from, to);
        TransitionDecision cached = transitionAcceptanceCache.get(key);
        if (cached != null) {
            return cached;
        }

        long start = System.nanoTime();
        transitionChecks++;
        TransitionDecision decision;
        try {
            LocalTransitionPlan plan = transitionResolver.resolve(world, body, from, to);
            if (plan == null) {
                decision = new TransitionDecision(false, "unsupported-transition");
            } else {
                SurfaceEdgeValidator.ValidationResult validation = edgeValidator.validate(world, body, plan);
                decision = validation.valid()
                        ? new TransitionDecision(true, "")
                        : new TransitionDecision(false, validation.failureKind().name() + ":" + validation.message());
            }
        } finally {
            transitionNanos += System.nanoTime() - start;
        }
        transitionAcceptanceCache.put(key, decision);
        return decision;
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
            closestDistance = Math.min(closestDistance, heuristic(expansion.node(), goalNode));
            if (expansion.node().equals(goalNode)) {
                goalTouched = true;
            }
            for (TraceNeighbor neighbor : expansion.neighbors()) {
                totalNeighbors++;
                closestDistance = Math.min(closestDistance, heuristic(neighbor.node(), goalNode));
                if (neighbor.node().equals(goalNode)) {
                    goalTouched = true;
                }
            }
        }

        if (trace.path() != null && !trace.path().isEmpty()) {
            goalTouched = true;
            closestDistance = 0.0f;
        }
        if (Float.isInfinite(closestDistance)) {
            closestDistance = heuristic(new SurfacePathNode(startPos, startSide), goalNode);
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

    private record Neighbor(SurfacePathNode node, float cost) {
    }

    private record NodeRecord(SurfacePathNode node, float fScore, float gScore) {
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
                                float cost) {
    }

    public record TraceRejectedNeighbor(String source,
                                        SurfacePathNode node,
                                        String reason) {
    }

    public record TraceAttempt(int attempt,
                               @Nullable List<SurfacePathNode> candidatePath,
                               @Nullable CandidateFailureCategory failureCategory,
                               List<SurfacePathNode> failureNodes,
                               long searchNanos,
                               long candidateRejectNanos,
                               long totalNanos) {
    }

    public enum CandidateFailureCategory {
        LOW_CLEARANCE,
        NARROW_DETOUR,
        CAPPED_EXIT,
        FALSE_CORRIDOR,
        SEARCH_EXHAUSTED
    }

    private record CandidateRejection(CandidateFailureCategory category,
                                      List<SurfacePathNode> nodes) {
    }

    private record TransitionKey(SurfacePathNode from, SurfacePathNode to) {
    }

    private record NodeOccupancyDecision(boolean occupiable, String reason) {
    }

    private record TransitionDecision(boolean accepted, String reason) {
    }

    public record PlannerTimingSnapshot(long searchNanos,
                                        long candidateRejectNanos,
                                        long occupancyNanos,
                                        long occupancyChecks,
                                        long transitionNanos,
                                        long transitionChecks) {
        public static PlannerTimingSnapshot empty() {
            return new PlannerTimingSnapshot(0L, 0L, 0L, 0L, 0L, 0L);
        }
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
                                         @Nullable CandidateRejection rejection,
                                         long searchNanos,
                                         long candidateRejectNanos) {
            attempts.add(new TraceAttempt(
                    currentAttempt,
                    candidatePath == null ? null : List.copyOf(candidatePath),
                    rejection == null ? null : rejection.category(),
                    rejection == null ? List.of() : List.copyOf(rejection.nodes()),
                    searchNanos,
                    candidateRejectNanos,
                    searchNanos + candidateRejectNanos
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

        private void addNeighbor(String source, SurfacePathNode node, float cost) {
            neighbors.add(new TraceNeighbor(source, node, cost));
        }

        private void addRejectedNeighbor(String source, SurfacePathNode node, String reason) {
            rejectedNeighbors.add(new TraceRejectedNeighbor(source, node, reason));
        }

        private TraceExpansion build() {
            return new TraceExpansion(attempt, node, gScore, List.copyOf(neighbors), List.copyOf(rejectedNeighbors));
        }
    }

}
