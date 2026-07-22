package com.scarasol.fungalhazard.entity.ai.surface.execution;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;

public class SurfacePathFollower {
    private static final double CONTACT_EPSILON = 1.0E-3D;
    private static final double MOVEMENT_EPSILON = 1.0E-6D;

    private final LocalTransitionResolver transitionResolver;
    private final SurfacePathFollowerConfig config;

    private SurfaceWorldView world;
    private SurfaceTraversalBody body;
    private SurfaceNodeEvaluator nodeEvaluator;
    private List<SurfacePathNode> path;
    private SurfacePathFollowerStatus status = SurfacePathFollowerStatus.IDLE;
    private AttachmentState attachmentState;
    private Vec3 currentPosition = Vec3.ZERO;
    private LocalTransitionPlan activePlan;
    private int edgeIndex;
    private int stableEdgeIndex;
    private int waypointIndex;
    private int tickCount;
    private int stepCount;
    private int pauseTicks;
    private int pauseStreak;
    private int maxPauseStreak;
    private int recoveryCount;
    private int replanCount;
    private int stallTicks;
    private int recoveryAttemptsOnEdge;
    private double totalDistance;
    private String message = "";
    private String lastPlanFailure = "";
    private @Nullable String pendingInvalidationReason;

    public SurfacePathFollower() {
        this(SurfacePathFollowerConfig.v1Default());
    }

    public SurfacePathFollower(SurfacePathFollowerConfig config) {
        this.transitionResolver = new LocalTransitionResolver();
        this.config = config;
    }

    public SurfacePathFollowerResult follow(SurfaceWorldView world, SurfaceTraversalBody body, List<SurfacePathNode> path) {
        begin(world, body, path);
        while (status == SurfacePathFollowerStatus.RUNNING) {
            tick();
        }
        return result();
    }

    public void begin(SurfaceWorldView world, SurfaceTraversalBody body, List<SurfacePathNode> path) {
        this.world = world;
        this.body = body;
        this.nodeEvaluator = new SurfaceNodeEvaluator(world, body);
        this.path = List.of();
        this.status = SurfacePathFollowerStatus.RUNNING;
        this.edgeIndex = 0;
        this.waypointIndex = 0;
        this.tickCount = 0;
        this.stepCount = 0;
        this.pauseTicks = 0;
        this.pauseStreak = 0;
        this.maxPauseStreak = 0;
        this.recoveryCount = 0;
        this.replanCount = 0;
        this.stallTicks = 0;
        this.totalDistance = 0.0D;
        this.message = "";
        this.lastPlanFailure = "";
        this.pendingInvalidationReason = null;
        this.recoveryAttemptsOnEdge = 0;

        if (path.isEmpty()) {
            fail("path is empty");
            return;
        }

        List<SurfacePathNode> normalizedPath = nodeEvaluator.normalizePath(path);
        if (normalizedPath == null || normalizedPath.isEmpty()) {
            fail("path has no connected occupancy-region interpretation");
            return;
        }
        this.path = normalizedPath;

        SurfacePathNode startNode = this.path.get(0);
        SurfaceNodeEvaluator.Evaluation startEvaluation = nodeEvaluator.evaluate(startNode);
        if (!startEvaluation.occupiable()) {
            fail("start node is not occupiable: " + startEvaluation.reason());
            return;
        }
        this.currentPosition = startEvaluation.anchor();
        this.attachmentState = AttachmentState.anchored(startNode.side(), startNode.pos());
        this.stableEdgeIndex = 0;

        if (this.path.size() == 1) {
            succeed();
            return;
        }

        this.activePlan = resolveEdgePlan(0, currentPosition);
        if (this.activePlan == null) {
            fail(lastPlanFailure.isBlank() ? "failed to resolve active plan for edge 0" : lastPlanFailure);
            return;
        }
    }

    public void tick() {
        if (status != SurfacePathFollowerStatus.RUNNING) {
            return;
        }
        tickInternal();
    }

    private void tickInternal() {
        if (status != SurfacePathFollowerStatus.RUNNING) {
            return;
        }
        if (tickCount >= config.maxTicks()) {
            fail("exceeded max follower ticks");
            return;
        }
        if (activePlan == null) {
            succeed();
            return;
        }

        tickCount++;

        if (pendingInvalidationReason != null) {
            String reason = pendingInvalidationReason;
            pendingInvalidationReason = null;
            if (!replanAfterWorldChange("invalidated active plan: " + reason)) {
                fail("invalidated active plan: " + reason);
                return;
            }
        }

        LocalTransitionPlan remainingPlan = transitionResolver.remainingPlan(activePlan, waypointIndex, currentPosition);
        if (remainingPlan == null) {
            completeActivePlan();
            return;
        }

        LocalWaypoint waypoint = remainingPlan.waypoints().get(0);
        Vec3 target = waypoint.target();
        Vec3 delta = target.subtract(currentPosition);
        double distance = delta.length();
        Vec3 requestedTarget;
        if (distance <= config.waypointReachDistance() || distance <= MOVEMENT_EPSILON) {
            requestedTarget = target;
        } else {
            double moveDistance = Math.min(config.stepDistancePerTick(), distance);
            requestedTarget = currentPosition.add(delta.scale(moveDistance / distance));
        }

        StepResult result = evaluateStep(requestedTarget, waypoint);
        if (!result.valid()) {
            handleStepFailure(result.message());
            return;
        }
        double progressed = result.position().distanceTo(currentPosition);
        currentPosition = result.position();

        if (progressed > config.minimumProgressPerTick()) {
            stepCount++;
            totalDistance += progressed;
            pauseStreak = 0;
            stallTicks = 0;
        }

        if (result.reachedWaypoint()) {
            advanceWaypoint(waypoint);
            return;
        }

        if (progressed <= config.minimumProgressPerTick()) {
            registerPause();
            stallTicks++;
        }

        if (stallTicks >= config.stallTimeoutTicks()) {
            fail("stalled while following active plan");
        }
    }

    private void handleStepFailure(String reason) {
        fail("active movement step invalid: " + reason);
    }

    private StepResult evaluateStep(Vec3 requestedTarget, LocalWaypoint waypoint) {
        AABB startBox = body.aabbAt(currentPosition);
        if (world.collides(startBox)) {
            return StepResult.failure("start-position-collision at " + currentPosition);
        }

        Vec3 requested = requestedTarget.subtract(currentPosition);
        Vec3 allowed = world.clipMovement(startBox, requested);
        Vec3 actual = currentPosition.add(allowed);
        boolean closeToWaypoint = actual.distanceToSqr(waypoint.target())
                <= config.waypointReachDistance() * config.waypointReachDistance();
        EnumSet<Direction> travelSides = supportSides(waypoint.travelSides());
        EnumSet<Direction> arrivalSides = supportSides(waypoint.arrivalSides());
        AABB actualBox = body.aabbAt(actual);
        boolean arrivalReady = closeToWaypoint && hasArrivalSupport(actual, actualBox, arrivalSides, waypoint);
        if (arrivalReady) {
            return StepResult.success(actual, true);
        }
        if (!hasSupport(actualBox, travelSides)) {
            return StepResult.failure("attachment-loss at " + actual
                    + " travelSides=" + travelSides
                    + " arrivalSides=" + arrivalSides);
        }
        return StepResult.success(actual, false);
    }

    private EnumSet<Direction> supportSides(EnumSet<Direction> configuredSides) {
        return configuredSides.isEmpty()
                ? EnumSet.of(attachmentState.primarySide())
                : configuredSides;
    }

    private boolean hasArrivalSupport(Vec3 position,
                                      AABB box,
                                      EnumSet<Direction> sides,
                                      LocalWaypoint waypoint) {
        SurfacePathNode arrivalNode = arrivalNodeFor(waypoint);
        if (!nodeEvaluator.occupies(arrivalNode, position)) {
            return false;
        }
        Direction destinationSide = arrivalNode.side();
        Direction sourceSide = attachmentState.primarySide();
        if (destinationSide == sourceSide || !sides.contains(destinationSide)) {
            return hasSupport(box, sides);
        }
        if (hasSupport(box, destinationSide)) {
            return true;
        }

        for (Direction side : sides) {
            if (side != destinationSide
                    && hasCombinedSupport(box, side, destinationSide)
                    && !hasSupport(box, side)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasSupport(AABB box, EnumSet<Direction> sides) {
        for (Direction side : sides) {
            if (hasSupport(box, side)) {
                return true;
            }
        }

        Direction[] values = sides.toArray(Direction[]::new);
        for (int i = 0; i < values.length; i++) {
            for (int j = i + 1; j < values.length; j++) {
                if (hasCombinedSupport(box, values[i], values[j])) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean hasSupport(AABB box, Direction side) {
        return world.collides(box.move(
                side.getStepX() * CONTACT_EPSILON,
                side.getStepY() * CONTACT_EPSILON,
                side.getStepZ() * CONTACT_EPSILON
        ));
    }

    private boolean hasCombinedSupport(AABB box, Direction first, Direction second) {
        return world.collides(box.move(
                (first.getStepX() + second.getStepX()) * CONTACT_EPSILON,
                (first.getStepY() + second.getStepY()) * CONTACT_EPSILON,
                (first.getStepZ() + second.getStepZ()) * CONTACT_EPSILON
        ));
    }

    public void invalidateActivePlan(String reason) {
        if (status != SurfacePathFollowerStatus.RUNNING || !config.allowExplicitInvalidation()) {
            return;
        }
        pendingInvalidationReason = reason == null || reason.isBlank() ? "unspecified" : reason;
    }

    public SurfacePathFollowerSnapshot snapshot() {
        TransitionKind activeKind = activePlan == null ? null : activePlan.kind();
        return new SurfacePathFollowerSnapshot(
                status,
                edgeIndex,
                waypointIndex,
                activePlan != null,
                currentPosition,
                attachmentState,
                activeKind
        );
    }

    public SurfacePathFollowerResult result() {
        double averageStepLength = stepCount == 0 ? 0.0D : totalDistance / (double) stepCount;
        return new SurfacePathFollowerResult(
                status,
                status == SurfacePathFollowerStatus.SUCCEEDED,
                tickCount,
                path == null ? 0 : path.size(),
                stepCount,
                averageStepLength,
                pauseTicks,
                maxPauseStreak,
                recoveryCount,
                replanCount,
                currentPosition,
                message
        );
    }

    private void advanceWaypoint(LocalWaypoint waypoint) {
        attachmentState = advanceAttachmentState(waypoint);
        waypointIndex++;
        stallTicks = 0;
        if (activePlan != null && waypointIndex >= activePlan.waypoints().size()) {
            completeActivePlan();
        }
    }

    private void completeActivePlan() {
        SurfacePathNode completedNode = path.get(edgeIndex + 1);
        attachmentState = AttachmentState.anchored(completedNode.side(), completedNode.pos());
        edgeIndex++;
        waypointIndex = 0;
        recoveryAttemptsOnEdge = 0;
        activePlan = resolveEdgePlan(edgeIndex, currentPosition);
        stableEdgeIndex = edgeIndex;
        if (activePlan == null && edgeIndex >= path.size() - 1) {
            succeed();
        } else if (activePlan == null) {
            String reason = lastPlanFailure.isBlank()
                    ? "missing next plan for edge " + edgeIndex
                    : lastPlanFailure;
            fail(reason);
        }
    }

    private boolean replanAfterWorldChange(String reason) {
        if (!config.allowGlobalReplanRecovery()
                || recoveryAttemptsOnEdge >= config.maxRecoveryAttemptsPerEdge()) {
            return false;
        }
        RecoveryCandidate candidate = buildGlobalReplanCandidate();
        if (candidate == null) {
            message = reason;
            return false;
        }

        activateRecoveryCandidate(candidate);
        recoveryAttemptsOnEdge++;
        recoveryCount++;
        replanCount++;
        message = reason;
        return true;
    }

    private void activateRecoveryCandidate(RecoveryCandidate candidate) {
        path = candidate.replacementPath();
        edgeIndex = 0;
        stableEdgeIndex = 0;
        currentPosition = candidate.startPosition();
        attachmentState = candidate.startAttachmentState();
        activePlan = candidate.plan();
        waypointIndex = 0;
        stallTicks = 0;
        pauseStreak = 0;
    }

    @Nullable
    private LocalTransitionPlan resolveEdgePlan(int edgeIndex, Vec3 startPoint) {
        if (path == null || edgeIndex < 0 || edgeIndex >= path.size() - 1) {
            return null;
        }
        SurfacePathNode fromNode = path.get(edgeIndex);
        SurfacePathNode toNode = path.get(edgeIndex + 1);
        LocalTransitionPlan plan = transitionResolver.resolve(
                world, body, nodeEvaluator, fromNode, toNode, startPoint
        );
        if (plan == null) {
            String reason = "resolve-null:" + transitionResolver.explainResolveFailure(
                    world, body, nodeEvaluator, fromNode, toNode, startPoint
            );
            lastPlanFailure = "edge=" + edgeIndex
                    + " from=" + nodeSignature(fromNode)
                    + " to=" + nodeSignature(toNode)
                    + " reason=" + reason;
            return null;
        }
        lastPlanFailure = "";
        return plan;
    }

    @Nullable
    private RecoveryCandidate buildGlobalReplanCandidate() {
        if (path == null || path.isEmpty()) {
            return null;
        }

        int anchorIndex = Math.max(0, Math.min(stableEdgeIndex, path.size() - 1));
        SurfacePathNode anchorNode = path.get(anchorIndex);
        SurfacePathNode goalNode = path.get(path.size() - 1);
        List<SurfacePathNode> replanned = findExecutionReadyPath(anchorNode.pos(), goalNode.pos());

        if (replanned == null || replanned.size() < 2) {
            return null;
        }

        SurfaceNodeEvaluator refreshedEvaluator = new SurfaceNodeEvaluator(world, body);
        AttachmentState resetAttachment = AttachmentState.anchored(replanned.get(0).side(), replanned.get(0).pos());
        Vec3 resetPosition = refreshedEvaluator.anchor(replanned.get(0));
        LocalTransitionPlan firstPlan = transitionResolver.resolve(
                world, body, refreshedEvaluator, replanned.get(0), replanned.get(1), resetPosition
        );
        if (firstPlan == null) {
            return null;
        }

        nodeEvaluator = refreshedEvaluator;
        return new RecoveryCandidate(firstPlan, resetPosition, resetAttachment, List.copyOf(replanned));
    }

    @Nullable
    private List<SurfacePathNode> findExecutionReadyPath(BlockPos startPos,
                                                         BlockPos goalPos) {
        return new ExecutionAwareSurfacePathPlanner(world, body)
                .findBestPath(startPos, goalPos);
    }

    private AttachmentState advanceAttachmentState(LocalWaypoint waypoint) {
        EnumSet<Direction> availableSides = waypoint.arrivalSides().isEmpty()
                ? EnumSet.of(attachmentState.primarySide())
                : EnumSet.copyOf(waypoint.arrivalSides());

        SurfacePathNode stableNode = arrivalNodeFor(waypoint);
        boolean transitioning = availableSides.size() > 1;
        Direction transitionFrom = attachmentState.primarySide();
        Direction transitionTo = availableSides.contains(stableNode.side())
                ? stableNode.side()
                : availableSides.iterator().next();
        Direction primary = transitioning ? transitionTo : availableSides.iterator().next();
        return new AttachmentState(
                primary,
                availableSides,
                transitioning,
                transitionFrom,
                transitionTo,
                transitioning ? 2 : 0,
                stableNode.pos()
        );
    }

    private SurfacePathNode arrivalNodeFor(LocalWaypoint waypoint) {
        int nodeIndex = waypoint.role() == WaypointRole.ALIGNMENT ? edgeIndex : edgeIndex + 1;
        return path.get(Math.min(nodeIndex, path.size() - 1));
    }

    private void registerPause() {
        pauseTicks++;
        pauseStreak++;
        maxPauseStreak = Math.max(maxPauseStreak, pauseStreak);
    }

    private void succeed() {
        status = SurfacePathFollowerStatus.SUCCEEDED;
        message = "";
    }

    private void fail(String message) {
        status = SurfacePathFollowerStatus.FAILED;
        this.message = message;
    }

    private static String nodeSignature(SurfacePathNode node) {
        return "(" + node.pos().getX() + "," + node.pos().getY() + "," + node.pos().getZ() + "):"
                + node.side().getName() + "#" + node.region();
    }

    private record RecoveryCandidate(
            LocalTransitionPlan plan,
            Vec3 startPosition,
            AttachmentState startAttachmentState,
            List<SurfacePathNode> replacementPath
    ) {
    }

    private record StepResult(boolean valid, Vec3 position, boolean reachedWaypoint, String message) {
        private static StepResult success(Vec3 position, boolean reachedWaypoint) {
            return new StepResult(true, position, reachedWaypoint, "");
        }

        private static StepResult failure(String message) {
            return new StepResult(false, Vec3.ZERO, false, message);
        }
    }
}
