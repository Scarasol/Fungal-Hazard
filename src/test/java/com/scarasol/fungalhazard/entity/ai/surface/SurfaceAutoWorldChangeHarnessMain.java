package com.scarasol.fungalhazard.entity.ai.surface;

import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionComparisonReport;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionHarness;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionObservation;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionObservationStatus;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionProfile;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionProfiles;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionReferenceAnswers;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionReportWriter;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionScenario;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionScenarioCatalog;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionSpeedProfile;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionSpeedProfiles;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionWorldChangeExpectations;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionBodyProfiles;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.OurV2TopLevelExecutionAdapter;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class SurfaceAutoWorldChangeHarnessMain {

    private static final Set<String> AUTO_WORLD_CHANGE_SCENARIOS = Set.of(
            "top_v2_auto_world_change_short_detour_replan",
            "top_v2_auto_world_change_requires_replan",
            "top_v2_auto_world_change_no_solution",
            "top_v2_auto_world_change_false_alarm_guard"
    );

    private SurfaceAutoWorldChangeHarnessMain() {
    }

    public static void main(String[] args) throws Exception {
        TopLevelExecutionProfile profile = TopLevelExecutionProfiles.v2Comparison();
        List<TopLevelExecutionScenario> scenarios = TopLevelExecutionScenarioCatalog.forTier(profile.tier()).stream()
                .filter(scenario -> AUTO_WORLD_CHANGE_SCENARIOS.contains(scenario.name()))
                .toList();

        List<String> failures = new ArrayList<>();
        runForBody(profile, scenarios, "small", ExecutionBodyProfiles.SMALL_BODY, failures);
        runForBody(profile, scenarios, "default", ExecutionBodyProfiles.DEFAULT_BODY, failures);
        runForBody(profile, scenarios, "large", ExecutionBodyProfiles.LARGE_BODY, failures);

        if (!failures.isEmpty()) {
            System.err.println("AUTO WORLD-CHANGE HARNESS FAILURES:");
            failures.forEach(System.err::println);
            System.exit(1);
        }

        System.out.println("AUTO WORLD-CHANGE HARNESS PASSED");
    }

    private static void runForBody(TopLevelExecutionProfile profile,
                                   List<TopLevelExecutionScenario> scenarios,
                                   String bodyName,
                                   SurfaceTraversalBody body,
                                   List<String> failures) throws Exception {
        for (TopLevelExecutionSpeedProfile speedProfile : TopLevelExecutionSpeedProfiles.all()) {
            TopLevelExecutionComparisonReport report = TopLevelExecutionHarness.run(
                    profile,
                    bodyName,
                    speedProfile,
                    scenarios,
                    List.of(new OurV2TopLevelExecutionAdapter(bodyName, body))
            );
            Path reportPath = TopLevelExecutionReportWriter.writeReport(
                    Path.of("build", "test-artifacts", "execution"),
                    "auto-world-change-v2-" + bodyName + "-" + speedProfile.name(),
                    report
            );

            List<TopLevelExecutionObservation> observations = report.observations();
            for (TopLevelExecutionObservation observation : observations) {
                TopLevelExecutionObservationStatus expectedStatus = toObservationStatus(
                        TopLevelExecutionReferenceAnswers.expectedV2Enhanced(bodyName, observation.scenarioName())
                );
                if (observation.status() != expectedStatus) {
                    failures.add(bodyName + "/" + speedProfile.name() + " expected "
                            + observation.scenarioName() + " -> " + expectedStatus
                            + " but got " + observation.status()
                            + " report=" + reportPath);
                }
                String behaviorFailure = TopLevelExecutionWorldChangeExpectations.validate(observation);
                if (behaviorFailure != null) {
                    failures.add(bodyName + "/" + speedProfile.name() + " "
                            + observation.scenarioName() + " -> " + behaviorFailure
                            + " report=" + reportPath);
                }
            }
        }
    }

    private static TopLevelExecutionObservationStatus toObservationStatus(TopLevelExecutionReferenceAnswers.ExpectedStatus expectedStatus) {
        return expectedStatus == TopLevelExecutionReferenceAnswers.ExpectedStatus.PASSED
                ? TopLevelExecutionObservationStatus.PASSED
                : TopLevelExecutionObservationStatus.FAILED;
    }
}
