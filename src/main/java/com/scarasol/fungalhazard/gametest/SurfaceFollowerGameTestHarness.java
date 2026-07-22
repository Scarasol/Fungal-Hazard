package com.scarasol.fungalhazard.gametest;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollower;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerConfig;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerResult;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerSnapshot;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerStatus;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongSupplier;

/** GameTest-side driver that observes production follower APIs without feeding data back into them. */
final class SurfaceFollowerGameTestHarness {

    private SurfaceFollowerGameTestHarness() {
    }

    static Run run(SurfacePathFollower follower,
                   SurfaceWorldView world,
                   SurfaceTraversalBody body,
                   List<SurfacePathNode> path,
                   @Nullable TickObserver observer) {
        return run(follower, world, body, path, observer, System::nanoTime);
    }

    static Run run(SurfacePathFollower follower,
                   SurfaceWorldView world,
                   SurfaceTraversalBody body,
                   List<SurfacePathNode> path,
                   @Nullable TickObserver observer,
                   LongSupplier nanoTime) {
        List<SurfaceExecutionTickTrace> ticks = new ArrayList<>();
        long productionNanos = measure(nanoTime, () -> follower.begin(world, body, path));
        SurfacePathFollowerSnapshot initialSnapshot = follower.snapshot();
        SurfacePathFollowerResult initialResult = follower.result();
        if (observer != null) {
            ticks.add(captureTick(
                    initialSnapshot,
                    initialResult,
                    "begin",
                    observer.observe(null, null, initialSnapshot, initialResult)
            ));
        }

        while (follower.snapshot().status() == SurfacePathFollowerStatus.RUNNING) {
            SurfacePathFollowerSnapshot beforeSnapshot = follower.snapshot();
            SurfacePathFollowerResult beforeResult = follower.result();
            productionNanos += measure(nanoTime, follower::tick);
            SurfacePathFollowerSnapshot afterSnapshot = follower.snapshot();
            SurfacePathFollowerResult afterResult = follower.result();
            if (observer != null) {
                String phase = afterSnapshot.status() == SurfacePathFollowerStatus.SUCCEEDED
                        ? "succeed"
                        : afterSnapshot.status() == SurfacePathFollowerStatus.FAILED ? "fail" : "tick";
                ticks.add(captureTick(
                        afterSnapshot,
                        afterResult,
                        phase,
                        observer.observe(beforeSnapshot, beforeResult, afterSnapshot, afterResult)
                ));
            }
        }

        return new Run(follower.result(), follower.snapshot(), ticks, productionNanos);
    }

    static Analysis analyze(SurfaceWorldView world,
                            SurfaceTraversalBody body,
                            List<SurfacePathNode> path,
                            SurfacePathFollowerConfig config) {
        if (path == null || path.isEmpty()) {
            return new Analysis(false, -1, "missing path");
        }

        AtomicReference<FailureObservation> firstFailure = new AtomicReference<>();
        Run run = run(
                new SurfacePathFollower(analysisConfig(config)),
                world,
                body,
                path,
                (before, beforeResult, after, afterResult) -> {
                    if (beforeResult != null && afterResult.recoveryCount() > beforeResult.recoveryCount()) {
                        firstFailure.compareAndSet(null, new FailureObservation(
                                before == null ? after.edgeIndex() : before.edgeIndex(),
                                afterResult.message()
                        ));
                    }
                    if (after.status() == SurfacePathFollowerStatus.FAILED) {
                        firstFailure.compareAndSet(null, new FailureObservation(
                                after.edgeIndex(),
                                afterResult.message()
                        ));
                    }
                    return Map.of();
                }
        );

        boolean executable = run.result().success()
                && run.result().recoveryCount() == 0
                && run.result().replanCount() == 0;
        if (executable) {
            return new Analysis(true, -1, "");
        }

        FailureObservation failure = firstFailure.get();
        int failedEdgeIndex = failure == null
                ? failedEdgeIndex(path, run.finalSnapshot(), run.result().message())
                : clampEdgeIndex(path, failure.edgeIndex());
        String message = failure == null || failure.message().isBlank()
                ? run.result().message()
                : failure.message();
        return new Analysis(false, failedEdgeIndex, message);
    }

    private static SurfacePathFollowerConfig analysisConfig(SurfacePathFollowerConfig config) {
        return new SurfacePathFollowerConfig(
                config.stepDistancePerTick(),
                config.waypointReachDistance(),
                config.stallTimeoutTicks(),
                config.maxTicks(),
                config.minimumProgressPerTick(),
                1,
                false,
                false
        );
    }

    private static int failedEdgeIndex(List<SurfacePathNode> path,
                                       SurfacePathFollowerSnapshot snapshot,
                                       String message) {
        if (path.size() < 2 || message.startsWith("start node") || message.equals("path is empty")) {
            return -1;
        }
        return clampEdgeIndex(path, snapshot.edgeIndex());
    }

    private static int clampEdgeIndex(List<SurfacePathNode> path, int edgeIndex) {
        if (path.size() < 2) {
            return -1;
        }
        return Math.max(0, Math.min(edgeIndex, path.size() - 2));
    }

    private static SurfaceExecutionTickTrace captureTick(SurfacePathFollowerSnapshot snapshot,
                                                          SurfacePathFollowerResult result,
                                                          String phase,
                                                          Map<String, Object> diagnostics) {
        String primarySide = snapshot.attachmentState() == null
                ? ""
                : snapshot.attachmentState().primarySide().getName();
        boolean transitioning = snapshot.attachmentState() != null && snapshot.attachmentState().transitioning();
        return new SurfaceExecutionTickTrace(
                result.tickCount(),
                phase,
                snapshot.status().name(),
                snapshot.edgeIndex(),
                snapshot.waypointIndex(),
                snapshot.currentPosition(),
                snapshot.activeKind() == null ? "" : snapshot.activeKind().name(),
                primarySide,
                transitioning,
                result.recoveryCount(),
                result.replanCount(),
                result.message(),
                diagnostics
        );
    }

    private static long measure(LongSupplier nanoTime, Runnable operation) {
        long start = nanoTime.getAsLong();
        operation.run();
        return nanoTime.getAsLong() - start;
    }

    @FunctionalInterface
    interface TickObserver {
        Map<String, Object> observe(@Nullable SurfacePathFollowerSnapshot before,
                                    @Nullable SurfacePathFollowerResult beforeResult,
                                    SurfacePathFollowerSnapshot after,
                                    SurfacePathFollowerResult afterResult);
    }

    record Run(SurfacePathFollowerResult result,
               SurfacePathFollowerSnapshot finalSnapshot,
               List<SurfaceExecutionTickTrace> tickTrace,
               long productionNanos) {
        Run {
            tickTrace = List.copyOf(tickTrace);
        }
    }

    record Analysis(boolean executable, int failedEdgeIndex, String message) {
    }

    private record FailureObservation(int edgeIndex, String message) {
    }
}
