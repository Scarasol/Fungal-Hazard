package com.scarasol.fungalhazard.entity.ai.surface.benchmark;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

public final class SurfaceBenchmarkReportWriter {

    private SurfaceBenchmarkReportWriter() {
    }

    public static Path writeReport(
            Path outputDirectory,
            String prefix,
            long seed,
            int scenarioCount,
            List<SurfaceBenchmarkStats.Summary> summaries
    ) {
        try {
            Files.createDirectories(outputDirectory);
            Path reportPath = outputDirectory.resolve(prefix + "-" + timestamp() + ".txt");
            Files.writeString(reportPath, buildReport(seed, scenarioCount, summaries));
            return reportPath.toAbsolutePath();
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to write surface benchmark report", exception);
        }
    }

    private static String buildReport(long seed, int scenarioCount, List<SurfaceBenchmarkStats.Summary> summaries) {
        StringBuilder builder = new StringBuilder();
        builder.append("Surface benchmark").append(System.lineSeparator());
        builder.append("seed=").append(seed).append(System.lineSeparator());
        builder.append("scenarios=").append(scenarioCount).append(System.lineSeparator());

        for (SurfaceBenchmarkStats.Summary summary : summaries) {
            builder.append(System.lineSeparator());
            builder.append(SurfaceBenchmarkStats.formatSummary(summary)).append(System.lineSeparator());
            builder.append(SurfaceBenchmarkStats.formatCategoryBreakdown(summary)).append(System.lineSeparator());
            builder.append(SurfaceBenchmarkStats.formatObservations(summary.label() + " mismatches", summary.mismatches())).append(System.lineSeparator());
            builder.append(SurfaceBenchmarkStats.formatObservations(summary.label() + " slowest", summary.slowest())).append(System.lineSeparator());
            builder.append(SurfaceBenchmarkStats.formatObservations(summary.label() + " worst stretch", summary.worstStretch())).append(System.lineSeparator());
        }

        return builder.toString();
    }

    private static String timestamp() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
    }
}
