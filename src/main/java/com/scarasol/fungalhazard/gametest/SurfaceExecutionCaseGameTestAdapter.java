package com.scarasol.fungalhazard.gametest;

import com.google.gson.GsonBuilder;
import com.scarasol.fungalhazard.entity.ai.surface.LevelSurfaceWorldView;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceAStarPathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.reference.nyf.NyfSurfacePathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathPlanner;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollower;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerConfig;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerResult;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePlannerDiagnostics;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;
import com.scarasol.fungalhazard.entity.ai.surface.execution.ExecutionAwareSurfacePathPlanner;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionAdapter;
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

    private static final String TRACE_CASES_PROPERTY = "fh.gametest.traceCases";
    private static final String TRACE_CASES_ENV = "FH_GAMETEST_TRACE_CASES";

    private final TopLevelImplementationId implementationId;
    private final ServerLevel level;
    private final BlockPos origin;
    private final String bodyProfile;
    private final SurfaceTraversalBody body;
    private final SurfacePathFollowerConfig followerConfig;
    private final SurfacePathFinder pathFinder;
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
        this.pathFinder = implementationId == TopLevelImplementationId.NYF
                ? new NyfSurfacePathFinder()
                : new SurfaceAStarPathFinder();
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

        long materializeStart = System.nanoTime();
        try (TopLevelGameTestMaterializer.Placement placement = TopLevelGameTestMaterializer.place(level, origin, fixture)) {
            long materializeNanos = System.nanoTime() - materializeStart;
            SurfacePathFollowerConfig activeFollowerConfig = followerConfig
                    .withStepDistancePerTick(speedProfile.stepDistancePerTick());
            long resolvePathStart = System.nanoTime();
            ResolvedPath resolvedPath = resolvePath(placement, scenario.name(), activeFollowerConfig);
            long resolvePathNanos = System.nanoTime() - resolvePathStart;
            long diagnosticsStart = System.nanoTime();
            TopLevelExecutionDiagnostics diagnostics = diagnostics(
                    new LevelSurfaceWorldView(level),
                    resolvedPath.source(),
                    resolvedPath.path(),
                    placement.referencePath(),
                    resolvedPath.plannerDecision(),
                    resolvedPath.plannerTrace(),
                    activeFollowerConfig
            );
            long diagnosticsNanos = System.nanoTime() - diagnosticsStart;
            TopLevelExecutionDiagnostics.TimingSummary timing = new TopLevelExecutionDiagnostics.TimingSummary(
                    materializeNanos,
                    resolvePathNanos,
                    diagnosticsNanos,
                    0L,
                    resolvedPath.executionAwarePlanningNanos(),
                    resolvedPath.plannerTraceNanos(),
                    resolvedPath.directAStarNanos(),
                    resolvedPath.plannerFallbackNanos(),
                    resolvedPath.plannerTiming().searchNanos(),
                    resolvedPath.plannerTiming().nodeEvaluationNanos(),
                    resolvedPath.plannerTiming().nodeEvaluationChecks()
            );
            diagnostics = diagnostics.withTiming(timing);
            if (resolvedPath.path() == null || resolvedPath.path().isEmpty()) {
                deleteStaleTickTrace(bodyProfile, scenario.name());
                return finish(profile, speedProfile, scenario, productionRuntimeNanos(resolvedPath, 0L), TopLevelExecutionObservationStatus.FAILED, 0, 0, 0, 0.0D, 0, 0, 0, 0, "missing path", diagnostics);
            }

            SurfacePathFollower follower = new SurfacePathFollower(activeFollowerConfig);
            LevelSurfaceWorldView world = new LevelSurfaceWorldView(level);
            SurfaceFollowerGameTestHarness.TickObserver observer = implementationId == TopLevelImplementationId.OUR_V2
                    ? (before, beforeResult, after, afterResult) -> SurfaceFollowerGameTestProbe.observeTick(
                    world,
                    body,
                    activeFollowerConfig,
                    resolvedPath.path(),
                    before,
                    beforeResult,
                    after,
                    afterResult
            )
                    : null;
            SurfaceFollowerGameTestHarness.Run followerRun = SurfaceFollowerGameTestHarness.run(
                    follower,
                    world,
                    body,
                    resolvedPath.path(),
                    observer
            );
            SurfacePathFollowerResult result = followerRun.result();
            long followNanos = followerRun.productionNanos();
            String tickTracePath = "";
            if (shouldWriteTickTrace(scenario.name(), result)) {
                tickTracePath = SurfaceExecutionTickTraceWriter.write(
                        Path.of("logs"),
                        implementationId.name().toLowerCase(java.util.Locale.ROOT),
                        bodyProfile,
                        scenario.name(),
                        resolvedPath.source(),
                        resolvedPath.path(),
                        result,
                        followerRun.tickTrace()
                ).toString();
            } else {
                deleteStaleTickTrace(bodyProfile, scenario.name());
            }
            diagnostics = diagnostics.withTiming(new TopLevelExecutionDiagnostics.TimingSummary(
                    materializeNanos,
                    resolvePathNanos,
                    diagnosticsNanos,
                    followNanos,
                    resolvedPath.executionAwarePlanningNanos(),
                    resolvedPath.plannerTraceNanos(),
                    resolvedPath.directAStarNanos(),
                    resolvedPath.plannerFallbackNanos(),
                    resolvedPath.plannerTiming().searchNanos(),
                    resolvedPath.plannerTiming().nodeEvaluationNanos(),
                    resolvedPath.plannerTiming().nodeEvaluationChecks()
            )).withExecutionTickTracePath(tickTracePath);
            TopLevelExecutionObservationStatus status = result.success()
                    ? TopLevelExecutionObservationStatus.PASSED
                    : TopLevelExecutionObservationStatus.FAILED;
            return finish(
                    profile,
                    speedProfile,
                    scenario,
                    productionRuntimeNanos(resolvedPath, followNanos),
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
                                                long runtimeNanos,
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
        boolean correctnessEvaluated = implementationId == TopLevelImplementationId.OUR_V2
                && SurfaceExecutionCaseExpectations.expectedSuccess(scenario.name(), bodyProfile) != null;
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
                correctnessEvaluated,
                runtimeNanos,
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

    private ResolvedPath resolvePath(TopLevelGameTestMaterializer.Placement placement,
                                     String scenarioName,
                                     SurfacePathFollowerConfig analysisConfig) {
        if (!placement.explicitPath().isEmpty()) {
            return new ResolvedPath(
                    placement.explicitPath(),
                    TopLevelExecutionPathSource.EXPLICIT,
                    TopLevelExecutionDiagnostics.PlannerDecisionSummary.empty(),
                    TopLevelExecutionDiagnostics.PlannerTraceSummary.empty(),
                    0L,
                    0L,
                    0L,
                    0L,
                    ExecutionAwareSurfacePathPlanner.PlannerTimingSnapshot.empty()
            );
        }

        LevelSurfaceWorldView world = new LevelSurfaceWorldView(level);
        ExecutionAwareSurfacePathPlanner executionAwarePlanner = null;
        SurfacePlannerDiagnostics plannerDiagnostics = null;
        TopLevelExecutionDiagnostics.PlannerTraceSummary plannerTrace = TopLevelExecutionDiagnostics.PlannerTraceSummary.empty();
        TopLevelExecutionDiagnostics.PlannerDecisionSummary plannerDecision = TopLevelExecutionDiagnostics.PlannerDecisionSummary.empty();
        long executionAwarePlanningNanos = 0L;
        long plannerTraceNanos = 0L;
        long directAStarNanos = 0L;
        long plannerFallbackNanos = 0L;
        if (implementationId == TopLevelImplementationId.OUR_V2) {
            ExecutionAwareSurfacePathPlanner planner = new ExecutionAwareSurfacePathPlanner(
                    world,
                    body
            );
            executionAwarePlanner = planner;
            SurfacePlannerDiagnostics diagnostics = new SurfacePlannerDiagnostics(planner);
            plannerDiagnostics = diagnostics;
            SurfacePlannerDiagnostics.SupportedSideSnapshot startSupport =
                    diagnostics.inspectSupportedSides(placement.startPos());
            SurfacePlannerDiagnostics.SupportedSideSnapshot goalSupport =
                    diagnostics.inspectSupportedSides(placement.goalPos());

            SurfaceExecutionCaseDiagnosticProbe.Result<PrimaryPlannerResult, TopLevelExecutionDiagnostics.PlannerTraceSummary> probe =
                    SurfaceExecutionCaseDiagnosticProbe.run(
                            () -> {
                                List<SurfacePathNode> path = planner.findBestPath(placement.startPos(), placement.goalPos());
                                return new PrimaryPlannerResult(path, planner.timingSnapshot());
                            },
                            primary -> {
                                if (!primary.path().isEmpty() && !shouldTraceScenario(scenarioName)) {
                                    return TopLevelExecutionDiagnostics.PlannerTraceSummary.empty();
                                }
                                List<SurfacePlannerDiagnostics.PlannerTraceSelection> selections =
                                        diagnostics.traceAllBetweenAnchors(placement.startPos(), placement.goalPos());
                                if (selections.isEmpty()) {
                                    return writePlannerNoSelectionTrace(
                                            scenarioName,
                                            placement,
                                            startSupport,
                                            goalSupport,
                                            primary.timing()
                                    );
                                }
                                return writePlannerTrace(
                                        scenarioName,
                                        placement,
                                        selections.get(0),
                                        selections,
                                        primary.timing(),
                                        analysisConfig
                                );
                            }
                    );

            PrimaryPlannerResult primary = probe.productionResult();
            plannerTrace = probe.diagnosticResult();
            executionAwarePlanningNanos = probe.productionNanos();
            plannerTraceNanos = primary.path().isEmpty() || shouldTraceScenario(scenarioName)
                    ? probe.diagnosticNanos()
                    : 0L;
            SurfaceExecutionCasePathPolicy.PathChoice pathChoice = SurfaceExecutionCasePathPolicy.selectV2(primary.path());
            boolean executionAwareFound = !pathChoice.path().isEmpty();
            boolean executionAwareTraceGenerated = plannerTrace.available();
            String executionAwareRejectionReason = executionAwareFound
                    ? ""
                    : summarizeExecutionAwareMissingReason(startSupport, goalSupport, plannerTrace);
            plannerDecision = new TopLevelExecutionDiagnostics.PlannerDecisionSummary(
                    executionAwareFound,
                    executionAwareTraceGenerated,
                    executionAwareRejectionReason,
                    false,
                    false,
                    "",
                    "",
                    "",
                    false,
                    false,
                    "",
                    "",
                    "",
                    startSupport.supportedSides(),
                    goalSupport.supportedSides(),
                    startSupport.sideDecisions(),
                    goalSupport.sideDecisions()
            );
            return new ResolvedPath(
                    pathChoice.path(),
                    pathChoice.source(),
                    plannerDecision,
                    plannerTrace,
                    executionAwarePlanningNanos,
                    plannerTraceNanos,
                    directAStarNanos,
                    plannerFallbackNanos,
                    primary.timing()
            );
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
        boolean directFound = direct != null && !direct.isEmpty();
        SurfacePlannerDiagnostics.CandidatePathAssessment directAssessment =
                directFound && plannerDiagnostics != null
                        ? plannerDiagnostics.inspectCandidatePath(direct)
                        : null;
        boolean directAccepted = directFound
                && (executionAwarePlanner == null
                || (directAssessment != null && directAssessment.accepted()));
        plannerDecision = new TopLevelExecutionDiagnostics.PlannerDecisionSummary(
                plannerDecision.executionAwarePathFound(),
                plannerDecision.executionAwareTraceGenerated(),
                plannerDecision.executionAwareRejectionReason(),
                directFound,
                directAccepted,
                directFound && !directAccepted
                        ? (directAssessment != null && !directAssessment.rejectionReason().isBlank()
                        ? directAssessment.rejectionReason()
                        : "rejected-by-body-aware-fallback")
                        : "",
                directAssessment == null ? "" : directAssessment.pathSignature(),
                directAssessment == null ? "" : directAssessment.rejectedNodeSignature(),
                false,
                false,
                "",
                "",
                "",
                plannerDecision.startSupportedSides(),
                plannerDecision.goalSupportedSides(),
                plannerDecision.startSideDecisions(),
                plannerDecision.goalSideDecisions()
        );
        if (directAccepted) {
            return new ResolvedPath(
                    direct,
                    TopLevelExecutionPathSource.ASTAR_DIRECT,
                    plannerDecision,
                    plannerTrace,
                    executionAwarePlanningNanos,
                    plannerTraceNanos,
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
                    plannerDecision,
                    plannerTrace,
                    executionAwarePlanningNanos,
                    plannerTraceNanos,
                    directAStarNanos,
                    plannerFallbackNanos,
                    executionAwarePlanner == null ? ExecutionAwareSurfacePathPlanner.PlannerTimingSnapshot.empty() : executionAwarePlanner.timingSnapshot()
            );
        }

        long plannerFallbackStart = System.nanoTime();
        SurfacePathPlanner.PlannedSurfacePath planned = SurfacePathPlanner.findBestPath(pathFinder, world, resolvedStart, resolvedGoal);
        plannerFallbackNanos = System.nanoTime() - plannerFallbackStart;
        boolean plannerFallbackFound = planned != null && planned.nodes() != null && !planned.nodes().isEmpty();
        SurfacePlannerDiagnostics.CandidatePathAssessment plannerFallbackAssessment =
                plannerFallbackFound && plannerDiagnostics != null
                        ? plannerDiagnostics.inspectCandidatePath(planned.nodes())
                        : null;
        boolean plannerFallbackAccepted = plannerFallbackFound
                && !(executionAwarePlanner != null
                && (plannerFallbackAssessment == null || !plannerFallbackAssessment.accepted()));
        plannerDecision = new TopLevelExecutionDiagnostics.PlannerDecisionSummary(
                plannerDecision.executionAwarePathFound(),
                plannerDecision.executionAwareTraceGenerated(),
                plannerDecision.executionAwareRejectionReason(),
                plannerDecision.directPathFound(),
                plannerDecision.directPathAccepted(),
                plannerDecision.directPathRejectionReason(),
                plannerDecision.directPathSignature(),
                plannerDecision.directPathRejectedNode(),
                plannerFallbackFound,
                plannerFallbackAccepted,
                plannerFallbackFound && !plannerFallbackAccepted
                        ? (plannerFallbackAssessment != null && !plannerFallbackAssessment.rejectionReason().isBlank()
                        ? plannerFallbackAssessment.rejectionReason()
                        : "fallback-rejected-by-body-aware-filter")
                        : "",
                plannerFallbackAssessment == null ? "" : plannerFallbackAssessment.pathSignature(),
                plannerFallbackAssessment == null ? "" : plannerFallbackAssessment.rejectedNodeSignature(),
                plannerDecision.startSupportedSides(),
                plannerDecision.goalSupportedSides(),
                plannerDecision.startSideDecisions(),
                plannerDecision.goalSideDecisions()
        );
        return plannerFallbackAccepted
                ? new ResolvedPath(
                planned.nodes(),
                TopLevelExecutionPathSource.PLANNER_FALLBACK,
                plannerDecision,
                plannerTrace,
                executionAwarePlanningNanos,
                plannerTraceNanos,
                directAStarNanos,
                plannerFallbackNanos,
                executionAwarePlanner == null ? ExecutionAwareSurfacePathPlanner.PlannerTimingSnapshot.empty() : executionAwarePlanner.timingSnapshot()
        )
                : new ResolvedPath(
                null,
                TopLevelExecutionPathSource.MISSING,
                plannerDecision,
                plannerTrace,
                executionAwarePlanningNanos,
                plannerTraceNanos,
                directAStarNanos,
                plannerFallbackNanos,
                executionAwarePlanner == null ? ExecutionAwareSurfacePathPlanner.PlannerTimingSnapshot.empty() : executionAwarePlanner.timingSnapshot()
        );
    }

    private boolean shouldTraceScenario(String scenarioName) {
        String configured = System.getProperty(TRACE_CASES_PROPERTY);
        if (configured == null || configured.isBlank()) {
            configured = System.getenv(TRACE_CASES_ENV);
        }
        if (configured == null || configured.isBlank()) {
            return false;
        }

        for (String rawToken : configured.split(",")) {
            String token = rawToken.trim();
            if (token.equalsIgnoreCase("all")
                    || token.equals("*")
                    || token.equalsIgnoreCase(scenarioName)
                    || token.equalsIgnoreCase(scenarioName + ":" + bodyProfile)) {
                return true;
            }
        }
        return false;
    }

    private boolean shouldWriteTickTrace(String scenarioName, SurfacePathFollowerResult result) {
        return implementationId == TopLevelImplementationId.OUR_V2
                && (!result.success()
                || result.recoveryCount() > 0
                || result.replanCount() > 0
                || shouldTraceScenario(scenarioName));
    }

    private void deleteStaleTickTrace(String bodyProfile, String scenarioName) {
        if (implementationId != TopLevelImplementationId.OUR_V2) {
            return;
        }
        SurfaceExecutionTickTraceWriter.deleteIfExists(
                Path.of("logs"),
                implementationId.name().toLowerCase(java.util.Locale.ROOT),
                bodyProfile,
                scenarioName
        );
    }

    private TopLevelExecutionDiagnostics diagnostics(LevelSurfaceWorldView world,
                                                      TopLevelExecutionPathSource pathSource,
                                                      List<SurfacePathNode> resolvedPath,
                                                      List<SurfacePathNode> referencePath,
                                                      TopLevelExecutionDiagnostics.PlannerDecisionSummary plannerDecision,
                                                      TopLevelExecutionDiagnostics.PlannerTraceSummary plannerTrace,
                                                      SurfacePathFollowerConfig analysisConfig) {
        PathProbe resolved = probePath(world, pathSource, resolvedPath, analysisConfig);
        PathProbe reference = probePath(
                world, TopLevelExecutionPathSource.EXPLICIT, referencePath, analysisConfig
        );
        return new TopLevelExecutionDiagnostics(
                resolved.source(),
                resolved.signature(),
                resolved.nodeCount(),
                resolved.executable(),
                resolved.message(),
                resolved.failedEdgeIndex(),
                resolved.failedEdge(),
                reference.available(),
                reference.signature(),
                reference.nodeCount(),
                reference.executable(),
                reference.message(),
                resolved.available() && reference.available()
                        && resolved.signature().equals(reference.signature()),
                plannerDecision,
                plannerTrace,
                TopLevelExecutionDiagnostics.TimingSummary.empty(),
                ""
        );
    }

    private PathProbe probePath(LevelSurfaceWorldView world,
                                TopLevelExecutionPathSource source,
                                List<SurfacePathNode> path,
                                SurfacePathFollowerConfig analysisConfig) {
        if (path == null || path.isEmpty()) {
            return new PathProbe(source, false, "", -1, false, "missing path", -1, "");
        }

        SurfaceFollowerGameTestHarness.Analysis analysis = SurfaceFollowerGameTestHarness.analyze(
                world, body, path, analysisConfig
        );
        String failedEdge = analysis.failedEdgeIndex() >= 0 && analysis.failedEdgeIndex() + 1 < path.size()
                ? signature(path.subList(analysis.failedEdgeIndex(), analysis.failedEdgeIndex() + 2))
                : "";
        return new PathProbe(
                source,
                true,
                signature(path),
                path.size(),
                analysis.executable(),
                analysis.message(),
                analysis.failedEdgeIndex(),
                failedEdge
        );
    }

    private String summarizeExecutionAwareMissingReason(SurfacePlannerDiagnostics.SupportedSideSnapshot startSupport,
                                                        SurfacePlannerDiagnostics.SupportedSideSnapshot goalSupport,
                                                        TopLevelExecutionDiagnostics.PlannerTraceSummary plannerTrace) {
        if (startSupport.supportedSides().isEmpty()) {
            return "start-supported-sides-empty";
        }
        if (goalSupport.supportedSides().isEmpty()) {
            return "goal-supported-sides-empty";
        }
        if (plannerTrace.available() && !plannerTrace.attempts().isEmpty()) {
            TopLevelExecutionDiagnostics.PlannerAttemptSummary attempt = plannerTrace.attempts().get(0);
            if (attempt.failureReason() != null && !attempt.failureReason().isBlank()) {
                return attempt.failureReason();
            }
        }
        return "execution-aware-missing";
    }

    private TopLevelExecutionDiagnostics.PlannerTraceSummary writePlannerTrace(String scenarioName,
                                                                              TopLevelGameTestMaterializer.Placement placement,
                                                                              SurfacePlannerDiagnostics.PlannerTraceSelection selection,
                                                                              List<SurfacePlannerDiagnostics.PlannerTraceSelection> alternatives,
                                                                              ExecutionAwareSurfacePathPlanner.PlannerTimingSnapshot primaryTiming,
                                                                              SurfacePathFollowerConfig analysisConfig) {
        LevelSurfaceWorldView world = new LevelSurfaceWorldView(level);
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
        payload.put("selectionCount", alternatives.size());
        payload.put("primaryTiming", primaryTiming);
        payload.put("path", selection.trace().path() == null
                ? List.of()
                : selection.trace().path().stream()
                .map(node -> node.pos().toShortString() + ":" + node.side().getName())
                .toList());
        payload.put("expansions", selection.trace().expansions().stream()
                .map(this::plannerExpansionPayload)
                .toList());
        payload.put("attempts", selection.trace().attempts().stream()
                .map(this::plannerAttemptPayload)
                .toList());
        payload.put("alternatives", alternatives.stream()
                .map(candidate -> alternativePayload(world, candidate, analysisConfig))
                .toList());
        // Detailed occupancy reconstruction is intentionally confined to GameTest output.
        payload.put("occupancyDiagnostics", SurfacePlannerOccupancyGameTestProbe.inspectTrace(
                world, body, selection
        ));

        Path output = writePlannerTracePayload(scenarioName, payload);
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
                        .map(attempt -> {
                            CandidateExecutionSummary candidateExecution = analyzeCandidatePath(
                                    world, attempt.candidatePath(), analysisConfig
                            );
                            return new TopLevelExecutionDiagnostics.PlannerAttemptSummary(
                                    attempt.attempt(),
                                    attempt.candidatePath() == null ? "" : signature(attempt.candidatePath()),
                                    candidateExecution.executable(),
                                    candidateExecution.message(),
                                    candidateExecution.failedEdge(),
                                    attempt.failureReason(),
                                    attempt.failureNodes().isEmpty() ? "" : signature(attempt.failureNodes(), " | "),
                                    attempt.searchNanos(),
                                    attempt.totalNanos()
                            );
                        })
                        .toList()
        );
    }

    private TopLevelExecutionDiagnostics.PlannerTraceSummary writePlannerNoSelectionTrace(
            String scenarioName,
            TopLevelGameTestMaterializer.Placement placement,
            SurfacePlannerDiagnostics.SupportedSideSnapshot startSupport,
            SurfacePlannerDiagnostics.SupportedSideSnapshot goalSupport,
            ExecutionAwareSurfacePathPlanner.PlannerTimingSnapshot primaryTiming) {
        String failureReason;
        if (startSupport.supportedSides().isEmpty()) {
            failureReason = "start-supported-sides-empty";
        } else if (goalSupport.supportedSides().isEmpty()) {
            failureReason = "goal-supported-sides-empty";
        } else {
            failureReason = "trace-returned-no-selections";
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("scenario", scenarioName);
        payload.put("bodyProfile", bodyProfile);
        payload.put("startPos", placement.startPos().toShortString());
        payload.put("startSide", placement.startSide().getName());
        payload.put("goalPos", placement.goalPos().toShortString());
        payload.put("goalSide", placement.goalSide().getName());
        payload.put("selectionCount", 0);
        payload.put("failureCategory", "TRACE_NO_SELECTION");
        payload.put("failureReason", failureReason);
        payload.put("startSupportedSides", startSupport.supportedSides());
        payload.put("goalSupportedSides", goalSupport.supportedSides());
        payload.put("startSideDecisions", startSupport.sideDecisions());
        payload.put("goalSideDecisions", goalSupport.sideDecisions());
        payload.put("primaryTiming", primaryTiming);
        payload.put("occupancyDiagnostics", SurfacePlannerOccupancyGameTestProbe.inspectEndpoints(
                new LevelSurfaceWorldView(level), body, placement.startPos(), placement.goalPos()
        ));

        Path output = writePlannerTracePayload(scenarioName, payload);
        TopLevelExecutionDiagnostics.PlannerAttemptSummary noSelection =
                new TopLevelExecutionDiagnostics.PlannerAttemptSummary(
                        -1,
                        "",
                        false,
                        "planner trace produced no side-pair selection",
                        "",
                        failureReason,
                        "",
                        primaryTiming.searchNanos(),
                        primaryTiming.searchNanos()
                );
        return new TopLevelExecutionDiagnostics.PlannerTraceSummary(
                true,
                output.toString(),
                "",
                "",
                false,
                -1.0F,
                0,
                0,
                List.of(noSelection)
        );
    }

    private Path writePlannerTracePayload(String scenarioName, Map<String, Object> payload) {
        Path output = Path.of("logs", "planner-trace-" + scenarioName + "-" + bodyProfile + ".json");
        try {
            Files.createDirectories(output.getParent());
            Files.writeString(output, new GsonBuilder().setPrettyPrinting().create().toJson(payload));
        } catch (IOException exception) {
            throw new IllegalStateException("failed to write planner trace to " + output, exception);
        }
        return output;
    }

    private CandidateExecutionSummary analyzeCandidatePath(LevelSurfaceWorldView world,
                                                           List<SurfacePathNode> candidatePath,
                                                           SurfacePathFollowerConfig analysisConfig) {
        if (candidatePath == null || candidatePath.isEmpty()) {
            return new CandidateExecutionSummary(false, "missing path", "");
        }

        SurfaceFollowerGameTestHarness.Analysis analysis = SurfaceFollowerGameTestHarness.analyze(
                world, body, candidatePath, analysisConfig
        );
        if (analysis.executable()) {
            return new CandidateExecutionSummary(true, "", "");
        }

        String failedEdge = "";
        if (analysis.failedEdgeIndex() >= 0 && analysis.failedEdgeIndex() + 1 < candidatePath.size()) {
            failedEdge = signature(candidatePath.subList(analysis.failedEdgeIndex(), analysis.failedEdgeIndex() + 2));
        }
        return new CandidateExecutionSummary(false, analysis.message(), failedEdge);
    }

    private Map<String, Object> alternativePayload(LevelSurfaceWorldView world,
                                                   SurfacePlannerDiagnostics.PlannerTraceSelection candidate,
                                                   SurfacePathFollowerConfig analysisConfig) {
        Map<String, Object> payload = new LinkedHashMap<>();
        CandidateExecutionSummary candidateExecution = analyzeCandidatePath(
                world, candidate.trace().path(), analysisConfig
        );
        payload.put("startSide", candidate.startSide().getName());
        payload.put("goalSide", candidate.goalSide().getName());
        payload.put("goalTouched", candidate.goalTouched());
        payload.put("closestDistanceToGoal", candidate.closestDistanceToGoal());
        payload.put("expansionCount", candidate.expansionCount());
        payload.put("acceptedNeighborCount", candidate.acceptedNeighborCount());
        payload.put("pathSignature", candidate.trace().path() == null ? "" : signature(candidate.trace().path()));
        payload.put("pathExecutable", candidateExecution.executable());
        payload.put("pathExecutionMessage", candidateExecution.message());
        payload.put("pathFailedEdge", candidateExecution.failedEdge());
        payload.put("attemptCount", candidate.trace().attempts().size());
        return payload;
    }

    private Map<String, Object> plannerExpansionPayload(SurfacePlannerDiagnostics.TraceExpansion expansion) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("attempt", expansion.attempt());
        payload.put("node", nodeSignature(expansion.node()));
        payload.put("gScore", expansion.gScore());
        payload.put("neighbors", expansion.neighbors().stream().map(neighbor -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("source", neighbor.source());
            item.put("node", nodeSignature(neighbor.node()));
            item.put("cost", neighbor.cost());
            item.put("detail", neighbor.detail());
            return item;
        }).toList());
        payload.put("rejectedNeighbors", expansion.rejectedNeighbors().stream().map(rejected -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("source", rejected.source());
            item.put("node", nodeSignature(rejected.node()));
            item.put("reason", rejected.reason());
            return item;
        }).toList());
        return payload;
    }

    private Map<String, Object> plannerAttemptPayload(SurfacePlannerDiagnostics.TraceAttempt attempt) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("attempt", attempt.attempt());
        payload.put("candidatePath", attempt.candidatePath() == null
                ? List.of()
                : attempt.candidatePath().stream().map(this::nodeSignature).toList());
        payload.put("candidatePathSignature", attempt.candidatePath() == null
                ? ""
                : signature(attempt.candidatePath()));
        payload.put("failureReason", attempt.failureReason());
        payload.put("failureNodes", attempt.failureNodes().stream().map(this::nodeSignature).toList());
        payload.put("searchNanos", attempt.searchNanos());
        payload.put("totalNanos", attempt.totalNanos());
        return payload;
    }

    private String signature(List<SurfacePathNode> path) {
        return signature(path, " -> ");
    }

    private String signature(List<SurfacePathNode> path, String delimiter) {
        return path.stream()
                .map(this::nodeSignature)
                .reduce((left, right) -> left + delimiter + right)
                .orElse("");
    }

    private String nodeSignature(SurfacePathNode node) {
        return "(" + node.pos().getX() + "," + node.pos().getY() + "," + node.pos().getZ() + "):"
                + node.side().getName() + "#" + node.region();
    }

    private long productionRuntimeNanos(ResolvedPath path, long followNanos) {
        return path.executionAwarePlanningNanos()
                + path.directAStarNanos()
                + path.plannerFallbackNanos()
                + followNanos;
    }

    private record ResolvedPath(List<SurfacePathNode> path,
                                TopLevelExecutionPathSource source,
                                TopLevelExecutionDiagnostics.PlannerDecisionSummary plannerDecision,
                                 TopLevelExecutionDiagnostics.PlannerTraceSummary plannerTrace,
                                 long executionAwarePlanningNanos,
                                 long plannerTraceNanos,
                                 long directAStarNanos,
                                long plannerFallbackNanos,
                                ExecutionAwareSurfacePathPlanner.PlannerTimingSnapshot plannerTiming) {
    }

    private record PrimaryPlannerResult(List<SurfacePathNode> path,
                                        ExecutionAwareSurfacePathPlanner.PlannerTimingSnapshot timing) {
        private PrimaryPlannerResult {
            path = path == null ? List.of() : List.copyOf(path);
        }
    }

    private record CandidateExecutionSummary(boolean executable, String message, String failedEdge) {
    }

    private record PathProbe(TopLevelExecutionPathSource source,
                             boolean available,
                             String signature,
                             int nodeCount,
                             boolean executable,
                             String message,
                             int failedEdgeIndex,
                             String failedEdge) {
    }
}
