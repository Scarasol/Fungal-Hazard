package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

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

import java.util.List;
import java.util.Map;

public final class OurV2TopLevelExecutionAdapter implements TopLevelExecutionAdapter {

    private final String bodyProfile;
    private final SurfaceTraversalBody body;
    private final SurfacePathFinder pathFinder = new SurfaceAStarPathFinder();
    private final Map<String, TopLevelExecutionFixture> fixtures = TopLevelExecutionFixtureFactory.createAll();

    public OurV2TopLevelExecutionAdapter(String bodyProfile, SurfaceTraversalBody body) {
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
        TopLevelExecutionFixture fixture = fixtures.get(scenario.name());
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
                SurfacePathFollowerConfig.v2Default().withStepDistancePerTick(speedProfile.stepDistancePerTick())
        );
        SurfacePathFollowerResult result = runScenario(follower, fixture, resolvedPath.path(), scenario.name());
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

    private SurfacePathFollowerResult runScenario(SurfacePathFollower follower,
                                                  TopLevelExecutionFixture fixture,
                                                  List<SurfacePathNode> path,
                                                  String scenarioName) {
        follower.begin(fixture.world(), body, path);
        return switch (scenarioName) {
            case "top_world_change_invalidation" -> runWorldChangeInvalidation(follower, fixture);
            case "top_recovery_after_stall" -> runRecoveryAfterStall(follower);
            case "top_v2_recovery_suffix_rejoin" -> runInvalidateOnTicks(follower, new int[]{2}, "suffix rejoin probe");
            case "top_v2_recovery_anchor_rejoin" -> runInvalidateOnTicks(follower, new int[]{6}, "anchor rejoin probe");
            case "top_v2_recovery_double_invalidation" -> runInvalidateOnTicks(follower, new int[]{1, 4}, "double invalidation probe");
            case "top_v2_auto_world_change_short_detour_replan" -> runAutoWorldChangeShortDetourReplan(follower, fixture);
            case "top_v2_auto_world_change_requires_replan" -> runAutoWorldChangeWithDetour(follower, fixture, true);
            case "top_v2_auto_world_change_no_solution" -> runAutoWorldChangeWithDetour(follower, fixture, false);
            case "top_v2_auto_world_change_false_alarm_guard" -> runAutoWorldChangeFalseAlarm(follower, fixture);
            case "top_v2_world_change_requires_replan" -> runWorldChangeWithDetour(follower, fixture, true);
            case "top_v2_world_change_no_solution_after_change" -> runWorldChangeWithDetour(follower, fixture, false);
            default -> runUntilDone(follower);
        };
    }

    private SurfacePathFollowerResult runWorldChangeInvalidation(SurfacePathFollower follower,
                                                                 TopLevelExecutionFixture fixture) {
        int ticks = 0;
        boolean mutated = false;
        MutableGridWorldView world = fixture.world() instanceof MutableGridWorldView mutable ? mutable : null;
        while (follower.snapshot().status() == SurfacePathFollowerStatus.RUNNING) {
            if (!mutated && ticks == 2) {
                if (world != null) {
                    world.clear(new BlockPos(0, 0, 0));
                }
                follower.invalidateActivePlan("world support changed behind the follower");
                mutated = true;
            }
            follower.tick();
            ticks++;
        }
        return follower.result();
    }

    private SurfacePathFollowerResult runWorldChangeWithDetour(SurfacePathFollower follower,
                                                               TopLevelExecutionFixture fixture,
                                                               boolean detourShouldRemain) {
        int ticks = 0;
        boolean mutated = false;
        MutableGridWorldView world = fixture.world() instanceof MutableGridWorldView mutable ? mutable : null;
        while (follower.snapshot().status() == SurfacePathFollowerStatus.RUNNING) {
            if (!mutated && ticks == 2) {
                if (world != null) {
                    world.clear(new BlockPos(3, 0, 0));
                    if (!detourShouldRemain) {
                        world.clear(new BlockPos(3, 0, 1));
                    }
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
                                                                          TopLevelExecutionFixture fixture) {
        int ticks = 0;
        boolean mutated = false;
        MutableGridWorldView world = fixture.world() instanceof MutableGridWorldView mutable ? mutable : null;
        while (follower.snapshot().status() == SurfacePathFollowerStatus.RUNNING) {
            if (!mutated && ticks == 2 && world != null) {
                world.clear(new BlockPos(3, 0, 1));
                mutated = true;
            }
            follower.tick();
            ticks++;
        }
        return follower.result();
    }

    private SurfacePathFollowerResult runAutoWorldChangeWithDetour(SurfacePathFollower follower,
                                                                   TopLevelExecutionFixture fixture,
                                                                   boolean detourShouldRemain) {
        int ticks = 0;
        boolean mutated = false;
        MutableGridWorldView world = fixture.world() instanceof MutableGridWorldView mutable ? mutable : null;
        while (follower.snapshot().status() == SurfacePathFollowerStatus.RUNNING) {
            if (!mutated && ticks == 2 && world != null) {
                world.clear(new BlockPos(3, 0, 0));
                if (!detourShouldRemain) {
                    world.clear(new BlockPos(3, 0, 1));
                }
                mutated = true;
            }
            follower.tick();
            ticks++;
        }
        return follower.result();
    }

    private SurfacePathFollowerResult runAutoWorldChangeFalseAlarm(SurfacePathFollower follower,
                                                                   TopLevelExecutionFixture fixture) {
        int ticks = 0;
        boolean mutated = false;
        MutableGridWorldView world = fixture.world() instanceof MutableGridWorldView mutable ? mutable : null;
        while (follower.snapshot().status() == SurfacePathFollowerStatus.RUNNING) {
            if (!mutated && ticks == 2 && world != null) {
                world.clear(new BlockPos(3, 0, 3));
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

    private ResolvedPath resolvePath(TopLevelExecutionFixture fixture) {
        if (fixture.usesExplicitPath()) {
            return new ResolvedPath(fixture.explicitPath(), TopLevelExecutionPathSource.EXPLICIT);
        }

        ExecutionAwareSurfacePathPlanner executionAwarePlanner = new ExecutionAwareSurfacePathPlanner(
                fixture.world(),
                body,
                new com.scarasol.fungalhazard.entity.ai.surface.execution.LocalTransitionResolver(),
                new com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceEdgeValidator()
        );
        List<SurfacePathNode> executionAware = executionAwarePlanner.findBestPath(fixture.startPos(), fixture.goalPos());
        if (executionAware != null && !executionAware.isEmpty()) {
            return new ResolvedPath(executionAware, TopLevelExecutionPathSource.EXECUTION_AWARE);
        }

        List<SurfacePathNode> direct = pathFinder.findPath(
                fixture.world(),
                fixture.startPos(),
                fixture.startSide(),
                fixture.goalPos(),
                fixture.goalSide()
        );
        if (direct != null && !direct.isEmpty()
                && (!requiresStrictBodyAwareFallback() || executionAwarePlanner.acceptsCandidatePath(direct))) {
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
                || (requiresStrictBodyAwareFallback() && !executionAwarePlanner.acceptsCandidatePath(planned.nodes()))
                ? new ResolvedPath(null, TopLevelExecutionPathSource.MISSING)
                : new ResolvedPath(planned.nodes(), TopLevelExecutionPathSource.PLANNER_FALLBACK);
    }

    private boolean requiresStrictBodyAwareFallback() {
        return body.width() > 2.0D;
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
