package com.scarasol.fungalhazard.entity.ai.surface.execution.framework;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TopLevelExecutionComparisonReportTest {

    @Test
    void correctnessRateOnlyUsesObservationsWithVerifiedExpectations() {
        TopLevelExecutionComparisonReport report = new TopLevelExecutionComparisonReport(
                new TopLevelExecutionProfile(
                        "test",
                        TopLevelExecutionTier.V2_ENHANCED,
                        EnumSet.of(TopLevelImplementationId.OUR_V2)
                ),
                "large",
                "default",
                0.1D,
                List.of(),
                List.of(observation("verified", true, true), observation("unverified", false, false))
        );

        TopLevelExecutionComparisonReport.ImplementationSummary summary =
                report.implementationSummaries().get(TopLevelImplementationId.OUR_V2);

        assertEquals(1, summary.evaluatedObservations());
        assertEquals(1, summary.correctObservations());
        assertEquals(1.0D, summary.correctnessRate());
    }

    private static TopLevelExecutionObservation observation(String scenario,
                                                             boolean correct,
                                                             boolean correctnessEvaluated) {
        return new TopLevelExecutionObservation(
                TopLevelImplementationId.OUR_V2,
                "test",
                "large",
                "default",
                0.1D,
                scenario,
                TopLevelExecutionObservationStatus.PASSED,
                true,
                correct,
                correctnessEvaluated,
                1L,
                1,
                1,
                1,
                0.1D,
                0,
                0,
                0,
                0,
                "",
                TopLevelExecutionDiagnostics.empty()
        );
    }
}
