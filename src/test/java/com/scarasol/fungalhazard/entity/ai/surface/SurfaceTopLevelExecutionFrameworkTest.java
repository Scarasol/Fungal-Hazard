package com.scarasol.fungalhazard.entity.ai.surface;

import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionComparisonReport;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionHarnessScaffold;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionProfiles;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionReportWriter;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionScenarioCatalog;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionScenarioFamily;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionSpeedProfiles;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionTier;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelImplementationId;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SurfaceTopLevelExecutionFrameworkTest {

    @Test
    void topLevelProfilesCoverExpectedFamiliesAndImplementationSlots() {
        List<com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionScenario> v1 = TopLevelExecutionScenarioCatalog.forTier(TopLevelExecutionTier.V1_FOUNDATION);
        List<com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionScenario> v2 = TopLevelExecutionScenarioCatalog.forTier(TopLevelExecutionTier.V2_ENHANCED);

        assertTrue(v2.size() > v1.size(), "v2 should include more top-level scenarios than v1");
        assertTrue(v1.stream().noneMatch(scenario -> scenario.family() == TopLevelExecutionScenarioFamily.INNER_CORNER));
        assertTrue(v2.stream().anyMatch(scenario -> scenario.family() == TopLevelExecutionScenarioFamily.INNER_CORNER));
        assertTrue(v2.stream().anyMatch(scenario -> scenario.family() == TopLevelExecutionScenarioFamily.WORLD_CHANGE));
        assertTrue(v2.stream().anyMatch(scenario -> scenario.family() == TopLevelExecutionScenarioFamily.RECOVERY));

        EnumSet<TopLevelImplementationId> expected = EnumSet.of(
                TopLevelImplementationId.OUR_V1,
                TopLevelImplementationId.OUR_V2,
                TopLevelImplementationId.NYF
        );
        assertEquals(expected, TopLevelExecutionProfiles.v1Comparison().implementations());
        assertEquals(expected, TopLevelExecutionProfiles.v2Comparison().implementations());
    }

    @Test
    void topLevelFrameworkWritesComparablePendingReports() throws Exception {
        TopLevelExecutionComparisonReport v1Report = TopLevelExecutionHarnessScaffold.pendingReport(
                TopLevelExecutionProfiles.v1Comparison(),
                "default",
                TopLevelExecutionSpeedProfiles.DEFAULT
        );
        TopLevelExecutionComparisonReport v2Report = TopLevelExecutionHarnessScaffold.pendingReport(
                TopLevelExecutionProfiles.v2Comparison(),
                "default",
                TopLevelExecutionSpeedProfiles.DEFAULT
        );

        Path root = Path.of("build", "test-artifacts", "execution");
        Path v1Path = TopLevelExecutionReportWriter.writeReport(root, "top-level-framework-v1", v1Report);
        Path v2Path = TopLevelExecutionReportWriter.writeReport(root, "top-level-framework-v2", v2Report);

        assertTrue(Files.exists(v1Path));
        assertTrue(Files.exists(v2Path));
        assertEquals(
                TopLevelExecutionProfiles.v1Comparison().implementations().size() * v1Report.scenarios().size(),
                v1Report.observations().size()
        );
        assertEquals(
                TopLevelExecutionProfiles.v2Comparison().implementations().size() * v2Report.scenarios().size(),
                v2Report.observations().size()
        );
        assertTrue(v2Report.observations().size() > v1Report.observations().size());
    }
}
