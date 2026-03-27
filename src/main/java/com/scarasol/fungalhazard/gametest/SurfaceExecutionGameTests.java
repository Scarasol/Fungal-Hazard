package com.scarasol.fungalhazard.gametest;

import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionComparisonReport;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionBodyProfiles;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionHarness;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionHarnessScaffold;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionObservation;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionProfiles;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionScenarioCatalog;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionReportWriter;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionSpeedProfile;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionSpeedProfiles;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelImplementationId;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@GameTestHolder("fungal_hazard")
@PrefixGameTestTemplate(false)
public final class SurfaceExecutionGameTests {

    private static final String EMPTY_TEMPLATE = "bastion/treasure/big_air_full";
    private static final net.minecraft.core.BlockPos ORIGIN = new net.minecraft.core.BlockPos(8, 2, 8);

    private SurfaceExecutionGameTests() {
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution", timeoutTicks = 40)
    public static void topLevelFrameworkV1(GameTestHelper helper) {
        runFrameworkSmoke(helper, "v1", TopLevelExecutionHarnessScaffold.pendingReport(TopLevelExecutionProfiles.v1Comparison(), "default", TopLevelExecutionSpeedProfiles.DEFAULT));
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution", timeoutTicks = 40)
    public static void topLevelFrameworkV2(GameTestHelper helper) {
        runFrameworkSmoke(helper, "v2", TopLevelExecutionHarnessScaffold.pendingReport(TopLevelExecutionProfiles.v2Comparison(), "default", TopLevelExecutionSpeedProfiles.DEFAULT));
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution", timeoutTicks = 100)
    public static void topLevelOurV1SmallDefaultSpeed(GameTestHelper helper) {
        runOurV1Foundation(helper, "small", TopLevelExecutionBodyProfiles.SMALL, TopLevelExecutionSpeedProfiles.DEFAULT);
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution", timeoutTicks = 100)
    public static void topLevelOurV1SmallFastSpeed(GameTestHelper helper) {
        runOurV1Foundation(helper, "small", TopLevelExecutionBodyProfiles.SMALL, TopLevelExecutionSpeedProfiles.FAST);
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution", timeoutTicks = 100)
    public static void topLevelOurV1SmallExtremeSpeed(GameTestHelper helper) {
        runOurV1Foundation(helper, "small", TopLevelExecutionBodyProfiles.SMALL, TopLevelExecutionSpeedProfiles.EXTREME);
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution", timeoutTicks = 100)
    public static void topLevelOurV1DefaultDefaultSpeed(GameTestHelper helper) {
        runOurV1Foundation(helper, "default", TopLevelExecutionBodyProfiles.DEFAULT, TopLevelExecutionSpeedProfiles.DEFAULT);
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution", timeoutTicks = 100)
    public static void topLevelOurV1DefaultFastSpeed(GameTestHelper helper) {
        runOurV1Foundation(helper, "default", TopLevelExecutionBodyProfiles.DEFAULT, TopLevelExecutionSpeedProfiles.FAST);
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution", timeoutTicks = 100)
    public static void topLevelOurV1DefaultExtremeSpeed(GameTestHelper helper) {
        runOurV1Foundation(helper, "default", TopLevelExecutionBodyProfiles.DEFAULT, TopLevelExecutionSpeedProfiles.EXTREME);
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution", timeoutTicks = 100)
    public static void topLevelOurV1LargeDefaultSpeed(GameTestHelper helper) {
        runOurV1Foundation(helper, "large", TopLevelExecutionBodyProfiles.LARGE, TopLevelExecutionSpeedProfiles.DEFAULT);
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution", timeoutTicks = 100)
    public static void topLevelOurV1LargeFastSpeed(GameTestHelper helper) {
        runOurV1Foundation(helper, "large", TopLevelExecutionBodyProfiles.LARGE, TopLevelExecutionSpeedProfiles.FAST);
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution", timeoutTicks = 100)
    public static void topLevelOurV1LargeExtremeSpeed(GameTestHelper helper) {
        runOurV1Foundation(helper, "large", TopLevelExecutionBodyProfiles.LARGE, TopLevelExecutionSpeedProfiles.EXTREME);
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution", timeoutTicks = 120)
    public static void topLevelOurV2SmallDefaultSpeed(GameTestHelper helper) {
        runOurV2Enhanced(helper, "small", TopLevelExecutionBodyProfiles.SMALL, TopLevelExecutionSpeedProfiles.DEFAULT);
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution", timeoutTicks = 120)
    public static void topLevelOurV2SmallFastSpeed(GameTestHelper helper) {
        runOurV2Enhanced(helper, "small", TopLevelExecutionBodyProfiles.SMALL, TopLevelExecutionSpeedProfiles.FAST);
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution", timeoutTicks = 120)
    public static void topLevelOurV2SmallExtremeSpeed(GameTestHelper helper) {
        runOurV2Enhanced(helper, "small", TopLevelExecutionBodyProfiles.SMALL, TopLevelExecutionSpeedProfiles.EXTREME);
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution", timeoutTicks = 120)
    public static void topLevelOurV2DefaultDefaultSpeed(GameTestHelper helper) {
        runOurV2Enhanced(helper, "default", TopLevelExecutionBodyProfiles.DEFAULT, TopLevelExecutionSpeedProfiles.DEFAULT);
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution", timeoutTicks = 120)
    public static void topLevelOurV2DefaultFastSpeed(GameTestHelper helper) {
        runOurV2Enhanced(helper, "default", TopLevelExecutionBodyProfiles.DEFAULT, TopLevelExecutionSpeedProfiles.FAST);
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution", timeoutTicks = 120)
    public static void topLevelOurV2DefaultExtremeSpeed(GameTestHelper helper) {
        runOurV2Enhanced(helper, "default", TopLevelExecutionBodyProfiles.DEFAULT, TopLevelExecutionSpeedProfiles.EXTREME);
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution", timeoutTicks = 120)
    public static void topLevelOurV2LargeDefaultSpeed(GameTestHelper helper) {
        runOurV2Enhanced(helper, "large", TopLevelExecutionBodyProfiles.LARGE, TopLevelExecutionSpeedProfiles.DEFAULT);
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution", timeoutTicks = 120)
    public static void topLevelOurV2LargeFastSpeed(GameTestHelper helper) {
        runOurV2Enhanced(helper, "large", TopLevelExecutionBodyProfiles.LARGE, TopLevelExecutionSpeedProfiles.FAST);
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution", timeoutTicks = 120)
    public static void topLevelOurV2LargeExtremeSpeed(GameTestHelper helper) {
        runOurV2Enhanced(helper, "large", TopLevelExecutionBodyProfiles.LARGE, TopLevelExecutionSpeedProfiles.EXTREME);
    }

    private static void runFrameworkSmoke(GameTestHelper helper, String label, TopLevelExecutionComparisonReport report) {
        Path reportPath = TopLevelExecutionReportWriter.writeReport(
                Path.of("logs"),
                "surface-execution-gametest-framework-" + label,
                report
        );

        System.out.println("[GameTest] top-level framework " + label
                + " scenarios=" + report.scenarios().size()
                + " observations=" + report.observations().size()
                + " report=" + reportPath);

        helper.succeed();
    }

    private static void runOurV1Foundation(GameTestHelper helper,
                                           String bodyProfile,
                                           SurfaceTraversalBody body,
                                           TopLevelExecutionSpeedProfile speedProfile) {
        TopLevelExecutionComparisonReport report = TopLevelExecutionHarness.run(
                TopLevelExecutionProfiles.v1Comparison(),
                bodyProfile,
                speedProfile,
                List.of(new OurV1TopLevelGameTestAdapter(helper.getLevel(), helper.absolutePos(ORIGIN), bodyProfile, body))
        );

        Path reportPath = TopLevelExecutionReportWriter.writeReport(
                Path.of("logs"),
                "surface-execution-gametest-v1-" + bodyProfile + "-" + speedProfile.name(),
                report
        );

        List<TopLevelExecutionObservation> ours = report.observations().stream()
                .filter(observation -> observation.implementation() == TopLevelImplementationId.OUR_V1)
                .toList();
        long completed = ours.stream().filter(TopLevelExecutionObservation::completed).count();
        int expectedScenarioCount = TopLevelExecutionScenarioCatalog.forTier(TopLevelExecutionProfiles.v1Comparison().tier()).size();
        if (!Files.exists(reportPath)) {
            helper.fail("missing GameTest execution report: " + reportPath);
            return;
        }
        if (completed != expectedScenarioCount) {
            helper.fail("GameTest should complete all " + expectedScenarioCount + " v1 scenarios, got " + completed + " report=" + reportPath);
            return;
        }
        List<TopLevelExecutionObservation> incorrect = ours.stream()
                .filter(TopLevelExecutionObservation::completed)
                .filter(observation -> !observation.correct())
                .toList();
        if (!incorrect.isEmpty()) {
            helper.fail("GameTest result mismatch: "
                    + incorrect.stream()
                    .map(observation -> observation.scenarioName() + " -> " + observation.status() + " (" + observation.message() + ")")
                    .reduce((left, right) -> left + "; " + right)
                    .orElse("unknown")
                    + " report=" + reportPath);
            return;
        }

        System.out.println("[GameTest] top-level our-v1 body=" + bodyProfile
                + " speed=" + speedProfile.name()
                + " completed=" + completed
                + " passRate=" + report.implementationSummaries().get(TopLevelImplementationId.OUR_V1).passRate()
                + " failures=" + ours.stream()
                        .filter(observation -> observation.completed() && !observation.success())
                        .map(observation -> observation.scenarioName() + " -> " + observation.message())
                        .reduce((left, right) -> left + "; " + right)
                        .orElse("none")
                + " report=" + reportPath);
        helper.succeed();
    }

    private static void runOurV2Enhanced(GameTestHelper helper,
                                         String bodyProfile,
                                         SurfaceTraversalBody body,
                                         TopLevelExecutionSpeedProfile speedProfile) {
        TopLevelExecutionComparisonReport report = TopLevelExecutionHarness.run(
                TopLevelExecutionProfiles.v2Comparison(),
                bodyProfile,
                speedProfile,
                List.of(new OurV2TopLevelGameTestAdapter(helper.getLevel(), helper.absolutePos(ORIGIN), bodyProfile, body))
        );

        Path reportPath = TopLevelExecutionReportWriter.writeReport(
                Path.of("logs"),
                "surface-execution-gametest-v2-" + bodyProfile + "-" + speedProfile.name(),
                report
        );

        List<TopLevelExecutionObservation> ours = report.observations().stream()
                .filter(observation -> observation.implementation() == TopLevelImplementationId.OUR_V2)
                .toList();
        long completed = ours.stream().filter(TopLevelExecutionObservation::completed).count();
        int expectedScenarioCount = TopLevelExecutionScenarioCatalog.forTier(TopLevelExecutionProfiles.v2Comparison().tier()).size();
        if (!Files.exists(reportPath)) {
            helper.fail("missing GameTest execution report: " + reportPath);
            return;
        }
        if (completed != expectedScenarioCount) {
            helper.fail("GameTest should complete all " + expectedScenarioCount + " v2 scenarios, got " + completed + " report=" + reportPath);
            return;
        }
        List<TopLevelExecutionObservation> incorrect = ours.stream()
                .filter(TopLevelExecutionObservation::completed)
                .filter(observation -> !observation.correct())
                .toList();
        if (!incorrect.isEmpty()) {
            helper.fail("GameTest result mismatch: "
                    + incorrect.stream()
                    .map(observation -> observation.scenarioName() + " -> " + observation.status() + " (" + observation.message() + ")")
                    .reduce((left, right) -> left + "; " + right)
                    .orElse("unknown")
                    + " report=" + reportPath);
            return;
        }

        System.out.println("[GameTest] top-level our-v2 body=" + bodyProfile
                + " speed=" + speedProfile.name()
                + " completed=" + completed
                + " passRate=" + report.implementationSummaries().get(TopLevelImplementationId.OUR_V2).passRate()
                + " failures=" + ours.stream()
                        .filter(observation -> observation.completed() && !observation.success())
                        .map(observation -> observation.scenarioName() + " -> " + observation.message())
                        .reduce((left, right) -> left + "; " + right)
                        .orElse("none")
                + " report=" + reportPath);
        helper.succeed();
    }
}
