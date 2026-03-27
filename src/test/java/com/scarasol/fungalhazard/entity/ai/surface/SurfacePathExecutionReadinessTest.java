package com.scarasol.fungalhazard.entity.ai.surface;

import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionCapabilityTier;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionReadinessProfile;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionReadinessProfiles;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionReadinessReport;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionReadinessRunner;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionScenarioFamily;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionTestArtifactWriter;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathExecutionAnalyzer;
import com.scarasol.fungalhazard.entity.ai.surface.test.GeneratedSurfaceScenarioFactory;
import com.scarasol.fungalhazard.entity.ai.surface.test.SurfacePathScenario;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SurfacePathExecutionReadinessTest {

    private static final List<SurfacePathScenario> GENERATED_SCENARIOS = GeneratedSurfaceScenarioFactory.generateAll();

    private final SurfacePathFinder candidate = new SurfaceAStarPathFinder();
    private final SurfacePathExecutionAnalyzer analyzer = new SurfacePathExecutionAnalyzer();

    @Test
    void v1FoundationProfilesMeetExecutionBaselineAcrossBodySizes() {
        assertProfiles(List.of(
                ExecutionReadinessProfiles.v1FoundationSmall(),
                ExecutionReadinessProfiles.v1FoundationDefault(),
                ExecutionReadinessProfiles.v1FoundationLarge()
        ));
    }

    @Test
    void v2EnhancedProfilesMeetExpandedExecutionBaselineAcrossBodySizes() {
        assertProfiles(List.of(
                ExecutionReadinessProfiles.v2EnhancedSmall(),
                ExecutionReadinessProfiles.v2EnhancedDefault(),
                ExecutionReadinessProfiles.v2EnhancedLarge()
        ));
    }

    @Test
    void v1AndV2ProfilesProduceComparableReportsForEachBodySize() {
        assertComparable(ExecutionReadinessProfiles.v1FoundationSmall(), ExecutionReadinessProfiles.v2EnhancedSmall());
        assertComparable(ExecutionReadinessProfiles.v1FoundationDefault(), ExecutionReadinessProfiles.v2EnhancedDefault());
        assertComparable(ExecutionReadinessProfiles.v1FoundationLarge(), ExecutionReadinessProfiles.v2EnhancedLarge());
    }

    private ExecutionReadinessReport runProfile(ExecutionReadinessProfile profile) {
        return ExecutionReadinessRunner.run(profile, candidate, analyzer, GENERATED_SCENARIOS);
    }

    private void assertProfiles(List<ExecutionReadinessProfile> profiles) {
        List<String> failures = new ArrayList<>();
        for (ExecutionReadinessProfile profile : profiles) {
            ExecutionReadinessReport report = runProfile(profile);
            Path artifactPath = ExecutionTestArtifactWriter.writeReadinessReport(report);
            if (report.successRate() < report.profile().minimumSuccessRate()) {
                failures.add(artifactPath + System.lineSeparator()
                        + report.formatSummary() + System.lineSeparator()
                        + report.formatFamilyBreakdown() + System.lineSeparator()
                        + report.failures());
            }
            if (profile.targetTier() == ExecutionCapabilityTier.V2_ENHANCED
                    && !report.familySummaries().containsKey(ExecutionScenarioFamily.INNER_CORNER)) {
                failures.add(profile.name() + " should include inner-corner coverage");
            }
        }
        assertTrue(failures.isEmpty(), () -> String.join(System.lineSeparator() + System.lineSeparator(), failures));
    }

    private void assertComparable(ExecutionReadinessProfile v1Profile, ExecutionReadinessProfile v2Profile) {
        ExecutionReadinessReport v1Report = runProfile(v1Profile);
        ExecutionReadinessReport v2Report = runProfile(v2Profile);

        System.out.println(v1Report.formatSummary());
        System.out.println(v1Report.formatFamilyBreakdown());
        System.out.println(v2Report.formatSummary());
        System.out.println(v2Report.formatFamilyBreakdown());

        assertTrue(v2Report.totalScenarios() > v1Report.totalScenarios(),
                () -> v2Profile.name() + " should cover more scenarios than " + v1Profile.name());
        assertTrue(v2Report.profile().targetTier() == ExecutionCapabilityTier.V2_ENHANCED);
        assertTrue(v1Report.profile().targetTier() == ExecutionCapabilityTier.V1_FOUNDATION);
    }
}
