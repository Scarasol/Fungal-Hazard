package com.scarasol.fungalhazard.gametest;

import com.google.gson.GsonBuilder;
import com.scarasol.fungalhazard.entity.ai.surface.LevelSurfaceWorldView;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceAStarPathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathPlanner;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollower;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerConfig;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerResult;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;
import com.scarasol.fungalhazard.entity.ai.surface.execution.ExecutionAwareSurfacePathPlanner;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionAdapter;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionDiagnosticSupport;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionDiagnostics;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionObservation;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionObservationStatus;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionPathSource;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionProfile;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionScenario;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionSpeedProfile;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelImplementationId;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

final class SurfaceExecutionCaseGameTestAdapter implements TopLevelExecutionAdapter {

    private final TopLevelImplementationId implementationId;
    private final ServerLevel level;
    private final BlockPos origin;
    private final String bodyProfile;
    private final SurfaceTraversalBody body;
    private final SurfacePathFollowerConfig followerConfig;
    private final SurfacePathFinder pathFinder = new SurfaceAStarPathFinder();
    private final Map<String, TopLevelGameTestFixture> fixtures;

    SurfaceExecutionCaseGameTestAdapter(TopLevelImplementationId implementationId,
                                        ServerLevel level,
                                        BlockPos origin,
                                        String bodyProfile,
                                        SurfaceTraversalBody body,
                                        SurfacePathFollowerConfig followerConfig,
                                        Map<String, TopLevelGameTestFixture> fixtures) {
        this.implementationId = implementationId;
        this.level = level;
        this.origin = origin;
        this.bodyProfile = bodyProfile;
        this.body = body;
        this.followerConfig = followerConfig;
        this.fixtures = fixtures;
    }

    @Override
    public TopLevelImplementationId implementationId() {
        return implementationId;
    }

    @Override
    public TopLevelExecutionObservation observe(TopLevelExecutionProfile profile,
                                                String ignoredBodyProfile,
                                                TopLevelExecutionSpeedProfile speedProfile,
                                                TopLevelExecutionScenario scenario) {
        TopLevelGameTestFixture fixture = fixtures.get(scenario.name());
        if (fixture == null) {
            return TopLevelExecutionObservation.pending(
                    implementationId,
                    profile.name(),
                    bodyProfile,
                    speedProfile.name(),
                    speedProfile.stepDistancePerTick(),
                    scenario.name()
            );
        }

        long startNanos = System.nanoTime();
        long materializeStart = System.nanoTime();
        try (TopLevelGameTestMaterializer.Placement placement = TopLevelGameTestMaterializer.place(level, origin, fixture)) {
            long materializeNanos = System.nanoTime() - materializeStart;
            long resolvePathStart = System.nanoTime();
            ResolvedPath resolvedPath = resolvePath(placement, scenario.name());
            long resolvePathNanos = System.nanoTime() - resolvePathStart;
            long diagnosticsStart = System.nanoTime();
            TopLevelExecutionDiagnostics diagnostics = TopLevelExecutionDiagnosticSupport.diagnostics(
                    new LevelSurfaceWorldView(level),
                    body,
                    resolvedPath.source(),
                    resolvedPath.path(),
                    placement.referencePath(),
                    resolvedPath.plannerTrace()
            );
            long diagnosticsNanos = System.nanoTime() - diagnosticsStart;
            TopLevelExecutionDiagnostics.TimingSummary timing = new TopLevelExecutionDiagnostics.TimingSummary(
                    materializeNanos,
                    resolvePathNanos,
                    diagnosticsNanos,
                    0L,
                    resolvedPath.executionAwarePlanningNanos(),
                    resolvedPath.directAStarNanos(),
                    resolvedPath.plannerFallbackNanos(),
                    resolvedPath.plannerTiming().searchNanos(),
                    resolvedPath.plannerTiming().candidateRejectNanos(),
                    resolvedPath.plannerTiming().occupancyNanos(),
                    resolvedPath.plannerTiming().occupancyChecks(),
                    resolvedPath.plannerTiming().transitionNanos(),
                    resolvedPath.plannerTiming().transitionChecks()
            );
            diagnostics = diagnostics.withTiming(timing);
            if (resolvedPath.path() == null || resolvedPath.path().isEmpty()) {
                return finish(profile, speedProfile, scenario, startNanos, TopLevelExecutionObservationStatus.FAILED, 0, 0, 0, 0.0D, 0, 0, 0, 0, "missing path", diagnostics);
            }

            SurfacePathFollower follower = new SurfacePathFollower(
                    followerConfig.withStepDistancePerTick(speedProfile.stepDistancePerTick())
            );
            long followStart = System.nanoTime();
            SurfacePathFollowerResult result = follower.follow(new LevelSurfaceWorldView(level), body, resolvedPath.path());
            long followNanos = System.nanoTime() - followStart;
            diagnostics = diagnostics.withTiming(new TopLevelExecutionDiagnostics.TimingSummary(
                    materializeNanos,
                    resolvePathNanos,
                    diagnosticsNanos,
                    followNanos,
                    resolvedPath.executionAwarePlanningNanos(),
                    resolvedPath.directAStarNanos(),
                    resolvedPath.plannerFallbackNanos(),
                    resolvedPath.plannerTiming().searchNanos(),
                    resolvedPath.plannerTiming().candidateRejectNanos(),
                    resolvedPath.plannerTiming().occupancyNanos(),
                    resolvedPath.plannerTiming().occupancyChecks(),
                    resolvedPath.plannerTiming().transitionNanos(),
                    resolvedPath.plannerTiming().transitionChecks()
            ));
            TopLevelExecutionObservationStatus status = result.success()
                    ? TopLevelExecutionObservationStatus.PASSED
                    : TopLevelExecutionObservationStatus.FAILED;
            return finish(
                    profile,
                    speedProfile,
                    scenario,
                    startNanos,
                    status,
                    result.tickCount(),
                    result.pathNodeCount(),
                    result.stepCount(),
                    result.averageStepLength(),
                    result.pauseTicks(),
                    result.maxPauseStreak(),
                    result.recoveryCount(),
                    result.replanCount(),
                    result.message(),
                    diagnostics
            );
        }
    }

    private TopLevelExecutionObservation finish(TopLevelExecutionProfile profile,
                                                TopLevelExecutionSpeedProfile speedProfile,
                                                TopLevelExecutionScenario scenario,
                                                long startNanos,
                                                TopLevelExecutionObservationStatus status,
                                                int tickCount,
                                                int pathNodeCount,
                                                int stepCount,
                                                double averageStepLength,
                                                int pauseTicks,
                                                int maxPauseStreak,
                                                int recoveryCount,
                                                int replanCount,
                                                String message,
                                                TopLevelExecutionDiagnostics diagnostics) {
        boolean correct = SurfaceExecutionCaseExpectations.isCorrect(
                scenario.name(),
                bodyProfile,
                status
        );
        boolean success = status == TopLevelExecutionObservationStatus.PASSED;
        return new TopLevelExecutionObservation(
                implementationId,
                profile.name(),
                bodyProfile,
                speedProfile.name(),
                speedProfile.stepDistancePerTick(),
                scenario.name(),
                status,
                success,
                implementationId == TopLevelImplementationId.OUR_V2 ? correct : success,
                System.nanoTime() - startNanos,
                tickCount,
                pathNodeCount,
                stepCount,
                averageStepLength,
                pauseTicks,
                maxPauseStreak,
                recoveryCount,
                replanCount,
                message,
                diagnostics
        );
    }

    private ResolvedPath resolvePath(TopLevelGameTestMaterializer.Placement placement, String scenarioName) {
        if (!placement.explicitPath().isEmpty()) {
            return new ResolvedPath(
                    placement.explicitPath(),
                    TopLevelExecutionPathSource.EXPLICIT,
                    TopLevelExecutionDiagnostics.PlannerTraceSummary.empty(),
                    0L,
                    0L,
                    0L,
                    ExecutionAwareSurfacePathPlanner.PlannerTimingSnapshot.empty()
            );
        }

        LevelSurfaceWorldView world = new LevelSurfaceWorldView(level);
        ExecutionAwareSurfacePathPlanner executionAwarePlanner = null;
        TopLevelExecutionDiagnostics.PlannerTraceSummary plannerTrace = TopLevelExecutionDiagnostics.PlannerTraceSummary.empty();
        long executionAwarePlanningNanos = 0L;
        long directAStarNanos = 0L;
        long plannerFallbackNanos = 0L;
        if (implementationId == TopLevelImplementationId.OUR_V2) {
            executionAwarePlanner = new ExecutionAwareSurfacePathPlanner(
                    world,
                    body,
                    new com.scarasol.fungalhazard.entity.ai.surface.execution.LocalTransitionResolver(),
                    new com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceEdgeValidator()
            );
            List<SurfacePathNode> executionAware;
            long executionAwareStart = System.nanoTime();
            if (shouldTraceScenario(scenarioName)) {
                ExecutionAwareSurfacePathPlanner.PlannerTraceSelection selection =
                        executionAwarePlanner.traceBestBetweenAnchors(placement.startPos(), placement.goalPos());
                if (selection != null) {
                    plannerTrace = writePlannerTrace(scenarioName, placement, selection);
                    executionAware = selection.trace().path();
                } else {
                    executionAware = null;
                }
            } else {
                executionAware = executionAwarePlanner.findBestPath(placement.startPos(), placement.goalPos());
            }
            executionAwarePlanningNanos = System.nanoTime() - executionAwareStart;
            if (executionAware != null && !executionAware.isEmpty()) {
                return new ResolvedPath(
                        executionAware,
                        TopLevelExecutionPathSource.EXECUTION_AWARE,
                        plannerTrace,
                        executionAwarePlanningNanos,
                        directAStarNanos,
                        plannerFallbackNanos,
                        executionAwarePlanner.timingSnapshot()
                );
            }
        }

        long directAStarStart = System.nanoTime();
        List<SurfacePathNode> direct = pathFinder.findPath(
                world,
                placement.startPos(),
                placement.startSide(),
                placement.goalPos(),
                placement.goalSide()
        );
        directAStarNanos = System.nanoTime() - directAStarStart;
        if (direct != null && !direct.isEmpty()
                && (executionAwarePlanner == null
                || !requiresStrictBodyAwareFallback()
                || executionAwarePlanner.acceptsCandidatePath(direct))) {
            return new ResolvedPath(
                    direct,
                    TopLevelExecutionPathSource.ASTAR_DIRECT,
                    plannerTrace,
                    executionAwarePlanningNanos,
                    directAStarNanos,
                    plannerFallbackNanos,
                    executionAwarePlanner == null ? ExecutionAwareSurfacePathPlanner.PlannerTimingSnapshot.empty() : executionAwarePlanner.timingSnapshot()
            );
        }

        BlockPos resolvedStart = SurfacePathPlanner.resolveAnchor(world, placement.startPos());
        BlockPos resolvedGoal = SurfacePathPlanner.resolveAnchor(world, placement.goalPos());
        if (resolvedStart == null || resolvedGoal == null) {
            return new ResolvedPath(
                    null,
                    TopLevelExecutionPathSource.MISSING,
                    plannerTrace,
                    executionAwarePlanningNanos,
                    directAStarNanos,
                    plannerFallbackNanos,
                    executionAwarePlanner == null ? ExecutionAwareSurfacePathPlanner.PlannerTimingSnapshot.empty() : executionAwarePlanner.timingSnapshot()
            );
        }

        long plannerFallbackStart = System.nanoTime();
        SurfacePathPlanner.PlannedSurfacePath planned = SurfacePathPlanner.findBestPath(pathFinder, world, resolvedStart, resolvedGoal);
        plannerFallbackNanos = System.nanoTime() - plannerFallbackStart;
        return planned == null
                || (executionAwarePlanner != null
                && requiresStrictBodyAwareFallback()
                && !executionAwarePlanner.acceptsCandidatePath(planned.nodes()))
                ? new ResolvedPath(
                null,
                TopLevelExecutionPathSource.MISSING,
                plannerTrace,
                executionAwarePlanningNanos,
                directAStarNanos,
                plannerFallbackNanos,
                executionAwarePlanner == null ? ExecutionAwareSurfacePathPlanner.PlannerTimingSnapshot.empty() : executionAwarePlanner.timingSnapshot()
        )
                : new ResolvedPath(
                planned.nodes(),
                TopLevelExecutionPathSource.PLANNER_FALLBACK,
                plannerTrace,
                executionAwarePlanningNanos,
                directAStarNanos,
                plannerFallbackNanos,
                executionAwarePlanner == null ? ExecutionAwareSurfacePathPlanner.PlannerTimingSnapshot.empty() : executionAwarePlanner.timingSnapshot()
        );
    }

    private boolean requiresStrictBodyAwareFallback() {
        return body.width() > 2.0D;
    }

    private boolean shouldTraceScenario(String scenarioName) {
        return ("case17".equalsIgnoreCase(scenarioName) || "case21".equalsIgnoreCase(scenarioName))
                && ("default".equalsIgnoreCase(bodyProfile) || "large".equalsIgnoreCase(bodyProfile));
    }

    private TopLevelExecutionDiagnostics.PlannerTraceSummary writePlannerTrace(String scenarioName,
                                                                              TopLevelGameTestMaterializer.Placement placement,
                                                                              ExecutionAwareSurfacePathPlanner.PlannerTraceSelection selection) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("scenario", scenarioName);
        payload.put("bodyProfile", bodyProfile);
        payload.put("startPos", placement.startPos().toShortString());
        payload.put("startSide", placement.startSide().getName());
        payload.put("goalPos", placement.goalPos().toShortString());
        payload.put("goalSide", placement.goalSide().getName());
        payload.put("selectedStartSide", selection.startSide().getName());
        payload.put("selectedGoalSide", selection.goalSide().getName());
        payload.put("goalTouched", selection.goalTouched());
        payload.put("closestDistanceToGoal", selection.closestDistanceToGoal());
        payload.put("path", selection.trace().path() == null
                ? List.of()
                : selection.trace().path().stream()
                .map(node -> node.pos().toShortString() + ":" + node.side().getName())
                .toList());
        payload.put("expansions", selection.trace().expansions());
        payload.put("attempts", selection.trace().attempts());

        Path output = Path.of("logs", "planner-trace-" + scenarioName + "-" + bodyProfile + ".json");
        try {
            Files.createDirectories(output.getParent());
            Files.writeString(output, new GsonBuilder().setPrettyPrinting().create().toJson(payload));
        } catch (IOException exception) {
            throw new IllegalStateException("failed to write planner trace to " + output, exception);
        }
        return new TopLevelExecutionDiagnostics.PlannerTraceSummary(
                true,
                output.toString(),
                selection.startSide().getName(),
                selection.goalSide().getName(),
                selection.goalTouched(),
                selection.closestDistanceToGoal(),
                selection.expansionCount(),
                selection.acceptedNeighborCount(),
                selection.trace().attempts().stream()
                        .map(attempt -> new TopLevelExecutionDiagnostics.PlannerAttemptSummary(
                                attempt.attempt(),
                                attempt.candidatePath() == null ? "" : signature(attempt.candidatePath()),
                                attempt.failureCategory() == null ? "" : attempt.failureCategory().name(),
                                attempt.failureNodes().isEmpty() ? "" : signature(attempt.failureNodes(), " | "),
                                attempt.searchNanos(),
                                attempt.candidateRejectNanos(),
                                attempt.totalNanos()
                        ))
                        .toList()
        );
    }

    private String signature(List<SurfacePathNode> path) {
        return signature(path, " -> ");
    }

    private String signature(List<SurfacePathNode> path, String delimiter) {
        return path.stream()
                .map(node -> "(" + node.pos().getX() + "," + node.pos().getY() + "," + node.pos().getZ() + "):" + node.side().getName())
                .reduce((left, right) -> left + delimiter + right)
                .orElse("");
    }

    private record ResolvedPath(List<SurfacePathNode> path,
                                TopLevelExecutionPathSource source,
                                TopLevelExecutionDiagnostics.PlannerTraceSummary plannerTrace,
                                long executionAwarePlanningNanos,
                                long directAStarNanos,
                                long plannerFallbackNanos,
                                ExecutionAwareSurfacePathPlanner.PlannerTimingSnapshot plannerTiming) {
    }
}
