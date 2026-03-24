package com.scarasol.fungalhazard.entity.ai.surface.benchmark;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class SurfaceBenchmarkStats {

    private SurfaceBenchmarkStats() {
    }

    public static Summary summarize(String label, List<Observation> observations) {
        StatsAccumulator total = new StatsAccumulator();
        Map<String, StatsAccumulator> byCategory = new LinkedHashMap<>();

        for (Observation observation : observations) {
            total.accept(observation);
            byCategory.computeIfAbsent(observation.category(), ignored -> new StatsAccumulator()).accept(observation);
        }

        Map<String, CategorySummary> categories = new LinkedHashMap<>();
        byCategory.forEach((category, accumulator) -> categories.put(category, accumulator.toCategorySummary(category)));

        List<Observation> mismatches = observations.stream()
                .filter(observation -> !observation.accurate())
                .sorted(Comparator.comparing(Observation::scenarioName))
                .toList();

        List<Observation> slowest = observations.stream()
                .sorted(Comparator.comparingLong(Observation::medianNanos).reversed())
                .limit(5)
                .toList();

        List<Observation> worstStretch = observations.stream()
                .filter(observation -> observation.stretch() > 0.0D)
                .sorted(Comparator.comparingDouble(Observation::stretch).reversed())
                .limit(5)
                .toList();

        return total.toSummary(label, observations.size(), categories, mismatches, slowest, worstStretch);
    }

    public static String formatSummary(Summary summary) {
        return summary.label()
                + ": scenarios=" + summary.scenarioCount()
                + ", accuracy=" + percent(summary.accuracy())
                + ", falsePos=" + summary.falsePositiveCount()
                + ", falseNeg=" + summary.falseNegativeCount()
                + ", avgSteps=" + formatDouble(summary.averagePathSteps())
                + ", avgStretch=" + formatDouble(summary.averageStretch())
                + ", medianMs=" + formatDouble(summary.averageMedianMillis())
                + ", meanMs=" + formatDouble(summary.averageMeanMillis());
    }

    public static String formatCategoryBreakdown(Summary summary) {
        StringBuilder builder = new StringBuilder();
        for (CategorySummary category : summary.categories().values()) {
            if (builder.length() > 0) {
                builder.append(System.lineSeparator());
            }
            builder.append("  ")
                    .append(category.category())
                    .append(": scenarios=")
                    .append(category.scenarioCount())
                    .append(", accuracy=")
                    .append(percent(category.accuracy()))
                    .append(", avgStretch=")
                    .append(formatDouble(category.averageStretch()))
                    .append(", meanMs=")
                    .append(formatDouble(category.averageMeanMillis()));
        }
        return builder.toString();
    }

    public static String formatObservations(String title, List<Observation> observations) {
        if (observations.isEmpty()) {
            return title + ": none";
        }

        StringBuilder builder = new StringBuilder(title).append(":");
        for (Observation observation : observations) {
            builder.append(System.lineSeparator())
                    .append("  ")
                    .append(observation.scenarioName())
                    .append(" [")
                    .append(observation.category())
                    .append("] truth=")
                    .append(observation.truthReachable())
                    .append(", actual=")
                    .append(observation.algorithmReachable())
                    .append(", oracleSteps=")
                    .append(observation.oracleShortestSteps())
                    .append(", pathSteps=")
                    .append(observation.pathSteps())
                    .append(", stretch=")
                    .append(formatDouble(observation.stretch()))
                    .append(", medianMs=")
                    .append(formatDouble(observation.medianNanos() / 1_000_000.0D));
        }
        return builder.toString();
    }

    private static String percent(double value) {
        return String.format(Locale.ROOT, "%.2f%%", value * 100.0D);
    }

    private static String formatDouble(double value) {
        if (value < 0.0D) {
            return "n/a";
        }
        return String.format(Locale.ROOT, "%.3f", value);
    }

    public record Observation(
            String scenarioName,
            String category,
            boolean truthReachable,
            boolean algorithmReachable,
            boolean accurate,
            int oracleShortestSteps,
            int pathSteps,
            long medianNanos,
            double averageNanos,
            double stretch
    ) {
        public static Observation from(String scenarioName, String category, SurfaceBenchmarkRunner.BenchmarkSummary summary) {
            return new Observation(
                    scenarioName,
                    category,
                    summary.truthReachable(),
                    summary.algorithmReachable(),
                    summary.accurate(),
                    summary.oracleShortestStepCount(),
                    summary.pathStepCount(),
                    summary.medianNanos(),
                    summary.averageNanos(),
                    summary.stretch()
            );
        }
    }

    public record Summary(
            String label,
            int scenarioCount,
            int truthReachableCount,
            int algorithmReachableCount,
            int accurateCount,
            int falsePositiveCount,
            int falseNegativeCount,
            double accuracy,
            double averagePathSteps,
            double averageStretch,
            double averageMedianMillis,
            double averageMeanMillis,
            Map<String, CategorySummary> categories,
            List<Observation> mismatches,
            List<Observation> slowest,
            List<Observation> worstStretch
    ) {
    }

    public record CategorySummary(
            String category,
            int scenarioCount,
            int accurateCount,
            double accuracy,
            double averageStretch,
            double averageMeanMillis
    ) {
    }

    private static final class StatsAccumulator {
        private int scenarioCount;
        private int truthReachableCount;
        private int algorithmReachableCount;
        private int accurateCount;
        private int falsePositiveCount;
        private int falseNegativeCount;
        private long pathStepSum;
        private int pathStepCount;
        private double stretchSum;
        private int stretchCount;
        private double medianMillisSum;
        private double meanMillisSum;

        private void accept(Observation observation) {
            scenarioCount++;
            if (observation.truthReachable()) {
                truthReachableCount++;
            }
            if (observation.algorithmReachable()) {
                algorithmReachableCount++;
            }
            if (observation.accurate()) {
                accurateCount++;
            } else if (observation.algorithmReachable()) {
                falsePositiveCount++;
            } else {
                falseNegativeCount++;
            }

            if (observation.pathSteps() >= 0) {
                pathStepSum += observation.pathSteps();
                pathStepCount++;
            }
            if (observation.stretch() > 0.0D) {
                stretchSum += observation.stretch();
                stretchCount++;
            }

            medianMillisSum += observation.medianNanos() / 1_000_000.0D;
            meanMillisSum += observation.averageNanos() / 1_000_000.0D;
        }

        private Summary toSummary(
                String label,
                int totalScenarios,
                Map<String, CategorySummary> categories,
                List<Observation> mismatches,
                List<Observation> slowest,
                List<Observation> worstStretch
        ) {
            return new Summary(
                    label,
                    totalScenarios,
                    truthReachableCount,
                    algorithmReachableCount,
                    accurateCount,
                    falsePositiveCount,
                    falseNegativeCount,
                    totalScenarios == 0 ? 0.0D : (double) accurateCount / (double) totalScenarios,
                    pathStepCount == 0 ? -1.0D : (double) pathStepSum / (double) pathStepCount,
                    stretchCount == 0 ? -1.0D : stretchSum / (double) stretchCount,
                    totalScenarios == 0 ? -1.0D : medianMillisSum / (double) totalScenarios,
                    totalScenarios == 0 ? -1.0D : meanMillisSum / (double) totalScenarios,
                    categories,
                    new ArrayList<>(mismatches),
                    new ArrayList<>(slowest),
                    new ArrayList<>(worstStretch)
            );
        }

        private CategorySummary toCategorySummary(String category) {
            return new CategorySummary(
                    category,
                    scenarioCount,
                    accurateCount,
                    scenarioCount == 0 ? 0.0D : (double) accurateCount / (double) scenarioCount,
                    stretchCount == 0 ? -1.0D : stretchSum / (double) stretchCount,
                    scenarioCount == 0 ? -1.0D : meanMillisSum / (double) scenarioCount
            );
        }
    }
}
