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
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelImplementationId;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionBodyProfiles;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.OurV1TopLevelExecutionAdapter;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.OurV2TopLevelExecutionAdapter;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SurfaceTopLevelExecutionV1Test {

    @Test
    void v1FoundationProfileRunsOurFollowerAcrossBodySizesAndSpeedProfiles() throws Exception {
        List<String> failures = new ArrayList<>();

        for (TopLevelExecutionSpeedProfile speedProfile : TopLevelExecutionSpeedProfiles.all()) {
            failures.addAll(assertV1FoundationProfile("small", ExecutionBodyProfiles.SMALL_BODY, speedProfile));
            failures.addAll(assertV1FoundationProfile("default", ExecutionBodyProfiles.DEFAULT_BODY, speedProfile));
            failures.addAll(assertV1FoundationProfile("large", ExecutionBodyProfiles.LARGE_BODY, speedProfile));
        }

        assertTrue(failures.isEmpty(), () -> String.join(System.lineSeparator() + System.lineSeparator(), failures));
    }

    @Test
    void v2ProfileStillProducesComparableReportWithoutLosingFrameworkSlots() throws Exception {
        TopLevelExecutionComparisonReport report = TopLevelExecutionHarness.run(
                TopLevelExecutionProfiles.v2Comparison(),
                "default",
                TopLevelExecutionSpeedProfiles.DEFAULT,
                List.of(
                        new OurV1TopLevelExecutionAdapter("default", ExecutionBodyProfiles.DEFAULT_BODY),
                        new OurV2TopLevelExecutionAdapter("default", ExecutionBodyProfiles.DEFAULT_BODY)
                )
        );

        Path path = TopLevelExecutionReportWriter.writeReport(
                Path.of("build", "test-artifacts", "execution"),
                "top-level-v2-default-" + TopLevelExecutionSpeedProfiles.DEFAULT.name(),
                report
        );

        assertTrue(Files.exists(path));
        assertTrue(report.scenarios().size() > TopLevelExecutionScenarioCatalog.forTier(TopLevelExecutionProfiles.v1Comparison().tier()).size());
        assertTrue(report.observations().stream()
                .filter(observation -> observation.implementation() == TopLevelImplementationId.OUR_V2)
                .anyMatch(TopLevelExecutionObservation::completed));
        assertTrue(report.observations().stream()
                .filter(observation -> observation.implementation() == TopLevelImplementationId.NYF)
                .allMatch(observation -> observation.status() == TopLevelExecutionObservationStatus.NOT_IMPLEMENTED));
    }

    private static List<String> assertV1FoundationProfile(String bodyName,
                                                          com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody body,
                                                          TopLevelExecutionSpeedProfile speedProfile) throws Exception {
        TopLevelExecutionProfile profile = TopLevelExecutionProfiles.v1Comparison();
        TopLevelExecutionComparisonReport report = TopLevelExecutionHarness.run(
                profile,
                bodyName,
                speedProfile,
                List.of(new OurV1TopLevelExecutionAdapter(bodyName, body))
        );
        Path reportPath = TopLevelExecutionReportWriter.writeReport(
                Path.of("build", "test-artifacts", "execution"),
                "top-level-v1-" + bodyName + "-" + speedProfile.name(),
                report
        );

        List<String> failures = new ArrayList<>();
        if (!Files.exists(reportPath)) {
            failures.add("missing top-level v1 report: " + reportPath);
            return failures;
        }

        List<TopLevelExecutionObservation> ours = report.observations().stream()
                .filter(observation -> observation.implementation() == TopLevelImplementationId.OUR_V1)
                .toList();
        List<TopLevelExecutionObservation> completed = ours.stream()
                .filter(TopLevelExecutionObservation::completed)
                .toList();
        int expectedScenarioCount = TopLevelExecutionScenarioCatalog.forTier(profile.tier()).size();
        if (completed.size() != expectedScenarioCount) {
            failures.add(bodyName + "/" + speedProfile.name()
                    + " should complete all " + expectedScenarioCount
                    + " v1 foundation scenarios, got " + completed.size());
        }
        for (TopLevelExecutionObservation observation : completed) {
            TopLevelExecutionObservationStatus expectedStatus = toObservationStatus(
                    TopLevelExecutionReferenceAnswers.expectedV1Foundation(bodyName, observation.scenarioName())
            );
            if (observation.status() != expectedStatus) {
                failures.add(bodyName + "/" + speedProfile.name()
                        + " expected " + observation.scenarioName() + " to be " + expectedStatus
                        + " but got " + observation.status()
                        + (observation.message().isEmpty() ? "" : " (" + observation.message() + ")"));
            }
        }
        if (ours.stream().anyMatch(observation -> observation.status() == TopLevelExecutionObservationStatus.NOT_IMPLEMENTED)) {
            failures.add(bodyName + "/" + speedProfile.name() + " should not leave any v1 foundation scenario unwired");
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
