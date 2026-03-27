package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

public enum ExecutionCapabilityTier {
    V1_FOUNDATION,
    V2_ENHANCED;

    public boolean includes(ExecutionCapabilityTier requiredTier) {
        return this.ordinal() >= requiredTier.ordinal();
    }
}
