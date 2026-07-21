package com.scarasol.fungalhazard.gametest;

import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionObservation;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionObservationStatus;

import javax.annotation.Nullable;
import java.util.Map;

final class SurfaceExecutionCaseExpectations {

    private static final Map<String, Map<String, Boolean>> EXPECTED = Map.ofEntries(
            Map.entry("case2", Map.of("small", true, "default", true, "large", false)),
            Map.entry("case3", Map.of("small", true, "default", true, "large", true)),
            Map.entry("case4", Map.of("small", true, "default", true, "large", false)),
            Map.entry("case5", Map.of("small", true, "default", true, "large", true)),
            Map.entry("case6", Map.of("small", true, "default", true, "large", true)),
            Map.entry("case7", Map.of("small", true, "default", true, "large", true)),
            Map.entry("case8", Map.of("small", true, "default", true, "large", true)),
            Map.entry("case9", Map.of("small", true, "default", false, "large", false)),
            Map.entry("case11", Map.of("small", true, "default", true)),
            Map.entry("case14", Map.of("small", true, "default", true, "large", true)),
            Map.entry("case15", Map.of("small", true, "default", true)),
            Map.entry("case16", Map.of("small", true, "default", true, "large", true)),
            Map.entry("case17", Map.of("small", true, "default", true, "large", true)),
            Map.entry("case18", Map.of("small", true, "default", true)),
            Map.entry("case19", Map.of("small", true, "default", true)),
            Map.entry("case20", Map.of("small", true, "default", true)),
            Map.entry("case21", Map.of("small", true, "default", true, "large", true))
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
            return false;
        }
        return expected.booleanValue() == (status == TopLevelExecutionObservationStatus.PASSED);
    }

    @Nullable
    static String validate(TopLevelExecutionObservation observation) {
        if (observation.staticRecoveryOrReplanAttempted()) {
            return observation.scenarioName()
                    + "[" + observation.bodyProfile() + "] static execution must not recover or replan"
                    + " but got recovery=" + observation.recoveryCount()
                    + " replan=" + observation.replanCount()
                    + " recoveryAttempts=" + observation.recoveryAttemptCount()
                    + " replanAttempts=" + observation.replanAttemptCount();
        }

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
