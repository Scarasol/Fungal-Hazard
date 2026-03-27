package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

public final class PartialBlockCatalogRunner {

    private PartialBlockCatalogRunner() {
    }

    public static PartialBlockCatalogReport analyze(List<PartialBlockScenario> scenarios) {
        int positiveScenarios = 0;
        int negativeScenarios = 0;
        Map<PartialBlockScenarioComplexity, Integer> complexityCounts = new EnumMap<>(PartialBlockScenarioComplexity.class);
        Map<PartialBlockFamily, MutableFamilyCoverage> mutableCoverage = new EnumMap<>(PartialBlockFamily.class);
        Map<PartialBlockCoverageTag, Integer> tagCounts = new EnumMap<>(PartialBlockCoverageTag.class);
        List<PartialBlockCatalogReport.ScenarioSummary> summaries = new ArrayList<>();
        int fullCombinationScenarios = 0;
        int multiPartialCombinationScenarios = 0;
        int fullAndMultiPartialCombinationScenarios = 0;
        int maxPartialFamiliesInScenario = 0;

        for (PartialBlockScenario scenario : scenarios) {
            if (scenario.isPositive()) {
                positiveScenarios++;
            } else {
                negativeScenarios++;
            }
            complexityCounts.merge(scenario.complexity(), 1, Integer::sum);
            int partialFamilyCount = scenario.partialFamilyCount();
            boolean hasFullCombination = scenario.hasFullBlockCombination();

            if (hasFullCombination) {
                fullCombinationScenarios++;
            }
            if (partialFamilyCount >= 2) {
                multiPartialCombinationScenarios++;
            }
            if (hasFullCombination && partialFamilyCount >= 2) {
                fullAndMultiPartialCombinationScenarios++;
            }
            maxPartialFamiliesInScenario = Math.max(maxPartialFamiliesInScenario, partialFamilyCount);

            for (PartialBlockFamily family : scenario.families()) {
                MutableFamilyCoverage coverage = mutableCoverage.computeIfAbsent(family, ignored -> new MutableFamilyCoverage());
                coverage.total++;
                switch (scenario.complexity()) {
                    case SIMPLE -> coverage.simple++;
                    case MIXED -> coverage.mixed++;
                    case COMPLEX -> coverage.complex++;
                }
                if (hasFullCombination && family != PartialBlockFamily.FULL_BLOCK) {
                    coverage.withFullBlockCombination++;
                }
            }
            for (PartialBlockCoverageTag tag : scenario.coverageTags()) {
                tagCounts.merge(tag, 1, Integer::sum);
            }

            summaries.add(new PartialBlockCatalogReport.ScenarioSummary(
                    scenario.name(),
                    scenario.complexity(),
                    scenario.expectation(),
                    scenario.intent(),
                    sortedNames(scenario.families()),
                    sortedTagNames(scenario.coverageTags()),
                    sortedTypeNames(scenario.world().placements()),
                    scenario.world().placements().size(),
                    scenario.world().countFamily(PartialBlockFamily.FULL_BLOCK),
                    scenario.world().placements().size() - scenario.world().countFamily(PartialBlockFamily.FULL_BLOCK),
                    anchor(scenario.startPos(), scenario.startSide().name()),
                    anchor(scenario.goalPos(), scenario.goalSide().name()),
                    placedBlocks(scenario.world().placements())
            ));
        }

        Map<PartialBlockFamily, PartialBlockCatalogReport.FamilyCoverage> familyCoverage = new EnumMap<>(PartialBlockFamily.class);
        mutableCoverage.forEach((family, coverage) -> familyCoverage.put(
                family,
                new PartialBlockCatalogReport.FamilyCoverage(
                        coverage.total,
                        coverage.simple,
                        coverage.mixed,
                        coverage.complex,
                        coverage.withFullBlockCombination
                )
        ));

        return new PartialBlockCatalogReport(
                scenarios.size(),
                positiveScenarios,
                negativeScenarios,
                Map.copyOf(complexityCounts),
                Map.copyOf(familyCoverage),
                Map.copyOf(tagCounts),
                fullCombinationScenarios,
                multiPartialCombinationScenarios,
                fullAndMultiPartialCombinationScenarios,
                maxPartialFamiliesInScenario,
                List.copyOf(summaries)
        );
    }

    private static String anchor(BlockPos pos, String side) {
        return pos.getX() + "," + pos.getY() + "," + pos.getZ() + ":" + side;
    }

    private static List<String> sortedNames(Iterable<PartialBlockFamily> families) {
        TreeSet<String> names = new TreeSet<>();
        for (PartialBlockFamily family : families) {
            names.add(family.name());
        }
        return List.copyOf(names);
    }

    private static List<String> sortedTagNames(Iterable<PartialBlockCoverageTag> tags) {
        TreeSet<String> names = new TreeSet<>();
        for (PartialBlockCoverageTag tag : tags) {
            names.add(tag.name());
        }
        return List.copyOf(names);
    }

    private static List<String> sortedTypeNames(List<ShapeGridWorldView.Placement> placements) {
        TreeSet<String> names = new TreeSet<>();
        for (ShapeGridWorldView.Placement placement : placements) {
            names.add(placement.type().name());
        }
        return List.copyOf(names);
    }

    private static List<PartialBlockCatalogReport.PlacedBlock> placedBlocks(List<ShapeGridWorldView.Placement> placements) {
        List<PartialBlockCatalogReport.PlacedBlock> blocks = new ArrayList<>();
        for (ShapeGridWorldView.Placement placement : placements) {
            blocks.add(new PartialBlockCatalogReport.PlacedBlock(
                    placement.pos().getX() + "," + placement.pos().getY() + "," + placement.pos().getZ(),
                    placement.type().name(),
                    placement.type().family().name()
            ));
        }
        return List.copyOf(blocks);
    }

    private static final class MutableFamilyCoverage {
        private int total;
        private int simple;
        private int mixed;
        private int complex;
        private int withFullBlockCombination;
    }
}
