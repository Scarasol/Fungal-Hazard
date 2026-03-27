package com.scarasol.fungalhazard.entity.ai.surface.execution.framework;

import java.util.EnumSet;
import java.util.Set;

public record TopLevelExecutionScenario(
        String name,
        TopLevelExecutionScenarioFamily family,
        TopLevelExecutionTier minimumTier,
        boolean requiresGameTest,
        String sourceKey,
        String description,
        Set<TopLevelExecutionMetric> requiredMetrics
) {

    public TopLevelExecutionScenario {
        requiredMetrics = requiredMetrics.isEmpty()
                ? EnumSet.noneOf(TopLevelExecutionMetric.class)
                : EnumSet.copyOf(requiredMetrics);
    }

    public boolean isIncludedIn(TopLevelExecutionTier tier) {
        return tier.ordinal() >= minimumTier.ordinal();
    }
}
