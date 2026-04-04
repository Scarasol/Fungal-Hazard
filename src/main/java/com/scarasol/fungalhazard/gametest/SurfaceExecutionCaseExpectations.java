package com.scarasol.fungalhazard.gametest;

import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionObservation;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionObservationStatus;

import javax.annotation.Nullable;
import java.util.Map;

final class SurfaceExecutionCaseExpectations {

    private static final Map<String, Map<String, Boolean>> EXPECTED = Map.of(
            "case2", Map.of("small", true, "default", true, "large", false),
            "case3", Map.of("small", true, "default", true, "large", true),
            "case4", Map.of("small", true, "default", true, "large", false),
            "case5", Map.of("small", true, "default", true, "large", true),
            "case6", Map.of("small", true, "default", true, "large", true),
            "case7", Map.of("small", true, "default", true, "large", true),
            "case8", Map.of("small", true, "default", true, "large", true),
            "case9", Map.of("small", true, "default", false, "large", false),
            "case11", Map.of("small", true, "default", true)
    );

    private SurfaceExecutionCaseExpectations() {
    }

    @Nullable
    static Boolean expectedSuccess(String scenarioName, String bodyProfile) {
        Map<String, Boolean> byBody = EXPECTED.get(scenarioName);
        if (byBody == null) {
            return null;
        }
        return byBody.get(bodyProfile);
    }

    static boolean isConstrained(String scenarioName) {
        return EXPECTED.containsKey(scenarioName);
    }

    static boolean isCorrect(String scenarioName,
                             String bodyProfile,
                             TopLevelExecutionObservationStatus status) {
        Boolean expected = expectedSuccess(scenarioName, bodyProfile);
        if (expected == null) {
            return true;
        }
        return expected.booleanValue() == (status == TopLevelExecutionObservationStatus.PASSED);
    }

    @Nullable
    static String validate(TopLevelExecutionObservation observation) {
        Boolean expected = expectedSuccess(observation.scenarioName(), observation.bodyProfile());
        if (expected == null) {
            return null;
        }
        boolean actual = observation.status() == TopLevelExecutionObservationStatus.PASSED;
        if (expected.booleanValue() == actual) {
            return null;
        }
        return observation.scenarioName()
                + "[" + observation.bodyProfile() + "] expected "
                + (expected ? "PASS" : "FAIL")
                + " but got " + observation.status();
    }
}
