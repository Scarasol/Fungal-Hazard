package com.scarasol.fungalhazard.entity.ai.surface;

import com.scarasol.fungalhazard.entity.ai.surface.benchmark.SurfaceBenchmarkRunner;
import com.scarasol.fungalhazard.entity.ai.surface.benchmark.SurfaceBenchmarkReportWriter;
import com.scarasol.fungalhazard.entity.ai.surface.benchmark.SurfaceBenchmarkStats;
import com.scarasol.fungalhazard.entity.ai.surface.benchmark.SurfaceSyntheticScenario;
import com.scarasol.fungalhazard.entity.ai.surface.benchmark.SurfaceSyntheticScenarioFactory;
import com.scarasol.fungalhazard.entity.ai.surface.benchmark.SurfaceTruthOracle;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SurfaceSyntheticBenchmarkTest {

    private final SurfacePathFinder candidate = new SurfaceAStarPathFinder();

    @Test
    void generatedSuiteReportsReachabilityAccuracyAndCostStats() {
        long seed = 20260324L;
        List<SurfaceSyntheticScenario> scenarios = SurfaceSyntheticScenarioFactory.generateSuite(seed, 128);

        int truthReachable = 0;
        List<SurfaceBenchmarkStats.Observation> oursObservations = new ArrayList<>();

        for (SurfaceSyntheticScenario scenario : scenarios) {
            SurfaceTruthOracle.OracleResult truth = SurfaceTruthOracle.solve(scenario.world(), scenario.startPos(), scenario.goalPos());
            if (truth.reachable()) {
                truthReachable++;
            }

            SurfaceBenchmarkRunner.BenchmarkRun oursRun = SurfaceBenchmarkRunner.benchmark(candidate, scenario.world(), scenario, 1, 2);

            SurfaceBenchmarkRunner.BenchmarkSummary ours = SurfaceBenchmarkRunner.summarize("ours", truth, oursRun);
            oursObservations.add(SurfaceBenchmarkStats.Observation.from(scenario.name(), scenario.category(), ours));
        }

        SurfaceBenchmarkStats.Summary oursSummary = SurfaceBenchmarkStats.summarize("ours", oursObservations);
        Path reportPath = SurfaceBenchmarkReportWriter.writeReport(
                Path.of("logs"),
                "surface-synthetic-benchmark",
                seed,
                scenarios.size(),
                List.of(oursSummary)
        );

        System.out.println("Synthetic benchmark scenarios: " + scenarios.size());
        System.out.println("Oracle reachable scenarios: " + truthReachable);
        System.out.println(SurfaceBenchmarkStats.formatSummary(oursSummary));
        System.out.println(SurfaceBenchmarkStats.formatCategoryBreakdown(oursSummary));
        System.out.println(SurfaceBenchmarkStats.formatObservations("ours mismatches", oursSummary.mismatches()));
        System.out.println("Synthetic benchmark report: " + reportPath);

        assertTrue(oursSummary.accuracy() >= 0.98D, () -> "Candidate reachability accuracy too low: " + oursSummary.accuracy());
        assertTrue(oursSummary.averageStretch() <= 1.15D, () -> "Candidate path stretch too high: " + oursSummary.averageStretch());
    }
}
