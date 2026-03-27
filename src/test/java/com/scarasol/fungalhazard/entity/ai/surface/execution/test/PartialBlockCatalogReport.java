package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import java.util.List;
import java.util.Map;

public record PartialBlockCatalogReport(
        int totalScenarios,
        int positiveScenarios,
        int negativeScenarios,
        Map<PartialBlockScenarioComplexity, Integer> complexityCounts,
        Map<PartialBlockFamily, FamilyCoverage> familyCoverage,
        Map<PartialBlockCoverageTag, Integer> tagCounts,
        int fullCombinationScenarios,
        int multiPartialCombinationScenarios,
        int fullAndMultiPartialCombinationScenarios,
        int maxPartialFamiliesInScenario,
        List<ScenarioSummary> scenarios
) {

    public String formatSummary() {
        return "Partial-block catalog: total=" + totalScenarios
                + " positive=" + positiveScenarios
                + " negative=" + negativeScenarios
                + " full+partial=" + fullCombinationScenarios
                + " multi-partial=" + multiPartialCombinationScenarios
                + " full+multi-partial=" + fullAndMultiPartialCombinationScenarios
                + " max-partial-families=" + maxPartialFamiliesInScenario;
    }

    public String formatComplexityBreakdown() {
        StringBuilder builder = new StringBuilder("Complexity breakdown:");
        complexityCounts.forEach((complexity, count) -> builder.append(System.lineSeparator())
                .append(" - ")
                .append(complexity)
                .append(": ")
                .append(count));
        return builder.toString();
    }

    public String formatFamilyBreakdown() {
        StringBuilder builder = new StringBuilder("Family coverage:");
        familyCoverage.forEach((family, coverage) -> builder.append(System.lineSeparator())
                .append(" - ")
                .append(family)
                .append(": total=")
                .append(coverage.total())
                .append(" simple=")
                .append(coverage.simple())
                .append(" mixed=")
                .append(coverage.mixed())
                .append(" complex=")
                .append(coverage.complex())
                .append(" withFull=")
                .append(coverage.withFullBlockCombination()));
        return builder.toString();
    }

    public String formatTagBreakdown() {
        StringBuilder builder = new StringBuilder("Coverage tags:");
        tagCounts.forEach((tag, count) -> builder.append(System.lineSeparator())
                .append(" - ")
                .append(tag)
                .append(": ")
                .append(count));
        return builder.toString();
    }

    public record FamilyCoverage(
            int total,
            int simple,
            int mixed,
            int complex,
            int withFullBlockCombination
    ) {
    }

    public record ScenarioSummary(
            String name,
            PartialBlockScenarioComplexity complexity,
            PartialBlockExpectation expectation,
            String intent,
            List<String> families,
            List<String> tags,
            List<String> blockTypes,
            int blockCount,
            int fullBlockCount,
            int partialBlockCount,
            String startAnchor,
            String goalAnchor,
            List<PlacedBlock> placements
    ) {
    }

    public record PlacedBlock(
            String pos,
            String type,
            String family
    ) {
    }
}
