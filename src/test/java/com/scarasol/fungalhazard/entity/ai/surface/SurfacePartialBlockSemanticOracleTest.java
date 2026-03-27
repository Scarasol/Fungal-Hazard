package com.scarasol.fungalhazard.entity.ai.surface;

import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionTestArtifactWriter;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.PartialBlockScenarioFactory;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.PartialBlockSemanticOracle;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.PartialBlockSemanticReport;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.PartialBlockSemanticRunner;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SurfacePartialBlockSemanticOracleTest {

    private static final PartialBlockSemanticOracle ORACLE = new PartialBlockSemanticOracle();

    @Test
    void partialBlockCatalogTagsMatchShapeSemanticFeatures() {
        PartialBlockSemanticReport report = PartialBlockSemanticRunner.run(
                ORACLE,
                PartialBlockScenarioFactory.generateAll()
        );
        Path artifactPath = ExecutionTestArtifactWriter.writePartialBlockSemanticReport(report);
        assertEquals(report.totalScenarios(), report.successfulScenarios(),
                () -> artifactPath + System.lineSeparator()
                        + report.formatSummary() + System.lineSeparator()
                        + report.failures());
    }
}
