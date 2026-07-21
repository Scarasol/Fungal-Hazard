package com.scarasol.fungalhazard.gametest;

import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionDiagnostics;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionObservation;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionObservationStatus;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelImplementationId;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class SurfaceExecutionCaseExpectationsTest {

    @Test
    void unverifiedOutcomeIsNotReportedAsCorrect() {
        assertFalse(SurfaceExecutionCaseExpectations.isCorrect(
                "case1",
                "small",
                TopLevelExecutionObservationStatus.PASSED
        ));
    }

    @Test
    void staticCaseRejectsRecoveryAndReplanEvenWhenOutcomeMatches() {
        String failure = SurfaceExecutionCaseExpectations.validate(observation(
                "case2",
                "small",
                TopLevelExecutionObservationStatus.PASSED,
                1,
                1
        ));

        assertNotNull(failure);
    }

    @Test
    void matchingStaticOutcomeWithoutRecoveryIsHealthy() {
        String failure = SurfaceExecutionCaseExpectations.validate(observation(
                "case2",
                "small",
                TopLevelExecutionObservationStatus.PASSED,
                0,
                0
        ));

        assertNull(failure);
    }

    @Test
    void staticCaseRejectsAnUnsuccessfulReplanAttempt() {
        TopLevelExecutionDiagnostics diagnostics = TopLevelExecutionDiagnostics.empty()
                .withExecutionTrace(List.of("replan-start anchor=(0,0,0):down goal=(1,0,0):down"));
        String failure = SurfaceExecutionCaseExpectations.validate(observation(
                "case3",
                "large",
                TopLevelExecutionObservationStatus.PASSED,
                0,
                0,
                diagnostics
        ));

        assertNotNull(failure);
    }

    @Test
    void recordsUserVerifiedBodyAwareAndCeilingUnderpassAnswers() {
        assertEquals(Boolean.TRUE, SurfaceExecutionCaseExpectations.expectedSuccess("case14", "large"));
        assertEquals(Boolean.TRUE, SurfaceExecutionCaseExpectations.expectedSuccess("case16", "large"));
        assertEquals(Boolean.TRUE, SurfaceExecutionCaseExpectations.expectedSuccess("case17", "large"));
        assertEquals(Boolean.TRUE, SurfaceExecutionCaseExpectations.expectedSuccess("case21", "large"));
        assertEquals(Boolean.TRUE, SurfaceExecutionCaseExpectations.expectedSuccess("case20", "default"));
        assertNull(SurfaceExecutionCaseExpectations.expectedSuccess("case20", "large"));
    }

    private static TopLevelExecutionObservation observation(String scenario,
                                                             String body,
                                                             TopLevelExecutionObservationStatus status,
                                                             int recoveryCount,
                                                             int replanCount) {
        return observation(
                scenario,
                body,
                status,
                recoveryCount,
                replanCount,
                TopLevelExecutionDiagnostics.empty()
        );
    }

    private static TopLevelExecutionObservation observation(String scenario,
                                                             String body,
                                                             TopLevelExecutionObservationStatus status,
                                                             int recoveryCount,
                                                             int replanCount,
                                                             TopLevelExecutionDiagnostics diagnostics) {
        boolean success = status == TopLevelExecutionObservationStatus.PASSED;
        return new TopLevelExecutionObservation(
                TopLevelImplementationId.OUR_V2,
                "test",
                body,
                "default",
                0.1D,
                scenario,
                status,
                success,
                false,
                true,
                0L,
                0,
                0,
                0,
                0.0D,
                0,
                0,
                recoveryCount,
                replanCount,
                "",
                diagnostics
        );
    }
}
