package com.scarasol.fungalhazard.entity.ai.surface.execution.framework;

import java.util.List;

public final class TopLevelExecutionSpeedProfiles {

    // Aligned with vanilla spider MOVEMENT_SPEED = 0.30.
    public static final TopLevelExecutionSpeedProfile DEFAULT =
            new TopLevelExecutionSpeedProfile("default", 0.30D, "vanilla spider baseline speed");

    // Approximate Speed II style pressure (+40% over vanilla baseline).
    public static final TopLevelExecutionSpeedProfile FAST =
            new TopLevelExecutionSpeedProfile("fast", 0.42D, "buffed spider speed pressure");

    // High-speed stress profile for large movement buffs.
    public static final TopLevelExecutionSpeedProfile EXTREME =
            new TopLevelExecutionSpeedProfile("extreme", 0.60D, "extreme buffed spider stress speed");

    private TopLevelExecutionSpeedProfiles() {
    }

    public static List<TopLevelExecutionSpeedProfile> all() {
        return List.of(DEFAULT, FAST, EXTREME);
    }
}
