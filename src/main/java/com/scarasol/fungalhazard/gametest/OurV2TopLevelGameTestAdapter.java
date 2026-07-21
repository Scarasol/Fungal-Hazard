package com.scarasol.fungalhazard.gametest;

import com.scarasol.fungalhazard.entity.ai.surface.LevelSurfaceWorldView;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceAStarPathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathPlanner;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollower;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerConfig;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerResult;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerStatus;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;
import com.scarasol.fungalhazard.entity.ai.surface.execution.ExecutionAwareSurfacePathPlanner;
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
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.Map;

final class OurV2TopLevelGameTestAdapter implements TopLevelExecutionAdapter {

    private final ServerLevel level;
    private final BlockPos origin;
    private final String bodyProfile;
    private final SurfaceTraversalBody body;
    private final SurfacePathFinder pathFinder = new SurfaceAStarPathFinder();
    private final Map<String, TopLevelGameTestFixture> fixtures = TopLevelGameTestFixtureCatalog.createV2Fixtures();

    OurV2TopLevelGameTestAdapter(ServerLevel level, BlockPos origin, String bodyProfile, SurfaceTraversalBody body) {
        this.level = level;
        this.origin = origin;
        this.bodyProfile = bodyProfile;
        this.body = body;
    }

    @Override
    public TopLevelImplementationId implementationId() {
        return TopLevelImplementationId.OUR_V2;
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
                    SurfacePathFollowerConfig.v2Default().withStepDistancePerTick(speedProfile.stepDistancePerTick())
            );
            SurfacePathFollowerResult result = runScenario(follower, placement, resolvedPath.path(), scenario.name());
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

    private SurfacePathFollowerResult runScenario(SurfacePathFollower follower,
                                                  TopLevelGameTestMaterializer.Placement placement,
                                                  List<SurfacePathNode> path,
                                                  String scenarioName) {
        LevelSurfaceWorldView world = new LevelSurfaceWorldView(level);
        follower.begin(world, body, path);
        return switch (scenarioName) {
            case "top_world_change_invalidation" -> runWorldChangeInvalidation(follower, placement);
            case "top_recovery_after_stall" -> runRecoveryAfterStall(follower);
            case "top_v2_recovery_suffix_rejoin" -> runInvalidateOnTicks(follower, new int[]{2}, "suffix rejoin probe");
            case "top_v2_recovery_anchor_rejoin" -> runInvalidateOnTicks(follower, new int[]{6}, "anchor rejoin probe");
            case "top_v2_recovery_double_invalidation" -> runInvalidateOnTicks(follower, new int[]{1, 4}, "double invalidation probe");
            case "top_v2_auto_world_change_short_detour_replan" -> runAutoWorldChangeShortDetourReplan(follower, placement);
            case "top_v2_auto_world_change_requires_replan" -> runAutoWorldChangeWithDetour(follower, placement, true);
            case "top_v2_auto_world_change_no_solution" -> runAutoWorldChangeWithDetour(follower, placement, false);
            case "top_v2_auto_world_change_false_alarm_guard" -> runAutoWorldChangeFalseAlarm(follower, placement);
            case "top_v2_world_change_requires_replan" -> runWorldChangeWithDetour(follower, placement, true);
            case "top_v2_world_change_no_solution_after_change" -> runWorldChangeWithDetour(follower, placement, false);
            default -> runUntilDone(follower);
        };
    }

    private SurfacePathFollowerResult runWorldChangeInvalidation(SurfacePathFollower follower,
                                                                 TopLevelGameTestMaterializer.Placement placement) {
        int ticks = 0;
        boolean mutated = false;
        while (follower.snapshot().status() == SurfacePathFollowerStatus.RUNNING) {
            if (!mutated && ticks == 2) {
                level.setBlock(placement.startPos().below(), Blocks.AIR.defaultBlockState(), 3);
                follower.invalidateActivePlan("world support changed behind the follower");
                mutated = true;
            }
            follower.tick();
            ticks++;
        }
        return follower.result();
    }

    private SurfacePathFollowerResult runWorldChangeWithDetour(SurfacePathFollower follower,
                                                               TopLevelGameTestMaterializer.Placement placement,
                                                               boolean detourShouldRemain) {
        int ticks = 0;
        boolean mutated = false;
        BlockPos brokenPrimary = placement.startPos().offset(2, -1, 0);
        BlockPos brokenDetour = placement.startPos().offset(2, -1, 1);
        while (follower.snapshot().status() == SurfacePathFollowerStatus.RUNNING) {
            if (!mutated && ticks == 2) {
                level.setBlock(brokenPrimary, Blocks.AIR.defaultBlockState(), 3);
                if (!detourShouldRemain) {
                    level.setBlock(brokenDetour, Blocks.AIR.defaultBlockState(), 3);
                }
                follower.invalidateActivePlan(detourShouldRemain
                        ? "world change requires detour replanning"
                        : "world change removed the only route");
                mutated = true;
            }
            follower.tick();
            ticks++;
        }
        return follower.result();
    }

    private SurfacePathFollowerResult runAutoWorldChangeShortDetourReplan(SurfacePathFollower follower,
                                                                          TopLevelGameTestMaterializer.Placement placement) {
        int ticks = 0;
        boolean mutated = false;
        BlockPos brokenPrimary = placement.startPos().offset(2, -1, 0);
        while (follower.snapshot().status() == SurfacePathFollowerStatus.RUNNING) {
            if (!mutated && ticks == 2) {
                level.setBlock(brokenPrimary, Blocks.AIR.defaultBlockState(), 3);
                mutated = true;
            }
            follower.tick();
            ticks++;
        }
        return follower.result();
    }

    private SurfacePathFollowerResult runAutoWorldChangeWithDetour(SurfacePathFollower follower,
                                                                   TopLevelGameTestMaterializer.Placement placement,
                                                                   boolean detourShouldRemain) {
        int ticks = 0;
        boolean mutated = false;
        BlockPos brokenPrimary = placement.startPos().offset(2, -1, 0);
        BlockPos brokenDetour = placement.startPos().offset(2, -1, 1);
        while (follower.snapshot().status() == SurfacePathFollowerStatus.RUNNING) {
            if (!mutated && ticks == 2) {
                level.setBlock(brokenPrimary, Blocks.AIR.defaultBlockState(), 3);
                if (!detourShouldRemain) {
                    level.setBlock(brokenDetour, Blocks.AIR.defaultBlockState(), 3);
                }
                mutated = true;
            }
            follower.tick();
            ticks++;
        }
        return follower.result();
    }

    private SurfacePathFollowerResult runAutoWorldChangeFalseAlarm(SurfacePathFollower follower,
                                                                   TopLevelGameTestMaterializer.Placement placement) {
        int ticks = 0;
        boolean mutated = false;
        BlockPos remoteChange = placement.startPos().offset(2, -1, 3);
        while (follower.snapshot().status() == SurfacePathFollowerStatus.RUNNING) {
            if (!mutated && ticks == 2) {
                level.setBlock(remoteChange, Blocks.AIR.defaultBlockState(), 3);
                mutated = true;
            }
            follower.tick();
            ticks++;
        }
        return follower.result();
    }

    private SurfacePathFollowerResult runRecoveryAfterStall(SurfacePathFollower follower) {
        int ticks = 0;
        boolean invalidated = false;
        while (follower.snapshot().status() == SurfacePathFollowerStatus.RUNNING) {
            if (!invalidated && ticks == 1) {
                follower.invalidateActivePlan("forced recovery probe");
                invalidated = true;
            }
            follower.tick();
            ticks++;
        }
        return follower.result();
    }

    private SurfacePathFollowerResult runInvalidateOnTicks(SurfacePathFollower follower,
                                                           int[] invalidationTicks,
                                                           String reason) {
        int ticks = 0;
        int invalidationIndex = 0;
        while (follower.snapshot().status() == SurfacePathFollowerStatus.RUNNING) {
            if (invalidationIndex < invalidationTicks.length && ticks == invalidationTicks[invalidationIndex]) {
                follower.invalidateActivePlan(reason + " #" + (invalidationIndex + 1));
                invalidationIndex++;
            }
            follower.tick();
            ticks++;
        }
        return follower.result();
    }

    private SurfacePathFollowerResult runUntilDone(SurfacePathFollower follower) {
        while (follower.snapshot().status() == SurfacePathFollowerStatus.RUNNING) {
            follower.tick();
        }
        return follower.result();
    }


    private ResolvedPath resolvePath(TopLevelGameTestMaterializer.Placement placement) {
        if (!placement.explicitPath().isEmpty()) {
            return new ResolvedPath(placement.explicitPath(), TopLevelExecutionPathSource.EXPLICIT);
        }

        LevelSurfaceWorldView world = new LevelSurfaceWorldView(level);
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

        List<SurfacePathNode> direct = pathFinder.findPath(
                world,
                placement.startPos(),
                placement.startSide(),
                placement.goalPos(),
                placement.goalSide()
        );
        if (direct != null && !direct.isEmpty()
                && (!requiresStrictBodyAwareFallback() || executionAwarePlanner.acceptsCandidatePath(direct))) {
            return new ResolvedPath(direct, TopLevelExecutionPathSource.ASTAR_DIRECT);
        }

        BlockPos resolvedStart = SurfacePathPlanner.resolveAnchor(world, placement.startPos());
        BlockPos resolvedGoal = SurfacePathPlanner.resolveAnchor(world, placement.goalPos());
        if (resolvedStart == null || resolvedGoal == null) {
            return new ResolvedPath(null, TopLevelExecutionPathSource.MISSING);
        }

        SurfacePathPlanner.PlannedSurfacePath planned = SurfacePathPlanner.findBestPath(pathFinder, world, resolvedStart, resolvedGoal);
        return planned == null
                || (requiresStrictBodyAwareFallback() && !executionAwarePlanner.acceptsCandidatePath(planned.nodes()))
                ? new ResolvedPath(null, TopLevelExecutionPathSource.MISSING)
                : new ResolvedPath(planned.nodes(), TopLevelExecutionPathSource.PLANNER_FALLBACK);
    }

    private boolean requiresStrictBodyAwareFallback() {
        return body.width() > 2.0D;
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

    private boolean isCorrect(TopLevelExecutionProfile profile,
                              String scenarioName,
                              TopLevelExecutionObservationStatus status) {
        TopLevelExecutionReferenceAnswers.ExpectedStatus expected = profile.tier() == TopLevelExecutionTier.V1_FOUNDATION
                ? TopLevelExecutionReferenceAnswers.expectedV1Foundation(bodyProfile, scenarioName)
                : TopLevelExecutionReferenceAnswers.expectedV2Enhanced(bodyProfile, scenarioName);
        TopLevelExecutionObservationStatus expectedStatus = expected == TopLevelExecutionReferenceAnswers.ExpectedStatus.PASSED
                ? TopLevelExecutionObservationStatus.PASSED
                : TopLevelExecutionObservationStatus.FAILED;
        return status == expectedStatus;
    }

    private record ResolvedPath(List<SurfacePathNode> path, TopLevelExecutionPathSource source) {
    }
}
