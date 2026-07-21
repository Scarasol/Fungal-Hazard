package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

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

import java.util.List;
import java.util.Map;

public final class OurV1TopLevelExecutionAdapter implements TopLevelExecutionAdapter {

    private final String bodyProfile;
    private final SurfaceTraversalBody body;
    private final SurfacePathFinder pathFinder = new SurfaceAStarPathFinder();
    private final Map<String, TopLevelExecutionFixture> fixtures = TopLevelExecutionFixtureFactory.createAll();

    public OurV1TopLevelExecutionAdapter(String bodyProfile, SurfaceTraversalBody body) {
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
        TopLevelExecutionFixture fixture = fixtures.get(scenario.name());
        if (fixture == null) {
            return new TopLevelExecutionObservation(
                    implementationId(),
                    profile.name(),
                    bodyProfile,
                    speedProfile.name(),
                    speedProfile.stepDistancePerTick(),
                    scenario.name(),
                    TopLevelExecutionObservationStatus.NOT_IMPLEMENTED,
                    false,
                    false,
                    false,
                    -1L,
                    -1,
                    -1,
                    -1,
                    -1.0D,
                    -1,
                    -1,
                    -1,
                    -1,
                    "scenario fixture not wired for our-v1",
                    TopLevelExecutionDiagnostics.empty()
            );
        }

        long startTime = System.nanoTime();
        ResolvedPath resolvedPath = resolvePath(fixture);
        TopLevelExecutionDiagnostics diagnostics = TopLevelExecutionDiagnosticSupport.diagnostics(
                fixture.world(),
                body,
                resolvedPath.source(),
                resolvedPath.path(),
                fixture.referencePath()
        );
        if (resolvedPath.path() == null || resolvedPath.path().isEmpty()) {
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
                    System.nanoTime() - startTime,
                    0,
                    0,
                    0,
                    0.0D,
                    0,
                    0,
                    0,
                    0,
                    "missing path",
                    diagnostics
            );
        }

        SurfacePathFollower follower = new SurfacePathFollower(
                SurfacePathFollowerConfig.v1Default().withStepDistancePerTick(speedProfile.stepDistancePerTick())
        );
        SurfacePathFollowerResult result = follower.follow(fixture.world(), body, resolvedPath.path());
        long runtime = System.nanoTime() - startTime;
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

    private ResolvedPath resolvePath(TopLevelExecutionFixture fixture) {
        if (fixture.usesExplicitPath()) {
            return new ResolvedPath(fixture.explicitPath(), TopLevelExecutionPathSource.EXPLICIT);
        }

        List<SurfacePathNode> direct = pathFinder.findPath(
                fixture.world(),
                fixture.startPos(),
                fixture.startSide(),
                fixture.goalPos(),
                fixture.goalSide()
        );
        if (direct != null && !direct.isEmpty()) {
            return new ResolvedPath(direct, TopLevelExecutionPathSource.ASTAR_DIRECT);
        }

        BlockPos resolvedStart = SurfacePathPlanner.resolveAnchor(fixture.world(), fixture.startPos());
        BlockPos resolvedGoal = SurfacePathPlanner.resolveAnchor(fixture.world(), fixture.goalPos());
        if (resolvedStart == null || resolvedGoal == null) {
            return new ResolvedPath(null, TopLevelExecutionPathSource.MISSING);
        }

        SurfacePathPlanner.PlannedSurfacePath planned = SurfacePathPlanner.findBestPath(
                pathFinder,
                fixture.world(),
                resolvedStart,
                resolvedGoal
        );
        return planned == null
                ? new ResolvedPath(null, TopLevelExecutionPathSource.MISSING)
                : new ResolvedPath(planned.nodes(), TopLevelExecutionPathSource.PLANNER_FALLBACK);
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
