package com.scarasol.fungalhazard.gametest;

import com.scarasol.fungalhazard.entity.ai.surface.casefile.SurfaceExecutionCaseStore;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionMetric;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionScenario;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionScenarioFamily;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionTier;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class SurfaceExecutionCaseGameTestSupport {

    private static final String FILE_EXTENSION = ".json";
    private static final String BUNDLED_ROOT = "data/fungal_hazard/surface_execution_cases/";
    private static final String BUNDLED_INDEX = BUNDLED_ROOT + "index.txt";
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
            return loadBundledCases();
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

    static List<String> bundledCaseNames() {
        ClassLoader classLoader = SurfaceExecutionCaseGameTestSupport.class.getClassLoader();
        InputStream indexStream = classLoader.getResourceAsStream(BUNDLED_INDEX);
        if (indexStream == null) {
            throw new IllegalStateException("missing bundled surface case index: " + BUNDLED_INDEX);
        }

        try (BufferedReader index = new BufferedReader(new InputStreamReader(indexStream, StandardCharsets.UTF_8))) {
            List<String> names = new ArrayList<>();
            for (String line : index.lines().toList()) {
                String fileName = line.trim();
                if (fileName.isEmpty() || fileName.startsWith("#")) {
                    continue;
                }
                if (!fileName.endsWith(FILE_EXTENSION)) {
                    throw new IllegalStateException("invalid bundled surface case entry: " + fileName);
                }
                String resourceName = BUNDLED_ROOT + fileName;
                if (classLoader.getResource(resourceName) == null) {
                    throw new IllegalStateException("missing bundled surface case: " + resourceName);
                }
                names.add(fileName.substring(0, fileName.length() - FILE_EXTENSION.length()));
            }
            if (names.isEmpty()) {
                throw new IllegalStateException("bundled surface case index is empty: " + BUNDLED_INDEX);
            }
            return List.copyOf(names);
        } catch (IOException exception) {
            throw new IllegalStateException("failed to read bundled surface case index", exception);
        }
    }

    private static List<SurfaceExecutionCaseStore.LoadedCase> loadBundledCases() {
        ClassLoader classLoader = SurfaceExecutionCaseGameTestSupport.class.getClassLoader();
        List<SurfaceExecutionCaseStore.LoadedCase> loaded = new ArrayList<>();
        for (String caseName : bundledCaseNames()) {
            String fileName = caseName + FILE_EXTENSION;
            String resourceName = BUNDLED_ROOT + fileName;
            try (InputStream caseStream = classLoader.getResourceAsStream(resourceName)) {
                if (caseStream == null) {
                    throw new IllegalStateException("missing bundled surface case: " + resourceName);
                }
                Path temporary = Files.createTempFile("fh-surface-case-", FILE_EXTENSION);
                try {
                    Files.copy(caseStream, temporary, StandardCopyOption.REPLACE_EXISTING);
                    SurfaceExecutionCaseStore.LoadedCase parsed = SurfaceExecutionCaseStore.load(temporary);
                    loaded.add(new SurfaceExecutionCaseStore.LoadedCase(
                            Path.of("bundled", fileName),
                            parsed.name(),
                            parsed.blocks(),
                            parsed.startPos(),
                            parsed.startSide(),
                            parsed.goalPos(),
                            parsed.goalSide()
                    ));
                } finally {
                    Files.deleteIfExists(temporary);
                }
            } catch (IOException exception) {
                throw new IllegalStateException("failed to load bundled surface case " + fileName, exception);
            }
        }
        return List.copyOf(loaded);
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
