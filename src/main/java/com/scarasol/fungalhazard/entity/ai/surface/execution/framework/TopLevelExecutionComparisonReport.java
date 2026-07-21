package com.scarasol.fungalhazard.entity.ai.surface.execution.framework;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public record TopLevelExecutionComparisonReport(
        TopLevelExecutionProfile profile,
        String bodyProfile,
        String speedProfile,
        double stepDistancePerTick,
        List<TopLevelExecutionScenario> scenarios,
        List<TopLevelExecutionObservation> observations
) {

    public TopLevelExecutionComparisonReport {
        scenarios = List.copyOf(scenarios);
        observations = List.copyOf(observations);
    }

    public Map<TopLevelImplementationId, ImplementationSummary> implementationSummaries() {
        Map<TopLevelImplementationId, MutableSummary> mutable = new EnumMap<>(TopLevelImplementationId.class);
        for (TopLevelExecutionObservation observation : observations) {
            mutable.computeIfAbsent(observation.implementation(), ignored -> new MutableSummary()).accept(observation);
        }

        Map<TopLevelImplementationId, ImplementationSummary> summaries = new EnumMap<>(TopLevelImplementationId.class);
        mutable.forEach((implementation, summary) -> summaries.put(implementation, summary.freeze()));
        return summaries;
    }

    public record ImplementationSummary(
            int totalObservations,
            int completedObservations,
            int passedObservations,
            int evaluatedObservations,
            int correctObservations,
            double passRate,
            double correctnessRate,
            double averageTicks,
            double averageStepLength,
            double averageRuntimeMillis
    ) {
    }

    private static final class MutableSummary {
        private int total;
        private int completed;
        private int passed;
        private int evaluated;
        private int correct;
        private long tickSum;
        private int tickCount;
        private double stepLengthSum;
        private int stepLengthCount;
        private double runtimeMillisSum;
        private int runtimeCount;

        private void accept(TopLevelExecutionObservation observation) {
            total++;
            if (observation.completed()) {
                completed++;
            }
            if (observation.status() == TopLevelExecutionObservationStatus.PASSED) {
                passed++;
            }
            if (observation.correctnessEvaluated()) {
                evaluated++;
                if (observation.correct()) {
                    correct++;
                }
            }
            if (observation.tickCount() >= 0) {
                tickSum += observation.tickCount();
                tickCount++;
            }
            if (observation.averageStepLength() >= 0.0D) {
                stepLengthSum += observation.averageStepLength();
                stepLengthCount++;
            }
            if (observation.runtimeNanos() >= 0L) {
                runtimeMillisSum += observation.runtimeNanos() / 1_000_000.0D;
                runtimeCount++;
            }
        }

        private ImplementationSummary freeze() {
            return new ImplementationSummary(
                    total,
                    completed,
                    passed,
                    evaluated,
                    correct,
                    total == 0 ? 0.0D : (double) passed / (double) total,
                    evaluated == 0 ? -1.0D : (double) correct / (double) evaluated,
                    tickCount == 0 ? -1.0D : (double) tickSum / (double) tickCount,
                    stepLengthCount == 0 ? -1.0D : stepLengthSum / (double) stepLengthCount,
                    runtimeCount == 0 ? -1.0D : runtimeMillisSum / (double) runtimeCount
            );
        }
    }
}
