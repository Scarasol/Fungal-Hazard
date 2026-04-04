package com.scarasol.fungalhazard.entity.ai.surface;

import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionComparisonReport;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionHarness;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionObservation;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionObservationStatus;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionProfile;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionProfiles;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionReferenceAnswers;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionReportWriter;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionScenarioCatalog;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionSpeedProfile;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionSpeedProfiles;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionBodyRoutingExpectations;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelImplementationId;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionWorldChangeExpectations;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionBodyProfiles;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.OurV2TopLevelExecutionAdapter;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SurfaceTopLevelExecutionV2Test {

    @Test
    void v2EnhancedProfileRunsOurV2AcrossBodySizesAndSpeedProfiles() throws Exception {
        List<String> failures = new ArrayList<>();

        for (TopLevelExecutionSpeedProfile speedProfile : TopLevelExecutionSpeedProfiles.all()) {
            failures.addAll(assertV2EnhancedProfile("small", ExecutionBodyProfiles.SMALL_BODY, speedProfile));
            failures.addAll(assertV2EnhancedProfile("default", ExecutionBodyProfiles.DEFAULT_BODY, speedProfile));
            failures.addAll(assertV2EnhancedProfile("large", ExecutionBodyProfiles.LARGE_BODY, speedProfile));
        }

        assertTrue(failures.isEmpty(), () -> String.join(System.lineSeparator() + System.lineSeparator(), failures));
    }

    private static List<String> assertV2EnhancedProfile(String bodyName,
                                                        com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody body,
                                                        TopLevelExecutionSpeedProfile speedProfile) throws Exception {
        TopLevelExecutionProfile profile = TopLevelExecutionProfiles.v2Comparison();
        TopLevelExecutionComparisonReport report = TopLevelExecutionHarness.run(
                profile,
                bodyName,
                speedProfile,
                List.of(new OurV2TopLevelExecutionAdapter(bodyName, body))
        );
        Path reportPath = TopLevelExecutionReportWriter.writeReport(
                Path.of("build", "test-artifacts", "execution"),
                "top-level-v2-" + bodyName + "-" + speedProfile.name(),
                report
        );

        List<String> failures = new ArrayList<>();
        if (!Files.exists(reportPath)) {
            failures.add("missing top-level v2 report: " + reportPath);
            return failures;
        }

        List<TopLevelExecutionObservation> ours = report.observations().stream()
                .filter(observation -> observation.implementation() == TopLevelImplementationId.OUR_V2)
                .toList();
        List<TopLevelExecutionObservation> completed = ours.stream()
                .filter(TopLevelExecutionObservation::completed)
                .toList();
        int expectedScenarioCount = TopLevelExecutionScenarioCatalog.forTier(profile.tier()).size();
        if (completed.size() != expectedScenarioCount) {
            failures.add(bodyName + "/" + speedProfile.name()
                    + " should complete all " + expectedScenarioCount
                    + " v2 enhanced scenarios, got " + completed.size());
        }
        for (TopLevelExecutionObservation observation : completed) {
            TopLevelExecutionObservationStatus expectedStatus = toObservationStatus(
                    TopLevelExecutionReferenceAnswers.expectedV2Enhanced(bodyName, observation.scenarioName())
            );
            if (observation.status() != expectedStatus) {
                failures.add(bodyName + "/" + speedProfile.name()
                        + " expected " + observation.scenarioName() + " to be " + expectedStatus
                        + " but got " + observation.status()
                        + (observation.message().isEmpty() ? "" : " (" + observation.message() + ")"));
            }
            String worldChangeFailure = TopLevelExecutionWorldChangeExpectations.validate(observation);
            if (worldChangeFailure != null) {
                failures.add(bodyName + "/" + speedProfile.name()
                        + " expected clear world-change behavior for " + observation.scenarioName()
                        + " but " + worldChangeFailure
                        + (observation.message().isEmpty() ? "" : " (" + observation.message() + ")"));
            }
            String bodyRoutingFailure = TopLevelExecutionBodyRoutingExpectations.validate(observation);
            if (bodyRoutingFailure != null) {
                failures.add(bodyName + "/" + speedProfile.name()
                        + " expected clear body-routing behavior for " + observation.scenarioName()
                        + " but " + bodyRoutingFailure
                        + (observation.message().isEmpty() ? "" : " (" + observation.message() + ")"));
            }
        }
        if (ours.stream().anyMatch(observation -> observation.status() == TopLevelExecutionObservationStatus.NOT_IMPLEMENTED)) {
            failures.add(bodyName + "/" + speedProfile.name() + " should not leave any v2 enhanced scenario unwired");
        }
        if (report.observations().stream()
                .filter(observation -> observation.implementation() == TopLevelImplementationId.NYF)
                .anyMatch(TopLevelExecutionObservation::completed)) {
            failures.add(bodyName + "/" + speedProfile.name() + " should not complete NYF observations yet");
        }

        return failures;
    }

    private static TopLevelExecutionObservationStatus toObservationStatus(TopLevelExecutionReferenceAnswers.ExpectedStatus expectedStatus) {
        return expectedStatus == TopLevelExecutionReferenceAnswers.ExpectedStatus.PASSED
                ? TopLevelExecutionObservationStatus.PASSED
                : TopLevelExecutionObservationStatus.FAILED;
    }
}
