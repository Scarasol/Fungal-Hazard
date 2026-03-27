package com.scarasol.fungalhazard.entity.ai.surface.execution.framework;

import java.util.ArrayList;
import java.util.List;

public final class TopLevelExecutionHarnessScaffold {

    private TopLevelExecutionHarnessScaffold() {
    }

    public static TopLevelExecutionComparisonReport pendingReport(TopLevelExecutionProfile profile,
                                                                  String bodyProfile,
                                                                  TopLevelExecutionSpeedProfile speedProfile) {
        List<TopLevelExecutionScenario> scenarios = TopLevelExecutionScenarioCatalog.forTier(profile.tier());
        List<TopLevelExecutionObservation> observations = new ArrayList<>();
        for (TopLevelImplementationId implementation : profile.implementations()) {
            for (TopLevelExecutionScenario scenario : scenarios) {
                observations.add(TopLevelExecutionObservation.pending(
                        implementation,
                        profile.name(),
                        bodyProfile,
                        speedProfile.name(),
                        speedProfile.stepDistancePerTick(),
                        scenario.name()
                ));
            }
        }
        return new TopLevelExecutionComparisonReport(
                profile,
                bodyProfile,
                speedProfile.name(),
                speedProfile.stepDistancePerTick(),
                scenarios,
                observations
        );
    }
}
