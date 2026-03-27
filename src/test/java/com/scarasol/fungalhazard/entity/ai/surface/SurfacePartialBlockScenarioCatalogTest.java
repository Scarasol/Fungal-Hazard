package com.scarasol.fungalhazard.entity.ai.surface;

import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionTestArtifactWriter;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.PartialBlockCatalogReport;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.PartialBlockCatalogRunner;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.PartialBlockCoverageTag;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.PartialBlockFamily;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.PartialBlockScenario;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.PartialBlockScenarioComplexity;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.PartialBlockScenarioFactory;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SurfacePartialBlockScenarioCatalogTest {

    private static final List<PartialBlockScenario> SCENARIOS = PartialBlockScenarioFactory.generateAll();
    private static final Set<PartialBlockFamily> TARGET_FAMILIES = EnumSet.of(
            PartialBlockFamily.HALF_SLAB,
            PartialBlockFamily.STAIR,
            PartialBlockFamily.TRAPDOOR,
            PartialBlockFamily.FENCE,
            PartialBlockFamily.IRON_BARS
    );

    @Test
    void partialBlockCatalogCoversSimpleMixedAndComplexScenariosWithFullBlockCombinations() {
        PartialBlockCatalogReport report = PartialBlockCatalogRunner.analyze(SCENARIOS);
        Path artifactPath = ExecutionTestArtifactWriter.writePartialBlockCatalogReport(report);
        List<String> failures = new ArrayList<>();

        if (report.totalScenarios() < 35) {
            failures.add("Expected at least 35 partial-block scenarios but found " + report.totalScenarios());
        }
        if (report.positiveScenarios() < 30) {
            failures.add("Expected at least 30 positive partial-block scenarios but found " + report.positiveScenarios());
        }
        if (report.negativeScenarios() < 8) {
            failures.add("Expected at least 8 negative partial-block scenarios but found " + report.negativeScenarios());
        }
        assertComplexityMinimum(report, PartialBlockScenarioComplexity.SIMPLE, 10, failures);
        assertComplexityMinimum(report, PartialBlockScenarioComplexity.MIXED, 10, failures);
        assertComplexityMinimum(report, PartialBlockScenarioComplexity.COMPLEX, 15, failures);

        if (report.fullCombinationScenarios() < 20) {
            failures.add("Expected at least 20 full+partial combination scenarios but found " + report.fullCombinationScenarios());
        }
        if (report.multiPartialCombinationScenarios() < 10) {
            failures.add("Expected at least 10 multi-partial scenarios but found " + report.multiPartialCombinationScenarios());
        }
        if (report.fullAndMultiPartialCombinationScenarios() < 8) {
            failures.add("Expected at least 8 full+multi-partial scenarios but found " + report.fullAndMultiPartialCombinationScenarios());
        }
        if (report.maxPartialFamiliesInScenario() < 5) {
            failures.add("Expected at least one scenario covering all target partial families.");
        }

        for (PartialBlockFamily family : TARGET_FAMILIES) {
            PartialBlockCatalogReport.FamilyCoverage coverage = report.familyCoverage().get(family);
            if (coverage == null) {
                failures.add("Missing coverage entry for " + family);
                continue;
            }
            if (coverage.simple() <= 0) {
                failures.add(family + " is missing SIMPLE coverage");
            }
            if (coverage.mixed() <= 0) {
                failures.add(family + " is missing MIXED coverage");
            }
            if (coverage.complex() <= 0) {
                failures.add(family + " is missing COMPLEX coverage");
            }
            if (coverage.withFullBlockCombination() <= 0) {
                failures.add(family + " is missing full+partial combination coverage");
            }
            assertAnyScenarioMatches(
                    scenario -> scenario.includesFamily(family) && scenario.isNegative(),
                    "Missing negative scenario coverage for " + family,
                    failures
            );
        }

        assertTagPresent(report, PartialBlockCoverageTag.BROAD_FLOOR_FACE, failures);
        assertTagPresent(report, PartialBlockCoverageTag.BROAD_CEILING_FACE, failures);
        assertTagPresent(report, PartialBlockCoverageTag.BROAD_WALL_FACE, failures);
        assertTagPresent(report, PartialBlockCoverageTag.SURMOUNTABLE_BARRIER, failures);
        assertTagPresent(report, PartialBlockCoverageTag.NARROW_SUPPORT_REJECTION, failures);
        assertTagPresent(report, PartialBlockCoverageTag.CAPPED_SURMOUNT_REJECTION, failures);
        assertTagPresent(report, PartialBlockCoverageTag.DISCONTINUOUS_SUPPORT_REJECTION, failures);

        assertTagComplexityCoverage(PartialBlockCoverageTag.SURMOUNTABLE_BARRIER, failures);
        assertAnyScenarioMatches(
                scenario -> scenario.hasCoverageTag(PartialBlockCoverageTag.SURMOUNTABLE_BARRIER) && scenario.hasFullBlockCombination(),
                "Expected at least one full+surmountable-barrier scenario.",
                failures
        );
        assertAnyScenarioMatches(
                scenario -> scenario.hasCoverageTag(PartialBlockCoverageTag.NARROW_SUPPORT_REJECTION) && scenario.isNegative(),
                "Expected at least one negative narrow-support rejection scenario.",
                failures
        );
        assertAnyScenarioMatches(
                scenario -> scenario.hasCoverageTag(PartialBlockCoverageTag.CAPPED_SURMOUNT_REJECTION) && scenario.isNegative(),
                "Expected at least one negative capped-surmount rejection scenario.",
                failures
        );
        assertAnyScenarioMatches(
                scenario -> scenario.hasCoverageTag(PartialBlockCoverageTag.DISCONTINUOUS_SUPPORT_REJECTION) && scenario.isNegative(),
                "Expected at least one negative discontinuous-support rejection scenario.",
                failures
        );
        assertTagCoversFamilies(PartialBlockCoverageTag.BROAD_FLOOR_FACE, EnumSet.of(
                PartialBlockFamily.HALF_SLAB,
                PartialBlockFamily.TRAPDOOR
        ), failures);
        assertTagCoversFamilies(PartialBlockCoverageTag.SURMOUNTABLE_BARRIER, EnumSet.of(
                PartialBlockFamily.STAIR,
                PartialBlockFamily.FENCE
        ), failures);
        assertTagCoversFamilies(PartialBlockCoverageTag.NARROW_SUPPORT_REJECTION, EnumSet.of(
                PartialBlockFamily.TRAPDOOR,
                PartialBlockFamily.IRON_BARS
        ), failures);
        assertTaggedPositiveCoverage(PartialBlockCoverageTag.BROAD_FLOOR_FACE, PartialBlockFamily.HALF_SLAB, failures);
        assertTaggedPositiveCoverage(PartialBlockCoverageTag.BROAD_FLOOR_FACE, PartialBlockFamily.TRAPDOOR, failures);
        assertTaggedPositiveCoverage(PartialBlockCoverageTag.SURMOUNTABLE_BARRIER, PartialBlockFamily.FENCE, failures);
        assertTaggedPositiveCoverage(PartialBlockCoverageTag.SURMOUNTABLE_BARRIER, PartialBlockFamily.STAIR, failures);
        assertTaggedNegativeCoverage(PartialBlockCoverageTag.CAPPED_SURMOUNT_REJECTION, PartialBlockFamily.FENCE, failures);
        assertTaggedNegativeCoverage(PartialBlockCoverageTag.CAPPED_SURMOUNT_REJECTION, PartialBlockFamily.STAIR, failures);
        assertTaggedNegativeCoverage(PartialBlockCoverageTag.NARROW_SUPPORT_REJECTION, PartialBlockFamily.TRAPDOOR, failures);
        assertTaggedNegativeCoverage(PartialBlockCoverageTag.NARROW_SUPPORT_REJECTION, PartialBlockFamily.IRON_BARS, failures);
        assertTaggedNegativeCoverage(PartialBlockCoverageTag.DISCONTINUOUS_SUPPORT_REJECTION, PartialBlockFamily.HALF_SLAB, failures);

        Set<String> uniqueNames = new HashSet<>();
        for (PartialBlockScenario scenario : SCENARIOS) {
            if (!uniqueNames.add(scenario.name())) {
                failures.add("Duplicate scenario name: " + scenario.name());
            }
            if (scenario.partialFamilyCount() <= 0) {
                failures.add("Scenario lacks target partial families: " + scenario.name());
            }
        }

        assertTrue(failures.isEmpty(), () -> artifactPath + System.lineSeparator()
                + report.formatSummary() + System.lineSeparator()
                + report.formatComplexityBreakdown() + System.lineSeparator()
                + report.formatFamilyBreakdown() + System.lineSeparator()
                + report.formatTagBreakdown() + System.lineSeparator()
                + String.join(System.lineSeparator(), failures));
    }

    private void assertComplexityMinimum(PartialBlockCatalogReport report,
                                         PartialBlockScenarioComplexity complexity,
                                         int minimum,
                                         List<String> failures) {
        int count = report.complexityCounts().getOrDefault(complexity, 0);
        if (count < minimum) {
            failures.add("Expected at least " + minimum + " " + complexity + " scenarios but found " + count);
        }
    }

    private void assertTagPresent(PartialBlockCatalogReport report,
                                  PartialBlockCoverageTag tag,
                                  List<String> failures) {
        if (report.tagCounts().getOrDefault(tag, 0) <= 0) {
            failures.add("Missing coverage tag " + tag);
        }
    }

    private void assertTagComplexityCoverage(PartialBlockCoverageTag tag, List<String> failures) {
        for (PartialBlockScenarioComplexity complexity : PartialBlockScenarioComplexity.values()) {
            assertAnyScenarioMatches(
                    scenario -> scenario.complexity() == complexity && scenario.hasCoverageTag(tag),
                    "Missing " + tag + " scenario for complexity " + complexity,
                    failures
            );
        }
    }

    private void assertAnyScenarioMatches(java.util.function.Predicate<PartialBlockScenario> predicate,
                                          String failure,
                                          List<String> failures) {
        for (PartialBlockScenario scenario : SCENARIOS) {
            if (predicate.test(scenario)) {
                return;
            }
        }
        failures.add(failure);
    }

    private void assertTagCoversFamilies(PartialBlockCoverageTag tag,
                                         Set<PartialBlockFamily> expectedFamilies,
                                         List<String> failures) {
        for (PartialBlockFamily family : expectedFamilies) {
            assertAnyScenarioMatches(
                    scenario -> scenario.hasCoverageTag(tag) && scenario.includesFamily(family),
                    "Expected tag " + tag + " to cover family " + family,
                failures
            );
        }
    }

    private void assertTaggedPositiveCoverage(PartialBlockCoverageTag tag,
                                              PartialBlockFamily family,
                                              List<String> failures) {
        assertAnyScenarioMatches(
                scenario -> scenario.hasCoverageTag(tag) && scenario.includesFamily(family) && scenario.isPositive(),
                "Expected positive " + tag + " coverage for family " + family,
                failures
        );
    }

    private void assertTaggedNegativeCoverage(PartialBlockCoverageTag tag,
                                              PartialBlockFamily family,
                                              List<String> failures) {
        assertAnyScenarioMatches(
                scenario -> scenario.hasCoverageTag(tag) && scenario.includesFamily(family) && scenario.isNegative(),
                "Expected negative " + tag + " coverage for family " + family,
                failures
        );
    }
}
