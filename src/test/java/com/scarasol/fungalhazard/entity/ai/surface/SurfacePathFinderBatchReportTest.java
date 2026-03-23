package com.scarasol.fungalhazard.entity.ai.surface;

import com.scarasol.fungalhazard.entity.ai.surface.reference.inspired.NyfInspiredSurfacePathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.test.GeneratedSurfaceScenarioFactory;
import com.scarasol.fungalhazard.entity.ai.surface.test.SurfacePathScenario;
import com.scarasol.fungalhazard.entity.ai.surface.test.SurfacePathSimilarity;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SurfacePathFinderBatchReportTest {

    private final SurfacePathFinder candidate = new SurfaceAStarPathFinder();
    private final SurfacePathFinder reference = new NyfInspiredSurfacePathFinder();

    @Test
    void generatedScenariosReportSimilarityStats() {
        List<ScenarioResult> results = new ArrayList<>();
        List<String> mismatches = new ArrayList<>();
        int bothUnreachable = 0;

        for (SurfacePathScenario scenario : GeneratedSurfaceScenarioFactory.generateAll()) {
            List<SurfacePathNode> candidatePath = candidate.findPath(
                    scenario.world(),
                    scenario.startPos(),
                    scenario.startSide(),
                    scenario.goalPos(),
                    scenario.goalSide()
            );
            List<SurfacePathNode> referencePath = reference.findPath(
                    scenario.world(),
                    scenario.startPos(),
                    scenario.startSide(),
                    scenario.goalPos(),
                    scenario.goalSide()
            );

            if (candidatePath == null && referencePath == null) {
                bothUnreachable++;
                continue;
            }

            if (candidatePath == null || referencePath == null) {
                mismatches.add(scenario.name() + " candidate=" + (candidatePath != null) + " reference=" + (referencePath != null));
                continue;
            }

            double similarity = SurfacePathSimilarity.similarity(candidatePath, referencePath);
            results.add(new ScenarioResult(scenario.name(), similarity, candidatePath.size(), referencePath.size(), candidatePath, referencePath));
        }

        assertFalse(results.isEmpty(), "No generated scenarios produced comparable paths");

        double average = results.stream().mapToDouble(ScenarioResult::similarity).average().orElse(0.0D);
        ScenarioResult min = results.stream().min(Comparator.comparingDouble(ScenarioResult::similarity)).orElseThrow();
        ScenarioResult max = results.stream().max(Comparator.comparingDouble(ScenarioResult::similarity)).orElseThrow();

        System.out.println("Generated surface path scenarios (comparable): " + results.size());
        System.out.println("Generated surface path scenarios (both unreachable): " + bothUnreachable);
        System.out.println("Generated surface path scenarios (mismatched reachability): " + mismatches.size());
        System.out.println("Average similarity: " + average);
        System.out.println("Min similarity: " + min.similarity() + " scenario=" + min.name() + " candidateLen=" + min.candidateLength() + " referenceLen=" + min.referenceLength());
        System.out.println("Max similarity: " + max.similarity() + " scenario=" + max.name() + " candidateLen=" + max.candidateLength() + " referenceLen=" + max.referenceLength());

        mismatches.stream()
                .limit(10)
                .forEach(mismatch -> System.out.println("Reachability mismatch: " + mismatch));

        results.stream()
                .sorted(Comparator.comparingDouble(ScenarioResult::similarity))
                .limit(5)
                .forEach(result -> System.out.println(
                        "Low similarity case: " + result.name()
                                + " similarity=" + result.similarity()
                                + " candidateLen=" + result.candidateLength()
                                + " referenceLen=" + result.referenceLength()
                                + "\n  candidate=" + result.candidatePath()
                                + "\n  reference=" + result.referencePath()
                ));

        assertTrue(average >= 0.70D, () -> "Average similarity too low: " + average);
        assertTrue(min.similarity() >= 0.20D, () -> "Minimum similarity too low: " + min.similarity() + " in " + min.name());
        assertTrue(mismatches.size() <= 16, () -> "Too many reachability mismatches: " + mismatches.size());
    }

    private record ScenarioResult(
            String name,
            double similarity,
            int candidateLength,
            int referenceLength,
            List<SurfacePathNode> candidatePath,
            List<SurfacePathNode> referencePath
    ) {
    }
}
