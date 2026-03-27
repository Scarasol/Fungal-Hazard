package com.scarasol.fungalhazard.entity.ai.surface.execution.framework;

public interface TopLevelExecutionAdapter {

    TopLevelImplementationId implementationId();

    TopLevelExecutionObservation observe(TopLevelExecutionProfile profile,
                                         String bodyProfile,
                                         TopLevelExecutionSpeedProfile speedProfile,
                                         TopLevelExecutionScenario scenario);
}
