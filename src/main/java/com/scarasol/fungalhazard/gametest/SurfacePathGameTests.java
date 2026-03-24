package com.scarasol.fungalhazard.gametest;

import com.scarasol.fungalhazard.entity.ai.surface.LevelSurfaceWorldView;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceAStarPathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import com.scarasol.fungalhazard.entity.ai.surface.benchmark.SurfaceBenchmarkRunner;
import com.scarasol.fungalhazard.entity.ai.surface.benchmark.SurfaceBenchmarkReportWriter;
import com.scarasol.fungalhazard.entity.ai.surface.benchmark.SurfaceBenchmarkStats;
import com.scarasol.fungalhazard.entity.ai.surface.benchmark.SurfaceScenarioMaterializer;
import com.scarasol.fungalhazard.entity.ai.surface.benchmark.SurfaceSyntheticScenario;
import com.scarasol.fungalhazard.entity.ai.surface.benchmark.SurfaceSyntheticScenarioFactory;
import com.scarasol.fungalhazard.entity.ai.surface.benchmark.SurfaceTruthOracle;
import com.scarasol.fungalhazard.entity.ai.surface.reference.nyf.NyfSurfacePathFinder;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.nio.file.Path;

@GameTestHolder("fungal_hazard")
@PrefixGameTestTemplate(false)
public final class SurfacePathGameTests {

    private static final String EMPTY_TEMPLATE = "bastion/treasure/big_air_full";
    private static final long SEED = 20260324L;
    private static final int WARMUP_RUNS = 1;
    private static final int MEASURED_RUNS = 2;
    private static final BlockPos ORIGIN = new BlockPos(8, 2, 8);

    private SurfacePathGameTests() {
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_path", timeoutTicks = 200)
    public static void structuredSurfaceScenarios(GameTestHelper helper) {
        runScenarioBatch(
                helper,
                "structured",
                Set.of("floor_wall_ceiling", "long_barrier", "diagonal_blocker", "tree_like", "overhang", "courtyard", "pillar_traverse"),
                18
        );
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_path", timeoutTicks = 200)
    public static void compositeSurfaceScenarios(GameTestHelper helper) {
        runScenarioBatch(helper, "composite", Set.of("composite"), 12);
    }

    private static void runScenarioBatch(GameTestHelper helper, String label, Set<String> allowedCategories, int limit) {
        List<SurfaceSyntheticScenario> scenarios = SurfaceSyntheticScenarioFactory.generateSuite(SEED, 128).stream()
                .filter(scenario -> allowedCategories.contains(scenario.category()))
                .limit(limit)
                .toList();

        if (scenarios.isEmpty()) {
            helper.fail("No scenarios selected for " + label);
            return;
        }

        SurfaceWorldView levelWorld = new LevelSurfaceWorldView(helper.getLevel());
        List<SurfaceBenchmarkStats.Observation> oursObservations = new ArrayList<>();
        List<SurfaceBenchmarkStats.Observation> nyfObservations = new ArrayList<>();

        for (SurfaceSyntheticScenario scenario : scenarios) {
            try (SurfaceScenarioMaterializer.Placement placement = SurfaceScenarioMaterializer.place(helper.getLevel(), helper.absolutePos(ORIGIN), scenario)) {
                SurfaceTruthOracle.OracleResult truth = SurfaceTruthOracle.solve(scenario.world(), scenario.startPos(), scenario.goalPos());

                SurfaceBenchmarkRunner.BenchmarkRun oursRun = SurfaceBenchmarkRunner.benchmark(
                        new SurfaceAStarPathFinder(),
                        levelWorld,
                        placement.startPos(),
                        placement.goalPos(),
                        WARMUP_RUNS,
                        MEASURED_RUNS
                );
                SurfaceBenchmarkRunner.BenchmarkRun nyfRun = SurfaceBenchmarkRunner.benchmark(
                        new NyfSurfacePathFinder(),
                        levelWorld,
                        placement.startPos(),
                        placement.goalPos(),
                        WARMUP_RUNS,
                        MEASURED_RUNS
                );

                SurfaceBenchmarkRunner.BenchmarkSummary ours = SurfaceBenchmarkRunner.summarize("ours", truth, oursRun);
                SurfaceBenchmarkRunner.BenchmarkSummary nyf = SurfaceBenchmarkRunner.summarize("nyf", truth, nyfRun);
                oursObservations.add(SurfaceBenchmarkStats.Observation.from(scenario.name(), scenario.category(), ours));
                nyfObservations.add(SurfaceBenchmarkStats.Observation.from(scenario.name(), scenario.category(), nyf));

                if (!ours.accurate()) {
                    helper.fail("Ours mismatch on " + scenario.name()
                            + ": truth=" + truth.reachable()
                            + ", actual=" + ours.algorithmReachable()
                            + ", oracleSteps=" + truth.shortestStepCount()
                            + ", pathSteps=" + ours.pathStepCount());
                    return;
                }
            }
        }

        SurfaceBenchmarkStats.Summary oursSummary = SurfaceBenchmarkStats.summarize("ours/" + label, oursObservations);
        SurfaceBenchmarkStats.Summary nyfSummary = SurfaceBenchmarkStats.summarize("nyf/" + label, nyfObservations);
        Path reportPath = SurfaceBenchmarkReportWriter.writeReport(
                Path.of("logs"),
                "surface-gametest-" + label,
                SEED,
                scenarios.size(),
                List.of(oursSummary, nyfSummary)
        );

        System.out.println("[GameTest] " + SurfaceBenchmarkStats.formatSummary(oursSummary));
        System.out.println("[GameTest] " + SurfaceBenchmarkStats.formatCategoryBreakdown(oursSummary));
        System.out.println("[GameTest] " + SurfaceBenchmarkStats.formatSummary(nyfSummary));
        System.out.println("[GameTest] " + SurfaceBenchmarkStats.formatCategoryBreakdown(nyfSummary));
        System.out.println("[GameTest] report=" + reportPath);

        helper.succeed();
    }
}
