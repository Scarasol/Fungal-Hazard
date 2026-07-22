package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import com.scarasol.fungalhazard.entity.ai.surface.execution.LocalTransitionPlan;
import com.scarasol.fungalhazard.entity.ai.surface.execution.LocalTransitionResolver;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollower;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerResult;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class ExecutionTransitionMatrixRunner {

    private ExecutionTransitionMatrixRunner() {
    }

    public static ExecutionTransitionMatrixReport run(LocalTransitionResolver resolver,
                                                      List<ExecutionTransitionScenario> scenarios) {
        int successful = 0;
        Map<ExecutionScenarioFamily, int[]> familyCounters = new EnumMap<>(ExecutionScenarioFamily.class);
        List<ExecutionTransitionMatrixReport.ScenarioResult> results = new ArrayList<>();

        for (ExecutionTransitionScenario scenario : scenarios) {
            int[] counters = familyCounters.computeIfAbsent(scenario.family(), ignored -> new int[2]);
            counters[0]++;

            LocalTransitionPlan plan = resolver.resolve(scenario.world(), scenario.body(), scenario.fromNode(), scenario.toNode());
            SurfacePathFollowerResult execution = plan == null ? null : new SurfacePathFollower().follow(
                    scenario.world(),
                    scenario.body(),
                    List.of(scenario.fromNode(), scenario.toNode())
            );
            boolean actualFeasible = execution != null && execution.success();
            if (actualFeasible == scenario.expectedFeasible()) {
                successful++;
                counters[1]++;
            }

            results.add(new ExecutionTransitionMatrixReport.ScenarioResult(
                    scenario.name(),
                    scenario.family(),
                    scenario.capabilityTier(),
                    plan != null,
                    scenario.expectedFeasible(),
                    actualFeasible,
                    plan == null ? null : plan.kind().name(),
                    plan == null ? 0 : plan.waypoints().size(),
                    plan == null ? "" : planTrace(plan),
                    execution == null || execution.success() ? null : "EXECUTION_FAILED",
                    plan == null ? "missing local transition plan" : execution.message()
            ));
        }

        Map<ExecutionScenarioFamily, ExecutionReadinessReport.FamilySummary> summaries = new EnumMap<>(ExecutionScenarioFamily.class);
        familyCounters.forEach((family, counts) -> summaries.put(
                family,
                new ExecutionReadinessReport.FamilySummary(counts[0], counts[1])
        ));

        return new ExecutionTransitionMatrixReport(scenarios.size(), successful, summaries, List.copyOf(results));
    }

    private static String planTrace(LocalTransitionPlan plan) {
        return plan.waypoints().stream()
                .map(waypoint -> waypoint.role().name() + "@" + waypoint.target())
                .reduce("start@" + plan.startPoint(), (left, right) -> left + " -> " + right);
    }
}
