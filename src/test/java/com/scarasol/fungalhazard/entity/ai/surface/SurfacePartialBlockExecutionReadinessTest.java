package com.scarasol.fungalhazard.entity.ai.surface;

import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathExecutionAnalyzer;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionBodyProfiles;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionTestArtifactWriter;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.PartialBlockExecutionReport;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.PartialBlockExecutionRunner;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.PartialBlockExecutionScenarioFactory;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.PartialBlockScenario;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SurfacePartialBlockExecutionReadinessTest {

    private static final List<PartialBlockScenario> SCENARIOS = PartialBlockExecutionScenarioFactory.generateAll();

    private final SurfacePathFinder candidate = new SurfaceAStarPathFinder();
    private final SurfacePathExecutionAnalyzer analyzer = new SurfacePathExecutionAnalyzer();

    @Test
    void partialBlockExecutionPassesAcrossBodySizes() {
        List<String> failures = new ArrayList<>();
        collectBodyFailures("small", ExecutionBodyProfiles.SMALL_BODY, failures);
        collectBodyFailures("default", ExecutionBodyProfiles.DEFAULT_BODY, failures);
        collectBodyFailures("large", ExecutionBodyProfiles.LARGE_BODY, failures);
        assertTrue(failures.isEmpty(), () -> String.join(System.lineSeparator() + System.lineSeparator(), failures));
    }

    private void collectBodyFailures(String bodyName,
                                     com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody body,
                                     List<String> failures) {
        PartialBlockExecutionReport report = PartialBlockExecutionRunner.run(bodyName, body, candidate, analyzer, SCENARIOS);
        Path artifactPath = ExecutionTestArtifactWriter.writePartialBlockExecutionReport(report);
        if (report.totalScenarios() != report.successfulScenarios()) {
            failures.add(artifactPath + System.lineSeparator()
                    + report.formatSummary() + System.lineSeparator()
                    + report.formatFamilyBreakdown() + System.lineSeparator()
                    + report.failures());
        }
    }
}
