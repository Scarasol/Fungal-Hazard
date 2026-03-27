package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class PartialBlockSemanticRunner {

    private PartialBlockSemanticRunner() {
    }

    public static PartialBlockSemanticReport run(PartialBlockSemanticOracle oracle,
                                                 List<PartialBlockScenario> scenarios) {
        int successful = 0;
        Map<PartialBlockCoverageTag, Integer> tagCoverage = new EnumMap<>(PartialBlockCoverageTag.class);
        List<PartialBlockSemanticReport.ScenarioResult> results = new ArrayList<>();

        for (PartialBlockScenario scenario : scenarios) {
            PartialBlockSemanticOracle.ValidationResult validation = oracle.validate(scenario);
            if (validation.valid()) {
                successful++;
            }
            for (PartialBlockCoverageTag tag : scenario.coverageTags()) {
                tagCoverage.merge(tag, 1, Integer::sum);
            }
            results.add(new PartialBlockSemanticReport.ScenarioResult(
                    scenario.name(),
                    scenario.complexity(),
                    scenario.expectation(),
                    scenario.coverageTags().stream().map(Enum::name).sorted().toList(),
                    validation.valid(),
                    validation.message()
            ));
        }

        return new PartialBlockSemanticReport(
                scenarios.size(),
                successful,
                Map.copyOf(tagCoverage),
                List.copyOf(results)
        );
    }
}
