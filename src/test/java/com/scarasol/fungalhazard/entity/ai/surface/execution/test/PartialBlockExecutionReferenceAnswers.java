package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import java.util.Map;

public final class PartialBlockExecutionReferenceAnswers {

    private static final Map<String, ScenarioExpectation> OVERRIDES = Map.of(
            "negative_slab_stair_full_choke", ScenarioExpectation.byBody(
                    ExpectedStatus.PASSED,
                    ExpectedStatus.FAILED,
                    ExpectedStatus.FAILED
            ),
            "negative_all_partials_overconstrained_atrium", ScenarioExpectation.byBody(
                    ExpectedStatus.PASSED,
                    ExpectedStatus.FAILED,
                    ExpectedStatus.FAILED
            )
    );

    private PartialBlockExecutionReferenceAnswers() {
    }

    public static ExpectedStatus expected(String bodyName, PartialBlockScenario scenario) {
        ScenarioExpectation override = OVERRIDES.get(scenario.name());
        if (override != null) {
            return override.forBody(bodyName);
        }
        return scenario.isPositive() ? ExpectedStatus.PASSED : ExpectedStatus.FAILED;
    }

    public enum ExpectedStatus {
        PASSED,
        FAILED
    }

    private record ScenarioExpectation(ExpectedStatus small, ExpectedStatus defaultBody, ExpectedStatus large) {
        private static ScenarioExpectation byBody(ExpectedStatus small, ExpectedStatus defaultBody, ExpectedStatus large) {
            return new ScenarioExpectation(small, defaultBody, large);
        }

        private ExpectedStatus forBody(String bodyName) {
            return switch (bodyName) {
                case "small" -> small;
                case "default" -> defaultBody;
                case "large" -> large;
                default -> throw new IllegalArgumentException("Unknown execution-ready body profile: " + bodyName);
            };
        }
    }
}
