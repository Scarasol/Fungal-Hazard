package com.scarasol.fungalhazard.entity.ai.surface.execution;

import com.scarasol.fungalhazard.entity.ai.surface.SurfaceAStarPathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathFinder;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

public class SurfacePathFollower {
    private static final float REPLAN_SIDE_SWITCH_COST = 0.15f;
    private static final float REPLAN_CORNER_TRANSITION_COST = 1.05f;
    private static final float REPLAN_SAME_SIDE_STEP_COST = 1.15f;
    private static final float REPLAN_NON_FLOOR_NODE_PENALTY = 0.2f;
    private static final float REPLAN_CEILING_NODE_PENALTY = 0.08f;
    private static final int REPLAN_MAX_EXPANSIONS = 4096;

    private final LocalTransitionResolver transitionResolver;
    private final SurfaceEdgeValidator edgeValidator;
    private final TargetPointResolver targetPointResolver;
    private final SurfacePathFollowerConfig config;
    private final SurfacePathExecutionAnalyzer executionAnalyzer;
    private final SurfacePathFinder pathFinder = new SurfaceAStarPathFinder();

    private SurfaceWorldView world;
    private SurfaceTraversalBody body;
    private List<SurfacePathNode> path;
    private SurfacePathFollowerStatus status = SurfacePathFollowerStatus.IDLE;
    private AttachmentState attachmentState;
    private Vec3 currentPosition = Vec3.ZERO;
    private Vec3 lastStablePosition = Vec3.ZERO;
    private LocalTransitionPlan activePlan;
    private LocalTransitionPlan nextPlan;
    private LocalTransitionPlan fallbackPlan;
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
    private @Nullable String pendingInvalidationReason;
    private boolean trustedExecutionReadyPath;
    private final Set<ExecutionAwareSurfacePathPlanner.BannedTransition> executionBannedTransitions = new LinkedHashSet<>();
    private final List<String> executionTrace = new ArrayList<>();
    private final List<SurfacePathFollowerTickTrace> tickTrace = new ArrayList<>();

    public SurfacePathFollower() {
        this(new LocalTransitionResolver(), new SurfaceEdgeValidator(), new TargetPointResolver(), SurfacePathFollowerConfig.v1Default());
    }

    public SurfacePathFollower(SurfacePathFollowerConfig config) {
        this(new LocalTransitionResolver(), new SurfaceEdgeValidator(), new TargetPointResolver(), config);
    }

    public SurfacePathFollower(LocalTransitionResolver transitionResolver,
                               SurfaceEdgeValidator edgeValidator,
                               TargetPointResolver targetPointResolver,
                               SurfacePathFollowerConfig config) {
        this.transitionResolver = transitionResolver;
        this.edgeValidator = edgeValidator;
        this.targetPointResolver = targetPointResolver;
        this.config = config;
        this.executionAnalyzer = new SurfacePathExecutionAnalyzer(transitionResolver, edgeValidator);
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
        this.path = List.copyOf(path);
        this.executionBannedTransitions.clear();
        this.executionTrace.clear();
        this.tickTrace.clear();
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
        this.fallbackPlan = null;
        this.pendingInvalidationReason = null;
        this.recoveryAttemptsOnEdge = 0;
        this.trustedExecutionReadyPath = false;

        if (path.isEmpty()) {
            fail("path is empty");
            captureTick("begin");
            return;
        }

        trace("begin pathNodes=" + path.size() + " start=" + nodeSignature(path.get(0)) + " goal=" + nodeSignature(path.get(path.size() - 1)));

        SurfacePathNode startNode = path.get(0);
        this.currentPosition = targetPointResolver.resolveAnchorPoint(world, startNode, body);
        this.lastStablePosition = currentPosition;
        this.attachmentState = AttachmentState.anchored(startNode.side(), startNode.pos());
        this.stableEdgeIndex = 0;

        if (path.size() == 1) {
            succeed();
            captureTick("begin");
            return;
        }

        this.activePlan = resolveEdgePlan(0);
        if (this.activePlan == null) {
            RecoveryCandidate bootstrap = buildGlobalReplanCandidate(failedTransitionHintForEdge(0));
            if (bootstrap == null) {
                fail("failed to resolve active plan for edge 0");
                captureTick("begin");
                return;
            }
            activateRecoveryCandidate(bootstrap);
            recoveryCount++;
            replanCount++;
            captureTick("begin");
            return;
        }
        this.nextPlan = resolveEdgePlan(1);
        captureTick("begin");
    }

    public void tick() {
        if (status != SurfacePathFollowerStatus.RUNNING) {
            return;
        }
        tickInternal();
        captureTick(status == SurfacePathFollowerStatus.SUCCEEDED
                ? "succeed"
                : status == SurfacePathFollowerStatus.FAILED ? "fail" : "tick");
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
            if (!attemptRecovery("invalidated active plan: " + reason)) {
                fail("invalidated active plan: " + reason);
                return;
            }
        }

        String automaticInvalidationReason = detectAutomaticInvalidationReason();
        if (automaticInvalidationReason != null) {
            if (!attemptRecovery(automaticInvalidationReason)) {
                fail(automaticInvalidationReason);
                return;
            }
        }

        LocalTransitionPlan remainingPlan = remainingPlan(activePlan, waypointIndex, currentPosition);
        if (remainingPlan == null) {
            completeActivePlan();
            return;
        }

        if (!edgeValidator.validate(world, body, remainingPlan).valid()) {
            if (!attemptRecovery("active plan became invalid")) {
                fail("active plan became invalid");
                return;
            }
            remainingPlan = remainingPlan(activePlan, waypointIndex, currentPosition);
            if (remainingPlan == null) {
                completeActivePlan();
                return;
            }
        }

        LocalWaypoint waypoint = remainingPlan.waypoints().get(0);
        Vec3 target = waypoint.target();
        Vec3 delta = target.subtract(currentPosition);
        double distance = delta.length();

        if (distance <= config.waypointReachDistance()) {
            currentPosition = target;
            advanceWaypoint(waypoint);
            return;
        }

        double moveDistance = Math.min(config.stepDistancePerTick(), distance);
        Vec3 moved = currentPosition.add(delta.scale(moveDistance / distance));
        double progressed = moved.distanceTo(currentPosition);
        currentPosition = moved;

        if (progressed > config.minimumProgressPerTick()) {
            stepCount++;
            totalDistance += progressed;
            pauseStreak = 0;
            stallTicks = 0;
        } else {
            registerPause();
        }

        if (currentPosition.distanceTo(target) <= config.waypointReachDistance()) {
            currentPosition = target;
            advanceWaypoint(waypoint);
            return;
        }

        if (++stallTicks >= config.stallTimeoutTicks()) {
            if (!attemptRecovery("stalled while following active plan")) {
                fail("stalled while following active plan");
            }
        }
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
                nextPlan != null,
                fallbackPlan != null,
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
                message,
                List.copyOf(executionTrace),
                List.copyOf(tickTrace)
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
        fallbackPlan = null;
        recoveryAttemptsOnEdge = 0;
        activePlan = activatePlannedEdge(nextPlan, currentPosition);
        nextPlan = resolveEdgePlan(edgeIndex + 1);
        lastStablePosition = currentPosition;
        stableEdgeIndex = edgeIndex;
        if (activePlan == null && edgeIndex >= path.size() - 1) {
            succeed();
        } else if (activePlan == null) {
            String reason = "missing next plan for edge " + edgeIndex;
            if (!attemptRecovery(reason)) {
                fail(reason);
            }
        }
    }

    private boolean attemptRecovery(String reason) {
        trace("recovery-start edge=" + edgeIndex + " reason=" + reason);
        if (recoveryAttemptsOnEdge >= config.maxRecoveryAttemptsPerEdge()) {
            trace("recovery-denied edge=" + edgeIndex + " reason=max-recovery-attempts");
            return false;
        }

        if (activePlan == null) {
            RecoveryCandidate candidate = buildGlobalReplanCandidate(failedTransitionHint(reason));
            if (candidate == null && config.allowLogicalRollbackRecovery()) {
                candidate = buildStableAnchorRecoveryCandidate();
            }
            if (candidate == null) {
                message = reason;
                trace("recovery-failed edge=" + edgeIndex + " reason=" + reason);
                return false;
            }
            activateRecoveryCandidate(candidate);
            recoveryAttemptsOnEdge++;
            recoveryCount++;
            if (candidate.countsAsReplan()) {
                replanCount++;
            }
            message = reason;
            return true;
        }

        boolean brokenRemainingPath = config.allowGlobalReplanRecovery() && remainingPathContainsUnsupportedNode();
        boolean preferGlobalReplan = prefersGlobalReplan(reason, brokenRemainingPath);
        RecoveryCandidate candidate = null;
        if (brokenRemainingPath || preferGlobalReplan) {
            candidate = buildGlobalReplanCandidate(failedTransitionHint(reason));
            if (candidate == null && brokenRemainingPath) {
                message = reason;
                return false;
            }
        }

        if (candidate == null) {
            candidate = buildFallbackCandidate();
        }
        if (candidate == null && config.allowEdgeRebuildRecovery()) {
            candidate = buildCurrentEdgeRecoveryCandidate();
        }
        if (candidate == null && config.allowLogicalRollbackRecovery()) {
            candidate = buildStableAnchorRecoveryCandidate();
        }
        if (candidate == null && shouldAttemptGlobalReplan(reason, brokenRemainingPath)) {
            candidate = buildGlobalReplanCandidate(failedTransitionHint(reason));
        }
        if (candidate == null) {
            message = reason;
            trace("recovery-failed edge=" + edgeIndex + " reason=" + reason);
            return false;
        }

        activateRecoveryCandidate(candidate);
        recoveryAttemptsOnEdge++;
        recoveryCount++;
        if (candidate.countsAsReplan()) {
            replanCount++;
        }
        message = reason;
        return true;
    }

    private boolean prefersGlobalReplan(String reason, boolean brokenRemainingPath) {
        if (!config.allowGlobalReplanRecovery() || brokenRemainingPath) {
            return false;
        }
        return reason.contains("next plan became unavailable")
                || reason.contains("next plan became invalid")
                || reason.contains("missing next plan");
    }

    private boolean shouldAttemptGlobalReplan(String reason, boolean brokenRemainingPath) {
        if (!config.allowGlobalReplanRecovery() || brokenRemainingPath) {
            return false;
        }
        return reason.contains("active plan became invalid");
    }

    @Nullable
    private RecoveryCandidate buildFallbackCandidate() {
        if (activePlan == null) {
            return null;
        }

        List<LocalWaypoint> remaining = new ArrayList<>();
        for (int i = waypointIndex; i < activePlan.waypoints().size(); i++) {
            remaining.add(activePlan.waypoints().get(i));
        }
        if (remaining.isEmpty()) {
            return null;
        }

        LocalTransitionPlan fallback = new LocalTransitionPlan(
                activePlan.kind(),
                activePlan.fromNode(),
                activePlan.toNode(),
                currentPosition,
                List.copyOf(remaining)
        );
        return edgeValidator.validate(world, body, fallback).valid()
                ? new RecoveryCandidate(fallback, currentPosition, attachmentState, false, null, edgeIndex)
                : null;
    }

    @Nullable
    private RecoveryCandidate buildCurrentEdgeRecoveryCandidate() {
        LocalTransitionPlan template = resolveRawEdgePlan(edgeIndex);
        if (template == null) {
            return null;
        }
        LocalTransitionPlan rebased = rebasePlan(template, currentPosition);
        return rebased == null ? null : new RecoveryCandidate(rebased, currentPosition, attachmentState, true, null, edgeIndex);
    }

    @Nullable
    private RecoveryCandidate buildStableAnchorRecoveryCandidate() {
        if (path == null || stableEdgeIndex < 0 || stableEdgeIndex >= path.size() - 1) {
            return null;
        }

        LocalTransitionPlan template = resolveRawEdgePlan(stableEdgeIndex);
        if (template == null) {
            return null;
        }

        AttachmentState resetAttachment = AttachmentState.anchored(path.get(stableEdgeIndex).side(), path.get(stableEdgeIndex).pos());
        LocalTransitionPlan rebased = rebasePlan(template, lastStablePosition);
        if (rebased == null) {
            return null;
        }
        return new RecoveryCandidate(rebased, lastStablePosition, resetAttachment, true, null, stableEdgeIndex);
    }

    private void activateRecoveryCandidate(RecoveryCandidate candidate) {
        trace("recovery-activate edge=" + candidate.replacementEdgeIndex()
                + " replan=" + candidate.countsAsReplan()
                + " replacementPathNodes=" + (candidate.replacementPath() == null ? 0 : candidate.replacementPath().size()));
        if (candidate.replacementPath() != null) {
            path = candidate.replacementPath();
            edgeIndex = candidate.replacementEdgeIndex();
            stableEdgeIndex = candidate.replacementEdgeIndex();
            trustedExecutionReadyPath = false;
        }
        currentPosition = candidate.startPosition();
        attachmentState = candidate.startAttachmentState();
        activePlan = candidate.plan();
        waypointIndex = 0;
        fallbackPlan = null;
        nextPlan = resolveEdgePlan(edgeIndex + 1);
        stallTicks = 0;
        pauseStreak = 0;
        lastStablePosition = candidate.startPosition();
    }

    @Nullable
    private LocalTransitionPlan remainingPlan(LocalTransitionPlan source, int waypointIndex, Vec3 startPoint) {
        if (source == null || waypointIndex >= source.waypoints().size()) {
            return null;
        }
        return new LocalTransitionPlan(
                source.kind(),
                source.fromNode(),
                source.toNode(),
                startPoint,
                source.waypoints().subList(waypointIndex, source.waypoints().size())
        );
    }

    @Nullable
    private LocalTransitionPlan resolveEdgePlan(int edgeIndex) {
        LocalTransitionPlan plan = resolveRawEdgePlan(edgeIndex);
        if (plan == null) {
            SurfacePathNode fromNode = path != null && edgeIndex >= 0 && edgeIndex < path.size() - 1 ? path.get(edgeIndex) : null;
            SurfacePathNode toNode = path != null && edgeIndex >= 0 && edgeIndex < path.size() - 1 ? path.get(edgeIndex + 1) : null;
            String reason = (fromNode != null && toNode != null)
                    ? "resolve-null:" + transitionResolver.explainResolveFailure(world, body, fromNode, toNode)
                    : "resolve-null";
            traceEdgeFailure(reason, edgeIndex, null);
            return null;
        }
        SurfaceEdgeValidator.ValidationResult validation = edgeValidator.validate(world, body, plan);
        if (!validation.valid()) {
            traceEdgeFailure(validation.failureKind().name() + ":" + validation.message(), edgeIndex, plan);
            return null;
        }
        return plan;
    }

    @Nullable
    private LocalTransitionPlan resolveRawEdgePlan(int edgeIndex) {
        if (path == null || edgeIndex < 0 || edgeIndex >= path.size() - 1) {
            return null;
        }
        return transitionResolver.resolve(world, body, path.get(edgeIndex), path.get(edgeIndex + 1));
    }

    private boolean remainingPathContainsUnsupportedNode() {
        if (path == null) {
            return false;
        }
        if (trustedExecutionReadyPath) {
            return false;
        }
        for (int i = Math.max(0, edgeIndex + 1); i < path.size(); i++) {
            SurfacePathNode node = path.get(i);
            if (!supportsNodeForBody(node)) {
                return true;
            }
        }
        return false;
    }

    private boolean supportsNodeForBody(SurfacePathNode node) {
        BlockPos supportPos = node.pos().relative(node.side());
        return SurfaceShapeGeometry.supportsAttachmentFace(world, supportPos, node.side());
    }

    private boolean isAnchorNearNode(SurfacePathNode node, Vec3 anchorPoint) {
        BlockPos pos = node.pos();
        double minX = pos.getX() - body.halfWidth() - 1.0E-3D;
        double maxX = pos.getX() + 1.0D + body.halfWidth() + 1.0E-3D;
        double minY = pos.getY() - body.halfHeight() - 0.501D;
        double maxY = pos.getY() + 1.0D + body.halfHeight() + 1.0E-3D;
        double minZ = pos.getZ() - body.halfWidth() - 1.0E-3D;
        double maxZ = pos.getZ() + 1.0D + body.halfWidth() + 1.0E-3D;

        if (node.side() == Direction.DOWN) {
            minY = pos.getY() - body.halfHeight() - 1.0D - 1.0E-3D;
        } else if (node.side() == Direction.UP) {
            maxY = pos.getY() + 1.0D + body.halfHeight() + 1.0D + 1.0E-3D;
        }

        return anchorPoint.x >= minX && anchorPoint.x <= maxX
                && anchorPoint.y >= minY && anchorPoint.y <= maxY
                && anchorPoint.z >= minZ && anchorPoint.z <= maxZ;
    }

    private boolean isSmallConfinedSlabTunnelNode(SurfacePathNode node, AABB anchorBox) {
        if (node.side() != Direction.DOWN || body.width() > 0.75D || body.height() > 0.55D) {
            return false;
        }

        BlockPos pos = node.pos();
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

    @Nullable
    private String detectAutomaticInvalidationReason() {
        if (!config.allowGlobalReplanRecovery() || path == null || activePlan == null) {
            return null;
        }

        if (nextPlan == null && edgeIndex + 1 < path.size() - 1) {
            return "next plan became unavailable";
        }

        if (nextPlan != null && !edgeValidator.validate(world, body, nextPlan).valid()) {
            return "next plan became invalid";
        }

        if (remainingPathContainsUnsupportedNode()) {
            return "remaining path support changed";
        }

        return null;
    }

    @Nullable
    private RecoveryCandidate buildGlobalReplanCandidate(@Nullable FailedTransitionHint failedTransitionHint) {
        if (path == null || path.isEmpty()) {
            return null;
        }

        int anchorIndex = failedTransitionHint == null
                ? Math.max(0, Math.min(stableEdgeIndex, path.size() - 1))
                : Math.max(0, Math.min(failedTransitionHint.fromIndex(), path.size() - 1));
        SurfacePathNode anchorNode = path.get(anchorIndex);
        SurfacePathNode goalNode = path.get(path.size() - 1);
        trace("replan-start anchor=" + nodeSignature(anchorNode)
                + " goal=" + nodeSignature(goalNode)
                + " failedTransition=" + (failedTransitionHint == null
                ? "none"
                : nodeSignature(failedTransitionHint.fromNode()) + "->" + nodeSignature(failedTransitionHint.toNode())));

        if (failedTransitionHint != null) {
            trace("replan-ban-transition from=" + nodeSignature(failedTransitionHint.fromNode()) + " to=" + nodeSignature(failedTransitionHint.toNode()));
            executionBannedTransitions.add(new ExecutionAwareSurfacePathPlanner.BannedTransition(
                    failedTransitionHint.fromNode(),
                    failedTransitionHint.toNode()
            ));
        }

        List<SurfacePathNode> replanned = findExecutionReadyPath(anchorNode.pos(), goalNode.pos(), failedTransitionHint);

        if (replanned == null || replanned.size() < 2) {
            trace("replan-missing anchor=" + nodeSignature(anchorNode) + " goal=" + nodeSignature(goalNode));
            return null;
        }

        trace("replan-found anchor=" + nodeSignature(anchorNode) + " goal=" + nodeSignature(goalNode) + " path=" + pathSignature(replanned));

        AttachmentState resetAttachment = AttachmentState.anchored(replanned.get(0).side(), replanned.get(0).pos());
        Vec3 resetPosition = targetPointResolver.resolveAnchorPoint(world, replanned.get(0), body);
        LocalTransitionPlan firstPlan = transitionResolver.resolve(world, body, replanned.get(0), replanned.get(1));
        if (firstPlan == null || !edgeValidator.validate(world, body, firstPlan).valid()) {
            trace("replan-first-edge-invalid from=" + nodeSignature(replanned.get(0)) + " to=" + nodeSignature(replanned.get(1)));
            return null;
        }

        return new RecoveryCandidate(firstPlan, resetPosition, resetAttachment, true, List.copyOf(replanned), 0);
    }

    @Nullable
    private List<SurfacePathNode> findExecutionReadyPath(BlockPos startPos,
                                                         BlockPos goalPos,
                                                         @Nullable FailedTransitionHint failedTransitionHint) {
        Set<ExecutionAwareSurfacePathPlanner.BannedTransition> bannedTransitions = new LinkedHashSet<>(executionBannedTransitions);
        if (failedTransitionHint != null) {
            bannedTransitions.add(new ExecutionAwareSurfacePathPlanner.BannedTransition(
                    failedTransitionHint.fromNode(),
                    failedTransitionHint.toNode()
            ));
        }
        return new ExecutionAwareSurfacePathPlanner(world, body, transitionResolver, edgeValidator, bannedTransitions)
                .findBestPath(startPos, goalPos);
    }

    @Nullable
    private FailedTransitionHint failedTransitionHint(String reason) {
        if (reason == null || path == null) {
            return null;
        }
        if (reason.contains("next plan")) {
            return failedTransitionHintForEdge(edgeIndex + 1);
        }
        if (reason.contains("active plan")) {
            return failedTransitionHintForEdge(edgeIndex);
        }
        return null;
    }

    @Nullable
    private FailedTransitionHint failedTransitionHintForEdge(int pathEdgeIndex) {
        if (path == null || pathEdgeIndex < 0 || pathEdgeIndex + 1 >= path.size()) {
            return null;
        }
        return new FailedTransitionHint(path.get(pathEdgeIndex), path.get(pathEdgeIndex + 1), pathEdgeIndex);
    }

    @Nullable
    private List<SurfacePathNode> findExecutionAwarePath(BlockPos startPos, BlockPos goalPos) {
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
                List<SurfacePathNode> candidate = findExecutionAwarePath(startPos, startSide, goalPos, goalSide);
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
    private List<SurfacePathNode> findExecutionAwarePath(BlockPos startPos,
                                                         Direction startSide,
                                                         BlockPos goalPos,
                                                         Direction goalSide) {
        SurfacePathNode start = new SurfacePathNode(startPos, startSide);
        SurfacePathNode goal = new SurfacePathNode(goalPos, goalSide);

        PriorityQueue<ExecutionNodeRecord> openSet = new PriorityQueue<>(Comparator.comparingDouble(ExecutionNodeRecord::fScore));
        Map<SurfacePathNode, SurfacePathNode> cameFrom = new HashMap<>();
        Map<SurfacePathNode, Float> gScore = new HashMap<>();

        gScore.put(start, 0.0f);
        openSet.add(new ExecutionNodeRecord(start, heuristic(start, goal), 0.0f));

        int expansions = 0;
        while (!openSet.isEmpty() && expansions++ < REPLAN_MAX_EXPANSIONS) {
            ExecutionNodeRecord record = openSet.poll();
            SurfacePathNode current = record.node();
            float currentScore = gScore.getOrDefault(current, Float.POSITIVE_INFINITY);
            if (record.gScore() > currentScore) {
                continue;
            }

            if (current.equals(goal)) {
                return reconstructPath(cameFrom, current);
            }

            for (ExecutionNeighbor neighbor : collectExecutionAwareNeighbors(current)) {
                float tentative = currentScore + neighbor.cost();
                if (tentative < gScore.getOrDefault(neighbor.node(), Float.POSITIVE_INFINITY)) {
                    cameFrom.put(neighbor.node(), current);
                    gScore.put(neighbor.node(), tentative);
                    openSet.add(new ExecutionNodeRecord(
                            neighbor.node(),
                            tentative + heuristic(neighbor.node(), goal),
                            tentative
                    ));
                }
            }
        }

        return null;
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
                score += distance == 1 ? 1.0f : REPLAN_SAME_SIDE_STEP_COST;
            } else if (previous.pos().equals(current.pos())) {
                score += REPLAN_SIDE_SWITCH_COST;
            } else {
                score += REPLAN_CORNER_TRANSITION_COST;
            }
        }
        return score;
    }

    private static float heuristic(SurfacePathNode current, SurfacePathNode goal) {
        int dx = Math.abs(current.pos().getX() - goal.pos().getX());
        int dy = Math.abs(current.pos().getY() - goal.pos().getY());
        int dz = Math.abs(current.pos().getZ() - goal.pos().getZ());
        return dx + dy + dz + (current.side() == goal.side() ? 0.0f : REPLAN_SIDE_SWITCH_COST);
    }

    private List<ExecutionNeighbor> collectExecutionAwareNeighbors(SurfacePathNode current) {
        List<ExecutionNeighbor> neighbors = new ArrayList<>();

        for (Direction direction : SurfacePathSupport.tangentialDirections(current.side())) {
            addExecutionAwareSameSideNeighbor(neighbors, current, current.pos().relative(direction), 1.0f);
            if (current.side() == Direction.DOWN || current.side() == Direction.UP) {
                addExecutionAwareSameSideNeighbor(
                        neighbors,
                        current,
                        current.pos().relative(direction).relative(current.side().getOpposite()),
                        REPLAN_SAME_SIDE_STEP_COST
                );
                addExecutionAwareSameSideNeighbor(
                        neighbors,
                        current,
                        current.pos().relative(direction).relative(current.side()),
                        REPLAN_SAME_SIDE_STEP_COST
                );
                addExecutionAwareThinPanelBypassNeighbor(neighbors, current, direction);
            }
        }

        for (Direction side : SurfacePathSupport.getSupportedSides(world, current.pos())) {
            if (side != current.side()) {
                addExecutionAwareNeighbor(neighbors, current, new SurfacePathNode(current.pos(), side), REPLAN_SIDE_SWITCH_COST);
            }
        }

        neighbors.addAll(collectExecutionAwareSurfaceTransitions(current));
        return neighbors;
    }

    private void addExecutionAwareSameSideNeighbor(List<ExecutionNeighbor> neighbors,
                                                   SurfacePathNode current,
                                                   BlockPos nextPos,
                                                   float cost) {
        if (!SurfacePathSupport.supportsSide(world, nextPos, current.side())) {
            return;
        }
        addExecutionAwareNeighbor(neighbors, current, new SurfacePathNode(nextPos, current.side()), cost);
    }

    private void addExecutionAwareNeighbor(List<ExecutionNeighbor> neighbors,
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

        for (ExecutionNeighbor existing : neighbors) {
            if (existing.node().equals(target)) {
                return;
            }
        }
        neighbors.add(new ExecutionNeighbor(target, cost + nodePenalty));
    }

    private void addExecutionAwareThinPanelBypassNeighbor(List<ExecutionNeighbor> neighbors,
                                                          SurfacePathNode current,
                                                          Direction direction) {
        if (current.side() != Direction.DOWN) {
            return;
        }

        BlockPos intervening = current.pos().relative(direction);
        if (!SurfaceShapeGeometry.isTraversableThinOccupant(world.collisionShape(intervening))) {
            return;
        }

        BlockPos landing = intervening.relative(direction);
        if (!SurfacePathSupport.supportsSide(world, landing, current.side())) {
            return;
        }

        addExecutionAwareNeighbor(neighbors, current, new SurfacePathNode(landing, current.side()), REPLAN_SAME_SIDE_STEP_COST + 0.35f);
    }

    private float executionNodePenalty(SurfacePathNode node) {
        if (node.side() == Direction.DOWN) {
            return 0.0f;
        }

        BlockPos supportPos = node.pos().relative(node.side());
        if (!SurfaceShapeGeometry.hasBroadAttachmentFace(world, supportPos, node.side())) {
            return Float.POSITIVE_INFINITY;
        }

        return node.side() == Direction.UP ? REPLAN_CEILING_NODE_PENALTY : REPLAN_NON_FLOOR_NODE_PENALTY;
    }

    private List<ExecutionNeighbor> collectExecutionAwareSurfaceTransitions(SurfacePathNode current) {
        List<ExecutionNeighbor> neighbors = new ArrayList<>();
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
                addExecutionAwareNeighbor(neighbors, current, target, REPLAN_CORNER_TRANSITION_COST);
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

    @Nullable
    private LocalTransitionPlan rebasePlan(LocalTransitionPlan template, Vec3 startPoint) {
        if (template.waypoints().isEmpty()) {
            return null;
        }

        Vec3 goalPoint = template.waypoints().get(template.waypoints().size() - 1).target();
        double currentGoalDistance = startPoint.distanceTo(goalPoint);
        LocalTransitionPlan monotonic = firstValidRebasedPlan(template, startPoint, goalPoint, currentGoalDistance, true);
        if (monotonic != null) {
            return monotonic;
        }
        return firstValidRebasedPlan(template, startPoint, goalPoint, currentGoalDistance, false);
    }

    @Nullable
    private LocalTransitionPlan activatePlannedEdge(@Nullable LocalTransitionPlan planned, Vec3 startPoint) {
        if (planned == null) {
            return null;
        }

        LocalTransitionPlan rebased = rebasePlan(planned, startPoint);
        if (rebased != null) {
            return rebased;
        }

        return edgeValidator.validate(world, body, planned).valid() ? planned : null;
    }

    @Nullable
    private LocalTransitionPlan firstValidRebasedPlan(LocalTransitionPlan template,
                                                      Vec3 startPoint,
                                                      Vec3 goalPoint,
                                                      double currentGoalDistance,
                                                      boolean requireMonotonicProgress) {
        List<LocalWaypoint> waypoints = template.waypoints();
        for (int i = 0; i < waypoints.size(); i++) {
            List<LocalWaypoint> suffix = waypoints.subList(i, waypoints.size());
            if (suffix.isEmpty()) {
                continue;
            }

            Vec3 firstTarget = suffix.get(0).target();
            if (requireMonotonicProgress && firstTarget.distanceTo(goalPoint) > currentGoalDistance + config.waypointReachDistance()) {
                continue;
            }

            LocalTransitionPlan candidate = new LocalTransitionPlan(
                    template.kind(),
                    template.fromNode(),
                    template.toNode(),
                    startPoint,
                    suffix
            );
            if (edgeValidator.validate(world, body, candidate).valid()) {
                return candidate;
            }
        }
        return null;
    }

    private AttachmentState advanceAttachmentState(LocalWaypoint waypoint) {
        EnumSet<Direction> availableSides = waypoint.allowedSides().isEmpty()
                ? EnumSet.of(attachmentState.primarySide())
                : EnumSet.copyOf(waypoint.allowedSides());
        Direction primary = availableSides.contains(attachmentState.primarySide())
                ? attachmentState.primarySide()
                : availableSides.iterator().next();

        SurfacePathNode stableNode = path.get(Math.min(edgeIndex + 1, path.size() - 1));
        boolean transitioning = availableSides.size() > 1;
        Direction transitionFrom = attachmentState.primarySide();
        Direction transitionTo = transitioning ? stableNode.side() : primary;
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

    private void registerPause() {
        pauseTicks++;
        pauseStreak++;
        maxPauseStreak = Math.max(maxPauseStreak, pauseStreak);
    }

    private void succeed() {
        status = SurfacePathFollowerStatus.SUCCEEDED;
        message = "";
        trace("succeed edge=" + edgeIndex + " ticks=" + tickCount);
    }

    private void fail(String message) {
        status = SurfacePathFollowerStatus.FAILED;
        this.message = message;
        trace("fail edge=" + edgeIndex + " message=" + message);
    }

    private void traceEdgeFailure(String reason, int pathEdgeIndex, @Nullable LocalTransitionPlan plan) {
        if (path == null || pathEdgeIndex < 0 || pathEdgeIndex + 1 >= path.size()) {
            trace("edge-plan-failed edge=" + pathEdgeIndex + " reason=" + reason);
            return;
        }
        SurfacePathNode from = path.get(pathEdgeIndex);
        SurfacePathNode to = path.get(pathEdgeIndex + 1);
        String kind = plan == null ? "" : " kind=" + plan.kind().name();
        trace("edge-plan-failed edge=" + pathEdgeIndex
                + " from=" + nodeSignature(from)
                + " to=" + nodeSignature(to)
                + kind
                + " reason=" + reason);
    }

    private void trace(String message) {
        if (executionTrace.size() >= 128) {
            return;
        }
        executionTrace.add(message);
    }

    private void captureTick(String phase) {
        if (!config.captureTickTrace() || tickTrace.size() >= config.maxTicks() + 8) {
            return;
        }

        Vec3 target = null;
        if (activePlan != null && waypointIndex >= 0 && waypointIndex < activePlan.waypoints().size()) {
            target = activePlan.waypoints().get(waypointIndex).target();
        }
        double distanceToTarget = target == null ? -1.0D : currentPosition.distanceTo(target);
        String transitionKind = activePlan == null ? "" : activePlan.kind().name();
        String primarySide = attachmentState == null ? "" : attachmentState.primarySide().getName();
        boolean transitioning = attachmentState != null && attachmentState.transitioning();
        tickTrace.add(new SurfacePathFollowerTickTrace(
                tickCount,
                phase,
                status.name(),
                edgeIndex,
                waypointIndex,
                currentPosition,
                target,
                distanceToTarget,
                transitionKind,
                primarySide,
                transitioning,
                recoveryCount,
                replanCount,
                message
        ));
    }

    private static String nodeSignature(SurfacePathNode node) {
        return "(" + node.pos().getX() + "," + node.pos().getY() + "," + node.pos().getZ() + "):" + node.side().getName();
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

    private record RecoveryCandidate(
            LocalTransitionPlan plan,
            Vec3 startPosition,
            AttachmentState startAttachmentState,
            boolean countsAsReplan,
            @Nullable List<SurfacePathNode> replacementPath,
            int replacementEdgeIndex
    ) {
    }

    private record ExecutionNeighbor(SurfacePathNode node, float cost) {
    }

    private record ExecutionNodeRecord(SurfacePathNode node, float fScore, float gScore) {
    }

    private record FailedTransitionHint(SurfacePathNode fromNode, SurfacePathNode toNode, int fromIndex) {
    }
}
