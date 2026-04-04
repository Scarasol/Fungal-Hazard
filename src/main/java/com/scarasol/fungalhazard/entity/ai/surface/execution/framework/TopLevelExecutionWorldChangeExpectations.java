package com.scarasol.fungalhazard.entity.ai.surface.execution.framework;

public final class TopLevelExecutionWorldChangeExpectations {

    private TopLevelExecutionWorldChangeExpectations() {
    }

    public static String validate(TopLevelExecutionObservation observation) {
        return switch (observation.scenarioName()) {
            case "top_v2_auto_world_change_short_detour_replan" ->
                    requirePassedWithRecoveryAndReplan(observation, "auto short detour replan");
            case "top_v2_auto_world_change_requires_replan" ->
                    requirePassedWithRecoveryAndReplan(observation, "auto branch detour replan");
            case "top_v2_auto_world_change_no_solution" ->
                    requireFailed(observation, "auto no-solution world change");
            case "top_v2_auto_world_change_false_alarm_guard" ->
                    requirePassedWithoutRecovery(observation, "auto false-alarm guard");
            default -> null;
        };
    }

    private static String requirePassedWithRecoveryAndReplan(TopLevelExecutionObservation observation,
                                                             String label) {
        if (observation.status() != TopLevelExecutionObservationStatus.PASSED) {
            return label + " should pass but got " + observation.status();
        }
        if (observation.recoveryCount() < 1) {
            return label + " should record at least one recovery, got " + observation.recoveryCount();
        }
        if (observation.replanCount() < 1) {
            return label + " should record at least one replan, got " + observation.replanCount();
        }
        return null;
    }

    private static String requirePassedWithoutRecovery(TopLevelExecutionObservation observation,
                                                       String label) {
        if (observation.status() != TopLevelExecutionObservationStatus.PASSED) {
            return label + " should pass but got " + observation.status();
        }
        if (observation.recoveryCount() != 0) {
            return label + " should not recover, got recoveryCount=" + observation.recoveryCount();
        }
        if (observation.replanCount() != 0) {
            return label + " should not replan, got replanCount=" + observation.replanCount();
        }
        return null;
    }

    private static String requireFailed(TopLevelExecutionObservation observation, String label) {
        return observation.status() == TopLevelExecutionObservationStatus.FAILED
                ? null
                : label + " should fail but got " + observation.status();
    }
}
