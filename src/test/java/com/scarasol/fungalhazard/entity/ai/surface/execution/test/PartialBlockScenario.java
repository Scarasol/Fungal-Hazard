package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.EnumSet;
import java.util.Set;

public record PartialBlockScenario(
        String name,
        PartialBlockScenarioComplexity complexity,
        PartialBlockExpectation expectation,
        String intent,
        ShapeGridWorldView world,
        BlockPos startPos,
        Direction startSide,
        BlockPos goalPos,
        Direction goalSide,
        Set<PartialBlockFamily> families,
        Set<PartialBlockCoverageTag> coverageTags
) {

    public static PartialBlockScenario create(String name,
                                              PartialBlockScenarioComplexity complexity,
                                              PartialBlockExpectation expectation,
                                              String intent,
                                              ShapeGridWorldView world,
                                              BlockPos startPos,
                                              Direction startSide,
                                              BlockPos goalPos,
                                              Direction goalSide,
                                              PartialBlockCoverageTag... coverageTags) {
        EnumSet<PartialBlockFamily> families = EnumSet.noneOf(PartialBlockFamily.class);
        families.addAll(world.families());
        EnumSet<PartialBlockCoverageTag> tags = EnumSet.noneOf(PartialBlockCoverageTag.class);
        for (PartialBlockCoverageTag coverageTag : coverageTags) {
            tags.add(coverageTag);
        }
        return new PartialBlockScenario(
                name,
                complexity,
                expectation,
                intent,
                world,
                startPos,
                startSide,
                goalPos,
                goalSide,
                Set.copyOf(families),
                Set.copyOf(tags)
        );
    }

    public boolean includesFamily(PartialBlockFamily family) {
        return families.contains(family);
    }

    public boolean hasFullBlockCombination() {
        return families.contains(PartialBlockFamily.FULL_BLOCK) && partialFamilyCount() > 0;
    }

    public int partialFamilyCount() {
        int count = 0;
        for (PartialBlockFamily family : families) {
            if (family != PartialBlockFamily.FULL_BLOCK) {
                count++;
            }
        }
        return count;
    }

    public boolean hasCoverageTag(PartialBlockCoverageTag tag) {
        return coverageTags.contains(tag);
    }

    public boolean isPositive() {
        return expectation == PartialBlockExpectation.POSITIVE;
    }

    public boolean isNegative() {
        return expectation == PartialBlockExpectation.NEGATIVE;
    }
}
