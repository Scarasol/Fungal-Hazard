package com.scarasol.fungalhazard.gametest;

import com.scarasol.fungalhazard.entity.ai.surface.casefile.SurfaceExecutionCaseStore;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionMetric;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionScenario;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionScenarioFamily;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionTier;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class SurfaceExecutionCaseGameTestSupport {

    private static final String INCLUDE_INSPECTION_CASES_PROPERTY = "fh.gametest.inspectionCases";
    private static final String INCLUDE_INSPECTION_CASES_ENV = "FH_GAMETEST_INSPECTION_CASES";
    private static final String USE_LOCAL_CASES_PROPERTY = "fh.gametest.localCases";
    private static final String USE_LOCAL_CASES_ENV = "FH_GAMETEST_LOCAL_CASES";

    private SurfaceExecutionCaseGameTestSupport() {
    }

    static List<SurfaceExecutionCaseStore.LoadedCase> loadCases() {
        boolean useLocalCases = Boolean.getBoolean(USE_LOCAL_CASES_PROPERTY)
                || Boolean.parseBoolean(System.getenv(USE_LOCAL_CASES_ENV));
        if (!useLocalCases) {
            return SurfaceExecutionCaseStore.loadBundled();
        }

        boolean includeInspectionCases = Boolean.getBoolean(INCLUDE_INSPECTION_CASES_PROPERTY)
                || Boolean.parseBoolean(System.getenv(INCLUDE_INSPECTION_CASES_ENV));
        List<SurfaceExecutionCaseStore.LoadedCase> localCases = SurfaceExecutionCaseStore.loadMatching(path -> {
            String fileName = path.getFileName().toString();
            return includeInspectionCases || fileName.matches("case\\d+\\.json");
        });
        if (localCases.isEmpty()) {
            throw new IllegalStateException("local surface case mode selected but no cases were found in "
                    + SurfaceExecutionCaseStore.caseDirectory().toAbsolutePath());
        }
        return localCases;
    }

    static Map<String, TopLevelGameTestFixture> toFixtures(List<SurfaceExecutionCaseStore.LoadedCase> cases) {
        Map<String, TopLevelGameTestFixture> fixtures = new LinkedHashMap<>();
        for (SurfaceExecutionCaseStore.LoadedCase loadedCase : cases) {
            List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
            for (SurfaceExecutionCaseStore.PlacedBlock block : loadedCase.blocks()) {
                placements.add(TopLevelGameTestFixture.block(
                        block.relativePos().getX(),
                        block.relativePos().getY(),
                        block.relativePos().getZ(),
                        block.state()
                ));
            }

            fixtures.put(loadedCase.name(), new TopLevelGameTestFixture(
                    loadedCase.name(),
                    placements,
                    loadedCase.startPos(),
                    loadedCase.startSide(),
                    loadedCase.goalPos(),
                    loadedCase.goalSide(),
                    List.of(),
                    List.of()
            ));
        }
        return Map.copyOf(fixtures);
    }

    static List<TopLevelExecutionScenario> toScenarios(List<SurfaceExecutionCaseStore.LoadedCase> cases,
                                                       TopLevelExecutionTier minimumTier) {
        List<TopLevelExecutionScenario> scenarios = new ArrayList<>();
        for (SurfaceExecutionCaseStore.LoadedCase loadedCase : cases) {
            scenarios.add(new TopLevelExecutionScenario(
                    loadedCase.name(),
                    TopLevelExecutionScenarioFamily.USER_CASE,
                    minimumTier,
                    true,
                    "user-case:" + loadedCase.path().getFileName(),
                    "Loaded from " + loadedCase.path(),
                    EnumSet.noneOf(TopLevelExecutionMetric.class)
            ));
        }
        return List.copyOf(scenarios);
    }
}
