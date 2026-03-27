package com.scarasol.fungalhazard.entity.ai.surface.execution.framework;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class TopLevelExecutionHarness {

    private TopLevelExecutionHarness() {
    }

    public static TopLevelExecutionComparisonReport run(TopLevelExecutionProfile profile,
                                                        String bodyProfile,
                                                        TopLevelExecutionSpeedProfile speedProfile,
                                                        List<TopLevelExecutionAdapter> adapters) {
        return run(profile, bodyProfile, speedProfile, TopLevelExecutionScenarioCatalog.forTier(profile.tier()), adapters);
    }

    public static TopLevelExecutionComparisonReport run(TopLevelExecutionProfile profile,
                                                        String bodyProfile,
                                                        TopLevelExecutionSpeedProfile speedProfile,
                                                        List<TopLevelExecutionScenario> scenarios,
                                                        List<TopLevelExecutionAdapter> adapters) {
        Map<TopLevelImplementationId, TopLevelExecutionAdapter> adapterMap = new EnumMap<>(TopLevelImplementationId.class);
        for (TopLevelExecutionAdapter adapter : adapters) {
            adapterMap.put(adapter.implementationId(), adapter);
        }

        List<TopLevelExecutionObservation> observations = new ArrayList<>();
        for (TopLevelImplementationId implementation : profile.implementations()) {
            TopLevelExecutionAdapter adapter = adapterMap.get(implementation);
            for (TopLevelExecutionScenario scenario : scenarios) {
                observations.add(adapter == null
                        ? TopLevelExecutionObservation.pending(implementation, profile.name(), bodyProfile, speedProfile.name(), speedProfile.stepDistancePerTick(), scenario.name())
                        : adapter.observe(profile, bodyProfile, speedProfile, scenario));
            }
        }
        return new TopLevelExecutionComparisonReport(profile, bodyProfile, speedProfile.name(), speedProfile.stepDistancePerTick(), scenarios, observations);
    }
}
