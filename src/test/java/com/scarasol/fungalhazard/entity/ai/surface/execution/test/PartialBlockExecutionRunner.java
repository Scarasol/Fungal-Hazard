package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathPlanner;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathExecutionAnalyzer;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class PartialBlockExecutionRunner {

    private PartialBlockExecutionRunner() {
    }

    public static PartialBlockExecutionReport run(String bodyName,
                                                  SurfaceTraversalBody body,
                                                  SurfacePathFinder pathFinder,
                                                  SurfacePathExecutionAnalyzer analyzer,
                                                  List<PartialBlockScenario> scenarios) {
        int total = 0;
        int successful = 0;
        int positive = 0;
        int positiveSuccessful = 0;
        int negative = 0;
        int negativeSuccessful = 0;
        Map<PartialBlockFamily, int[]> familyCounters = new EnumMap<>(PartialBlockFamily.class);
        List<PartialBlockExecutionReport.ScenarioResult> scenarioResults = new ArrayList<>();

        for (PartialBlockScenario scenario : scenarios) {
            total++;
            for (PartialBlockFamily family : scenario.families()) {
                int[] counts = familyCounters.computeIfAbsent(family, ignored -> new int[2]);
                counts[0]++;
            }

            BlockPos resolvedStart = SurfacePathPlanner.resolveAnchor(scenario.world(), scenario.startPos());
            BlockPos resolvedGoal = SurfacePathPlanner.resolveAnchor(scenario.world(), scenario.goalPos());
            SurfacePathPlanner.PlannedSurfacePath plannedPath = resolvedStart != null && resolvedGoal != null
                    ? SurfacePathPlanner.findBestPath(pathFinder, scenario.world(), resolvedStart, resolvedGoal)
                    : null;
            List<SurfacePathNode> path = plannedPath == null ? null : plannedPath.nodes();

            boolean pathFound = path != null;
            SurfacePathExecutionAnalyzer.PathAnalysis analysis = pathFound
                    ? analyzer.analyze(scenario.world(), body, path)
                    : null;
            boolean analysisValid = analysis != null && analysis.valid();
            PartialBlockExecutionReferenceAnswers.ExpectedStatus expected =
                    PartialBlockExecutionReferenceAnswers.expected(bodyName, scenario);
            boolean observedPass = pathFound && analysisValid;
            boolean passed = expected == PartialBlockExecutionReferenceAnswers.ExpectedStatus.PASSED
                    ? observedPass
                    : !observedPass;

            if (scenario.isPositive()) {
                positive++;
                if (passed) {
                    positiveSuccessful++;
                }
            } else {
                negative++;
                if (passed) {
                    negativeSuccessful++;
                }
            }

            if (passed) {
                successful++;
                for (PartialBlockFamily family : scenario.families()) {
                    familyCounters.get(family)[1]++;
                }
            }

            scenarioResults.add(new PartialBlockExecutionReport.ScenarioResult(
                    scenario.name(),
                    scenario.complexity(),
                    scenario.expectation(),
                    pathFound,
                    analysisValid,
                    passed,
                    analysis == null ? -1 : analysis.failedEdgeIndex(),
                    analysis == null ? 0 : analysis.plans().size(),
                    lastPlanKind(analysis),
                    lastPlanTrace(analysis),
                    pathSignature(path),
                    messageForScenario(scenario, pathFound, analysis)
            ));
        }

        Map<PartialBlockFamily, ExecutionReadinessReport.FamilySummary> familySummaries = new EnumMap<>(PartialBlockFamily.class);
        familyCounters.forEach((family, counts) -> familySummaries.put(family, new ExecutionReadinessReport.FamilySummary(counts[0], counts[1])));

        return new PartialBlockExecutionReport(
                bodyName,
                body.width(),
                body.height(),
                total,
                successful,
                positive,
                positiveSuccessful,
                negative,
                negativeSuccessful,
                familySummaries,
                List.copyOf(scenarioResults)
        );
    }

    private static String messageForScenario(PartialBlockScenario scenario,
                                             boolean pathFound,
                                             SurfacePathExecutionAnalyzer.PathAnalysis analysis) {
        if (scenario.isPositive()) {
            if (!pathFound) {
                return "missing path";
            }
            return analysis.valid() ? "" : analysis.message();
        }

        if (!pathFound) {
            return "rejected by planner";
        }
        if (!analysis.valid()) {
            return analysis.message();
        }
        return "unexpectedly executable";
    }

    private static String lastPlanKind(SurfacePathExecutionAnalyzer.PathAnalysis analysis) {
        if (analysis == null || analysis.plans().isEmpty()) {
            return null;
        }
        return analysis.plans().get(analysis.plans().size() - 1).kind().name();
    }

    private static String lastPlanTrace(SurfacePathExecutionAnalyzer.PathAnalysis analysis) {
        if (analysis == null || analysis.plans().isEmpty()) {
            return "";
        }
        return analysis.plans().get(analysis.plans().size() - 1).waypoints().stream()
                .map(waypoint -> waypoint.role().name() + "@" + waypoint.target())
                .reduce("start@" + analysis.plans().get(analysis.plans().size() - 1).startPoint(),
                        (left, right) -> left + " -> " + right);
    }

    private static String pathSignature(List<SurfacePathNode> path) {
        if (path == null || path.isEmpty()) {
            return "";
        }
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
