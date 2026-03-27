package com.scarasol.fungalhazard.entity.ai.surface;

import com.scarasol.fungalhazard.entity.ai.surface.execution.LocalTransitionResolver;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceEdgeValidator;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionBodyProfiles;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionTransitionScenario;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionTransitionScenarioFactory;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionTestArtifactWriter;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionTransitionMatrixReport;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionTransitionMatrixRunner;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SurfaceExecutionTransitionOracleTest {

    private static final LocalTransitionResolver RESOLVER = new LocalTransitionResolver();
    private static final SurfaceEdgeValidator VALIDATOR = new SurfaceEdgeValidator();

    @Test
    void transitionMatrixMatchesExpectedFeasibilityAcrossBodySizes() {
        assertTransitionMatrix("small", ExecutionBodyProfiles.SMALL_BODY);
        assertTransitionMatrix("default", ExecutionBodyProfiles.DEFAULT_BODY);
        assertTransitionMatrix("large", ExecutionBodyProfiles.LARGE_BODY);
    }

    private void assertTransitionMatrix(String bodyName, com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody body) {
        List<ExecutionTransitionScenario> scenarios = ExecutionTransitionScenarioFactory.createAll(body);
        ExecutionTransitionMatrixReport report = ExecutionTransitionMatrixRunner.run(RESOLVER, VALIDATOR, scenarios);
        Path artifactPath = ExecutionTestArtifactWriter.writeTransitionMatrixReport(report, "transition-matrix-" + bodyName);

        assertEquals(scenarios.size(), report.successfulScenarios(),
                () -> "Transition matrix mismatches for " + bodyName + ". artifact=" + artifactPath + " failures=" + report.failures());
        assertTrue(report.successRate() >= 1.0D);
    }
}
