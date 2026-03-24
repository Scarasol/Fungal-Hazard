package com.scarasol.fungalhazard.entity.ai.surface.benchmark;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathPlanner;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class SurfaceBenchmarkRunner {

    private SurfaceBenchmarkRunner() {
    }

    public static BenchmarkRun benchmark(SurfacePathFinder pathFinder, SurfaceWorldView world, SurfaceSyntheticScenario scenario, int warmupRuns, int measuredRuns) {
        return benchmark(pathFinder, world, scenario.startPos(), scenario.goalPos(), warmupRuns, measuredRuns);
    }

    public static BenchmarkRun benchmark(SurfacePathFinder pathFinder, SurfaceWorldView world, BlockPos startPos, BlockPos goalPos, int warmupRuns, int measuredRuns) {
        for (int i = 0; i < warmupRuns; i++) {
            SurfacePathPlanner.findBestPath(pathFinder, world, startPos, goalPos);
        }

        List<Long> samples = new ArrayList<>(measuredRuns);
        SurfacePathPlanner.PlannedSurfacePath lastPath = null;
        for (int i = 0; i < measuredRuns; i++) {
            long start = System.nanoTime();
            lastPath = SurfacePathPlanner.findBestPath(pathFinder, world, startPos, goalPos);
            samples.add(System.nanoTime() - start);
        }

        long median = samples.stream().sorted().skip(samples.size() / 2).findFirst().orElse(0L);
        double average = samples.stream().mapToLong(Long::longValue).average().orElse(0.0D);
        int pathNodeCount = lastPath == null ? -1 : lastPath.nodes().size();
        return new BenchmarkRun(lastPath != null, pathNodeCount, median, average, lastPath);
    }

    public static BenchmarkSummary summarize(
            String label,
            SurfaceTruthOracle.OracleResult truth,
            BenchmarkRun run
    ) {
        boolean accurate = truth.reachable() == run.reachable();
        double stretch = (!truth.reachable() || !run.reachable() || truth.shortestStepCount() <= 0)
                ? -1.0D
                : (double) run.pathStepCount() / (double) truth.shortestStepCount();
        return new BenchmarkSummary(
                label,
                accurate,
                truth.reachable(),
                run.reachable(),
                truth.shortestNodeCount(),
                truth.shortestStepCount(),
                run.pathNodeCount(),
                run.pathStepCount(),
                run.medianNanos(),
                run.averageNanos(),
                stretch
        );
    }

    public record BenchmarkRun(
            boolean reachable,
            int pathNodeCount,
            long medianNanos,
            double averageNanos,
            @Nullable SurfacePathPlanner.PlannedSurfacePath path
    ) {
        public int pathStepCount() {
            return pathNodeCount > 0 ? pathNodeCount - 1 : -1;
        }
    }

    public record BenchmarkSummary(
            String label,
            boolean accurate,
            boolean truthReachable,
            boolean algorithmReachable,
            int oracleShortestNodeCount,
            int oracleShortestStepCount,
            int pathNodeCount,
            int pathStepCount,
            long medianNanos,
            double averageNanos,
            double stretch
    ) {
    }
}
