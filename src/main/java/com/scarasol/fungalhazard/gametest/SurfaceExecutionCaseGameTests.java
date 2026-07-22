package com.scarasol.fungalhazard.gametest;

import com.scarasol.fungalhazard.entity.ai.surface.casefile.SurfaceExecutionCaseStore;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerConfig;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionBodyProfiles;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionComparisonReport;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionHarness;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionObservation;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionProfile;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionReportWriter;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionSpeedProfiles;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionTier;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelImplementationId;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

@GameTestHolder("fungal_hazard")
@PrefixGameTestTemplate(false)
public final class SurfaceExecutionCaseGameTests {

    private static final String EMPTY_TEMPLATE = "bastion/treasure/big_air_full";
    private static final BlockPos ORIGIN = new BlockPos(8, 2, 8);

    private SurfaceExecutionCaseGameTests() {
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution_cases", timeoutTicks = 200)
    public static void userCasesOurV1Small(GameTestHelper helper) {
        runCaseBatch(helper, "small", TopLevelExecutionBodyProfiles.SMALL, TopLevelImplementationId.OUR_V1, SurfacePathFollowerConfig.v1Default());
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution_cases", timeoutTicks = 200)
    public static void userCasesOurV1Default(GameTestHelper helper) {
        runCaseBatch(helper, "default", TopLevelExecutionBodyProfiles.DEFAULT, TopLevelImplementationId.OUR_V1, SurfacePathFollowerConfig.v1Default());
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution_cases", timeoutTicks = 200)
    public static void userCasesOurV1Large(GameTestHelper helper) {
        runCaseBatch(helper, "large", TopLevelExecutionBodyProfiles.LARGE, TopLevelImplementationId.OUR_V1, SurfacePathFollowerConfig.v1Default());
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution_cases", timeoutTicks = 200)
    public static void userCasesOurV2Small(GameTestHelper helper) {
        runCaseBatch(helper, "small", TopLevelExecutionBodyProfiles.SMALL, TopLevelImplementationId.OUR_V2, SurfacePathFollowerConfig.v2Default());
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution_cases", timeoutTicks = 200)
    public static void userCasesOurV2Default(GameTestHelper helper) {
        runCaseBatch(helper, "default", TopLevelExecutionBodyProfiles.DEFAULT, TopLevelImplementationId.OUR_V2, SurfacePathFollowerConfig.v2Default());
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution_cases", timeoutTicks = 200)
    public static void userCasesOurV2Large(GameTestHelper helper) {
        runCaseBatch(helper, "large", TopLevelExecutionBodyProfiles.LARGE, TopLevelImplementationId.OUR_V2, SurfacePathFollowerConfig.v2Default());
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution_cases", timeoutTicks = 200)
    public static void userCasesNyfSmall(GameTestHelper helper) {
        runCaseBatch(helper, "small", TopLevelExecutionBodyProfiles.SMALL, TopLevelImplementationId.NYF, SurfacePathFollowerConfig.v2Default());
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution_cases", timeoutTicks = 200)
    public static void userCasesNyfDefault(GameTestHelper helper) {
        runCaseBatch(helper, "default", TopLevelExecutionBodyProfiles.DEFAULT, TopLevelImplementationId.NYF, SurfacePathFollowerConfig.v2Default());
    }

    @GameTest(templateNamespace = "minecraft", template = EMPTY_TEMPLATE, batch = "surface_execution_cases", timeoutTicks = 200)
    public static void userCasesNyfLarge(GameTestHelper helper) {
        runCaseBatch(helper, "large", TopLevelExecutionBodyProfiles.LARGE, TopLevelImplementationId.NYF, SurfacePathFollowerConfig.v2Default());
    }

    private static void runCaseBatch(GameTestHelper helper,
                                     String bodyProfile,
                                     SurfaceTraversalBody body,
                                     TopLevelImplementationId implementationId,
                                     SurfacePathFollowerConfig followerConfig) {
        List<SurfaceExecutionCaseStore.LoadedCase> cases = SurfaceExecutionCaseGameTestSupport.loadCases();
        List<com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionScenario> scenarios =
                SurfaceExecutionCaseGameTestSupport.toScenarios(cases, implementationId == TopLevelImplementationId.OUR_V1
                        ? TopLevelExecutionTier.V1_FOUNDATION
                        : TopLevelExecutionTier.V2_ENHANCED);
        Map<String, TopLevelGameTestFixture> fixtures = SurfaceExecutionCaseGameTestSupport.toFixtures(cases);

        TopLevelExecutionProfile profile = new TopLevelExecutionProfile(
                "top-level-user-cases-" + implementationId.name().toLowerCase(),
                implementationId == TopLevelImplementationId.OUR_V1 ? TopLevelExecutionTier.V1_FOUNDATION : TopLevelExecutionTier.V2_ENHANCED,
                EnumSet.of(implementationId)
        );

        TopLevelExecutionComparisonReport report = TopLevelExecutionHarness.run(
                profile,
                bodyProfile,
                TopLevelExecutionSpeedProfiles.DEFAULT,
                scenarios,
                List.of(new SurfaceExecutionCaseGameTestAdapter(
                        implementationId,
                        helper.getLevel(),
                        helper.absolutePos(ORIGIN),
                        bodyProfile,
                        body,
                        followerConfig,
                        fixtures
                ))
        );

        Path reportPath = TopLevelExecutionReportWriter.writeReport(
                Path.of("logs"),
                "surface-execution-cases-gametest-" + implementationId.name().toLowerCase() + "-" + bodyProfile,
                report
        );

        if (!Files.exists(reportPath)) {
            helper.fail("missing user-case report: " + reportPath);
            return;
        }

        List<TopLevelExecutionObservation> observations = report.observations().stream()
                .filter(observation -> observation.implementation() == implementationId)
                .toList();
        long completed = observations.stream().filter(TopLevelExecutionObservation::completed).count();
        if (completed != scenarios.size()) {
            helper.fail("user-case batch incomplete: " + completed + "/" + scenarios.size() + " report=" + reportPath);
            return;
        }

        List<String> incorrect = observations.stream()
                .filter(observation -> implementationId == TopLevelImplementationId.OUR_V2)
                .map(SurfaceExecutionCaseExpectations::validate)
                .filter(message -> message != null && !message.isBlank())
                .toList();
        if (!incorrect.isEmpty()) {
            helper.fail("user-case expectation mismatch: " + String.join("; ", incorrect) + " report=" + reportPath);
            return;
        }

        System.out.println("[GameTest] user cases implementation=" + implementationId.name()
                + " body=" + bodyProfile
                + " cases=" + scenarios.size()
                + " passes=" + observations.stream().filter(TopLevelExecutionObservation::success).count()
                + " failures=" + observations.stream()
                        .filter(observation -> observation.completed() && !observation.success())
                        .map(observation -> observation.scenarioName() + " -> " + observation.message())
                        .reduce((left, right) -> left + "; " + right)
                        .orElse("none")
                + " report=" + reportPath);
        helper.succeed();
    }
}
