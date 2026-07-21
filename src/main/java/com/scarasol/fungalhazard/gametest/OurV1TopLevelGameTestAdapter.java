package com.scarasol.fungalhazard.gametest;

import com.scarasol.fungalhazard.entity.ai.surface.LevelSurfaceWorldView;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceAStarPathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathPlanner;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollower;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerConfig;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerResult;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionAdapter;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionDiagnosticSupport;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionDiagnostics;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionObservation;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionObservationStatus;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionPathSource;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionProfile;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionReferenceAnswers;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionScenario;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionSpeedProfile;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionTier;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelImplementationId;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.Map;

final class OurV1TopLevelGameTestAdapter implements TopLevelExecutionAdapter {

    private final ServerLevel level;
    private final BlockPos origin;
    private final String bodyProfile;
    private final SurfaceTraversalBody body;
    private final SurfacePathFinder pathFinder = new SurfaceAStarPathFinder();
    private final Map<String, TopLevelGameTestFixture> fixtures = TopLevelGameTestFixtureCatalog.createV1Fixtures();

    OurV1TopLevelGameTestAdapter(ServerLevel level, BlockPos origin, String bodyProfile, SurfaceTraversalBody body) {
        this.level = level;
        this.origin = origin;
        this.bodyProfile = bodyProfile;
        this.body = body;
    }

    @Override
    public TopLevelImplementationId implementationId() {
        return TopLevelImplementationId.OUR_V1;
    }

    @Override
    public TopLevelExecutionObservation observe(TopLevelExecutionProfile profile,
                                               String ignoredBodyProfile,
                                               TopLevelExecutionSpeedProfile speedProfile,
                                               TopLevelExecutionScenario scenario) {
        TopLevelGameTestFixture fixture = fixtures.get(scenario.name());
        if (fixture == null) {
            return TopLevelExecutionObservation.pending(
                    implementationId(),
                    profile.name(),
                    bodyProfile,
                    speedProfile.name(),
                    speedProfile.stepDistancePerTick(),
                    scenario.name()
            );
        }

        long startNanos = System.nanoTime();
        try (TopLevelGameTestMaterializer.Placement placement = TopLevelGameTestMaterializer.place(level, origin, fixture)) {
            ResolvedPath resolvedPath = resolvePath(placement);
            TopLevelExecutionDiagnostics diagnostics = TopLevelExecutionDiagnosticSupport.diagnostics(
                    new LevelSurfaceWorldView(level),
                    body,
                    resolvedPath.source(),
                    resolvedPath.path(),
                    placement.referencePath()
            );
            if (resolvedPath.path() == null || resolvedPath.path().isEmpty()) {
                return failed(profile, speedProfile, scenario, startNanos, "missing path", diagnostics);
            }

            SurfacePathFollower follower = new SurfacePathFollower(
                    SurfacePathFollowerConfig.v1Default().withStepDistancePerTick(speedProfile.stepDistancePerTick())
            );
            SurfacePathFollowerResult result = follower.follow(new LevelSurfaceWorldView(level), body, resolvedPath.path());
            long runtime = System.nanoTime() - startNanos;
            boolean success = result.success();
            TopLevelExecutionObservationStatus status = success ? TopLevelExecutionObservationStatus.PASSED : TopLevelExecutionObservationStatus.FAILED;
            return new TopLevelExecutionObservation(
                    implementationId(),
                    profile.name(),
                    bodyProfile,
                    speedProfile.name(),
                    speedProfile.stepDistancePerTick(),
                    scenario.name(),
                    status,
                    success,
                    isCorrect(profile, scenario.name(), status),
                    true,
                    runtime,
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

    private ResolvedPath resolvePath(TopLevelGameTestMaterializer.Placement placement) {
        if (!placement.explicitPath().isEmpty()) {
            return new ResolvedPath(placement.explicitPath(), TopLevelExecutionPathSource.EXPLICIT);
        }

        LevelSurfaceWorldView world = new LevelSurfaceWorldView(level);
        List<SurfacePathNode> direct = pathFinder.findPath(
                world,
                placement.startPos(),
                placement.startSide(),
                placement.goalPos(),
                placement.goalSide()
        );
        if (direct != null && !direct.isEmpty()) {
            return new ResolvedPath(direct, TopLevelExecutionPathSource.ASTAR_DIRECT);
        }

        BlockPos resolvedStart = SurfacePathPlanner.resolveAnchor(world, placement.startPos());
        BlockPos resolvedGoal = SurfacePathPlanner.resolveAnchor(world, placement.goalPos());
        if (resolvedStart == null || resolvedGoal == null) {
            return new ResolvedPath(null, TopLevelExecutionPathSource.MISSING);
        }

        SurfacePathPlanner.PlannedSurfacePath planned = SurfacePathPlanner.findBestPath(pathFinder, world, resolvedStart, resolvedGoal);
        return planned == null
                ? new ResolvedPath(null, TopLevelExecutionPathSource.MISSING)
                : new ResolvedPath(planned.nodes(), TopLevelExecutionPathSource.PLANNER_FALLBACK);
    }

    private TopLevelExecutionObservation failed(TopLevelExecutionProfile profile,
                                                TopLevelExecutionSpeedProfile speedProfile,
                                                TopLevelExecutionScenario scenario,
                                                long startNanos,
                                                String message,
                                                TopLevelExecutionDiagnostics diagnostics) {
        TopLevelExecutionObservationStatus status = TopLevelExecutionObservationStatus.FAILED;
        return new TopLevelExecutionObservation(
                implementationId(),
                profile.name(),
                bodyProfile,
                speedProfile.name(),
                speedProfile.stepDistancePerTick(),
                scenario.name(),
                status,
                false,
                isCorrect(profile, scenario.name(), status),
                true,
                System.nanoTime() - startNanos,
                0,
                0,
                0,
                0.0D,
                0,
                0,
                0,
                0,
                message,
                diagnostics
        );
    }

    private record ResolvedPath(List<SurfacePathNode> path, TopLevelExecutionPathSource source) {
    }

    private boolean isCorrect(TopLevelExecutionProfile profile,
                              String scenarioName,
                              TopLevelExecutionObservationStatus status) {
        if (profile.tier() != TopLevelExecutionTier.V1_FOUNDATION) {
            return status == TopLevelExecutionObservationStatus.PASSED;
        }
        TopLevelExecutionObservationStatus expected = TopLevelExecutionReferenceAnswers.expectedV1Foundation(bodyProfile, scenarioName)
                == TopLevelExecutionReferenceAnswers.ExpectedStatus.PASSED
                ? TopLevelExecutionObservationStatus.PASSED
                : TopLevelExecutionObservationStatus.FAILED;
        return status == expected;
    }
}
