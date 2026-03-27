package com.scarasol.fungalhazard.entity.ai.surface.execution.framework;

public record TopLevelExecutionSpeedProfile(
        String name,
        double stepDistancePerTick,
        String description
) {

    public TopLevelExecutionSpeedProfile {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name cannot be blank");
        }
        if (stepDistancePerTick <= 0.0D) {
            throw new IllegalArgumentException("stepDistancePerTick must be positive");
        }
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("description cannot be blank");
        }
    }
}
