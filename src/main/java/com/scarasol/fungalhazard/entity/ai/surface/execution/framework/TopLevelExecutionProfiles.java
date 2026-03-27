package com.scarasol.fungalhazard.entity.ai.surface.execution.framework;

import java.util.EnumSet;
import java.util.List;

public final class TopLevelExecutionProfiles {

    private static final EnumSet<TopLevelImplementationId> IMPLEMENTATIONS = EnumSet.of(
            TopLevelImplementationId.OUR_V1,
            TopLevelImplementationId.OUR_V2,
            TopLevelImplementationId.NYF
    );

    private TopLevelExecutionProfiles() {
    }

    public static TopLevelExecutionProfile v1Comparison() {
        return new TopLevelExecutionProfile("top-level-v1-comparison", TopLevelExecutionTier.V1_FOUNDATION, IMPLEMENTATIONS);
    }

    public static TopLevelExecutionProfile v2Comparison() {
        return new TopLevelExecutionProfile("top-level-v2-comparison", TopLevelExecutionTier.V2_ENHANCED, IMPLEMENTATIONS);
    }

    public static List<TopLevelExecutionProfile> all() {
        return List.of(v1Comparison(), v2Comparison());
    }
}
