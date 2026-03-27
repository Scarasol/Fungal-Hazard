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

import java.util.List;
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
                return finish(profile, speedProfile, scenario, startNanos, TopLevelExecutionObservationStatus.FAILED, 0, 0, 0, 0.0D, 0, 0, 0, 0, "missing path", diagnostics);
            }

            SurfacePathFollower follower = new SurfacePathFollower(
                    followerConfig.withStepDistancePerTick(speedProfile.stepDistancePerTick())
            );
            SurfacePathFollowerResult result = follower.follow(new LevelSurfaceWorldView(level), body, resolvedPath.path());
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
        return new TopLevelExecutionObservation(
                implementationId,
                profile.name(),
                bodyProfile,
                speedProfile.name(),
                speedProfile.stepDistancePerTick(),
                scenario.name(),
                status,
                status == TopLevelExecutionObservationStatus.PASSED,
                true,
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

    private ResolvedPath resolvePath(TopLevelGameTestMaterializer.Placement placement) {
        if (!placement.explicitPath().isEmpty()) {
            return new ResolvedPath(placement.explicitPath(), TopLevelExecutionPathSource.EXPLICIT);
        }

        LevelSurfaceWorldView world = new LevelSurfaceWorldView(level);
        if (implementationId == TopLevelImplementationId.OUR_V2) {
            ExecutionAwareSurfacePathPlanner executionAwarePlanner = new ExecutionAwareSurfacePathPlanner(
                    world,
                    body,
                    new com.scarasol.fungalhazard.entity.ai.surface.execution.LocalTransitionResolver(),
                    new com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceEdgeValidator()
            );
            List<SurfacePathNode> executionAware = executionAwarePlanner.findBestPath(placement.startPos(), placement.goalPos());
            if (executionAware != null && !executionAware.isEmpty()) {
                return new ResolvedPath(executionAware, TopLevelExecutionPathSource.EXECUTION_AWARE);
            }
        }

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

    private record ResolvedPath(List<SurfacePathNode> path, TopLevelExecutionPathSource source) {
    }
}
