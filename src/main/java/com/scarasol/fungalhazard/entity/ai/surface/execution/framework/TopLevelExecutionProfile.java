package com.scarasol.fungalhazard.entity.ai.surface.execution.framework;

import java.util.EnumSet;
import java.util.Set;

public record TopLevelExecutionProfile(
        String name,
        TopLevelExecutionTier tier,
        Set<TopLevelImplementationId> implementations
) {

    public TopLevelExecutionProfile {
        implementations = implementations.isEmpty()
                ? EnumSet.noneOf(TopLevelImplementationId.class)
                : EnumSet.copyOf(implementations);
    }
}
