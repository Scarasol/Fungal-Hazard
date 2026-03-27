package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathExecutionAnalyzer;
import com.scarasol.fungalhazard.entity.ai.surface.test.SurfacePathScenario;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class ExecutionReadinessRunner {

    private ExecutionReadinessRunner() {
    }

    public static ExecutionReadinessReport run(ExecutionReadinessProfile profile,
                                               SurfacePathFinder pathFinder,
                                               SurfacePathExecutionAnalyzer analyzer,
                                               List<SurfacePathScenario> scenarios) {
        int total = 0;
        int successful = 0;
        List<String> failures = new ArrayList<>();
        List<ExecutionReadinessReport.ScenarioResult> scenarioResults = new ArrayList<>();
        Map<ExecutionScenarioFamily, int[]> familyCounters = new EnumMap<>(ExecutionScenarioFamily.class);

        for (SurfacePathScenario scenario : scenarios) {
            if (!profile.includes(scenario)) {
                continue;
            }

            total++;
            int[] counters = familyCounters.computeIfAbsent(scenario.family(), ignored -> new int[2]);
            counters[0]++;

            List<SurfacePathNode> path = pathFinder.findPath(
                    scenario.world(),
                    scenario.startPos(),
                    scenario.startSide(),
                    scenario.goalPos(),
                    scenario.goalSide()
            );

            if (path == null) {
                failures.add(scenario.name() + " :: missing path");
                scenarioResults.add(new ExecutionReadinessReport.ScenarioResult(
                        scenario.name(),
                        scenario.family(),
                        scenario.executionTier(),
                        false,
                        false,
                        -1,
                        0,
                        null,
                        "",
                        "",
                        "missing path"
                ));
                continue;
            }

            SurfacePathExecutionAnalyzer.PathAnalysis analysis = analyzer.analyze(
                    scenario.world(),
                    profile.body(),
                    path
            );

            if (analysis.valid()) {
                successful++;
                counters[1]++;
                scenarioResults.add(new ExecutionReadinessReport.ScenarioResult(
                        scenario.name(),
                        scenario.family(),
                        scenario.executionTier(),
                        true,
                        true,
                        -1,
                        analysis.plans().size(),
                        lastPlanKind(analysis),
                        lastPlanTrace(analysis),
                        pathSignature(path),
                        ""
                ));
            } else {
                failures.add(scenario.name() + " :: " + analysis.message());
                scenarioResults.add(new ExecutionReadinessReport.ScenarioResult(
                        scenario.name(),
                        scenario.family(),
                        scenario.executionTier(),
                        true,
                        false,
                        analysis.failedEdgeIndex(),
                        analysis.plans().size(),
                        lastPlanKind(analysis),
                        lastPlanTrace(analysis),
                        pathSignature(path),
                        analysis.message()
                ));
            }
        }

        Map<ExecutionScenarioFamily, ExecutionReadinessReport.FamilySummary> summaries = new EnumMap<>(ExecutionScenarioFamily.class);
        familyCounters.forEach((family, counts) -> summaries.put(
                family,
                new ExecutionReadinessReport.FamilySummary(counts[0], counts[1])
        ));

        return new ExecutionReadinessReport(profile, total, successful, summaries, List.copyOf(scenarioResults), List.copyOf(failures));
    }

    private static String lastPlanKind(SurfacePathExecutionAnalyzer.PathAnalysis analysis) {
        if (analysis.plans().isEmpty()) {
            return null;
        }
        return analysis.plans().get(analysis.plans().size() - 1).kind().name();
    }

    private static String lastPlanTrace(SurfacePathExecutionAnalyzer.PathAnalysis analysis) {
        if (analysis.plans().isEmpty()) {
            return "";
        }

        return analysis.plans().get(analysis.plans().size() - 1).waypoints().stream()
                .map(waypoint -> waypoint.role().name() + "@" + waypoint.target())
                .reduce("start@" + analysis.plans().get(analysis.plans().size() - 1).startPoint(),
                        (left, right) -> left + " -> " + right);
    }

    private static String pathSignature(List<SurfacePathNode> path) {
        return path.stream()
                .map(node -> "("
                        + node.pos().getX() + ","
                        + node.pos().getY() + ","
                        + node.pos().getZ() + "):"
                        + node.side().name())
                .reduce((left, right) -> left + " -> " + right)
                .orElse("");
    }
}
