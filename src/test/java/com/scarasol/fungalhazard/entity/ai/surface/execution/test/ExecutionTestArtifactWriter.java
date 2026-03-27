package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Iterator;
import java.util.Map;

public final class ExecutionTestArtifactWriter {

    private static final Path ROOT = Path.of("build", "test-artifacts", "execution");

    private ExecutionTestArtifactWriter() {
    }

    public static Path writeReadinessReport(ExecutionReadinessReport report) {
        Path path = ROOT.resolve("readiness-" + sanitize(report.profile().name()) + ".json");
        write(path, readinessJson(report));
        return path;
    }

    public static Path writeTransitionMatrixReport(ExecutionTransitionMatrixReport report) {
        return writeTransitionMatrixReport(report, "transition-matrix");
    }

    public static Path writeTransitionMatrixReport(ExecutionTransitionMatrixReport report, String name) {
        Path path = ROOT.resolve(sanitize(name) + ".json");
        write(path, transitionMatrixJson(report));
        return path;
    }

    public static Path writePartialBlockCatalogReport(PartialBlockCatalogReport report) {
        Path path = ROOT.resolve("partial-block-catalog.json");
        write(path, partialBlockCatalogJson(report));
        return path;
    }

    public static Path writePartialBlockSemanticReport(PartialBlockSemanticReport report) {
        Path path = ROOT.resolve("partial-block-semantic.json");
        write(path, partialBlockSemanticJson(report));
        return path;
    }

    public static Path writePartialBlockExecutionReport(PartialBlockExecutionReport report) {
        Path path = ROOT.resolve("partial-block-execution-" + sanitize(report.bodyName()) + ".json");
        write(path, partialBlockExecutionJson(report));
        return path;
    }

    private static void write(Path path, String json) {
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, json, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to write execution test artifact " + path, exception);
        }
    }

    private static String readinessJson(ExecutionReadinessReport report) {
        StringBuilder builder = new StringBuilder();
        builder.append("{\n");
        field(builder, 1, "kind", "execution-readiness", true);
        field(builder, 1, "generatedAt", Instant.now().toString(), true);
        builder.append(indent(1)).append("\"profile\": {\n");
        field(builder, 2, "name", report.profile().name(), true);
        field(builder, 2, "targetTier", report.profile().targetTier().name(), true);
        builder.append(indent(2)).append("\"body\": {\n");
        numberField(builder, 3, "width", report.profile().body().width(), true);
        numberField(builder, 3, "height", report.profile().body().height(), false);
        builder.append(indent(2)).append("},\n");
        numberField(builder, 2, "minimumSuccessRate", report.profile().minimumSuccessRate(), false);
        builder.append(indent(1)).append("},\n");
        builder.append(indent(1)).append("\"summary\": {\n");
        numberField(builder, 2, "totalScenarios", report.totalScenarios(), true);
        numberField(builder, 2, "successfulScenarios", report.successfulScenarios(), true);
        numberField(builder, 2, "successRate", report.successRate(), false);
        builder.append(indent(1)).append("},\n");
        builder.append(indent(1)).append("\"families\": [\n");
        Iterator<Map.Entry<ExecutionScenarioFamily, ExecutionReadinessReport.FamilySummary>> familyIterator = report.familySummaries().entrySet().iterator();
        while (familyIterator.hasNext()) {
            Map.Entry<ExecutionScenarioFamily, ExecutionReadinessReport.FamilySummary> entry = familyIterator.next();
            builder.append(indent(2)).append("{\n");
            field(builder, 3, "family", entry.getKey().name(), true);
            numberField(builder, 3, "total", entry.getValue().total(), true);
            numberField(builder, 3, "successful", entry.getValue().successful(), true);
            numberField(builder, 3, "successRate", entry.getValue().successRate(), false);
            builder.append(indent(2)).append("}");
            if (familyIterator.hasNext()) {
                builder.append(',');
            }
            builder.append('\n');
        }
        builder.append(indent(1)).append("],\n");
        builder.append(indent(1)).append("\"scenarios\": [\n");
        Iterator<ExecutionReadinessReport.ScenarioResult> scenarioIterator = report.scenarioResults().iterator();
        while (scenarioIterator.hasNext()) {
            ExecutionReadinessReport.ScenarioResult scenario = scenarioIterator.next();
            builder.append(indent(2)).append("{\n");
            field(builder, 3, "name", scenario.scenarioName(), true);
            field(builder, 3, "family", scenario.family().name(), true);
            field(builder, 3, "tier", scenario.capabilityTier().name(), true);
            booleanField(builder, 3, "pathFound", scenario.pathFound(), true);
            booleanField(builder, 3, "valid", scenario.valid(), true);
            numberField(builder, 3, "failedEdgeIndex", scenario.failedEdgeIndex(), true);
            numberField(builder, 3, "planCount", scenario.planCount(), true);
            field(builder, 3, "lastPlanKind", scenario.lastPlanKind(), true);
            field(builder, 3, "lastPlanTrace", scenario.lastPlanTrace(), true);
            field(builder, 3, "pathSignature", scenario.pathSignature(), true);
            field(builder, 3, "message", scenario.message(), false);
            builder.append(indent(2)).append("}");
            if (scenarioIterator.hasNext()) {
                builder.append(',');
            }
            builder.append('\n');
        }
        builder.append(indent(1)).append("],\n");
        stringArrayField(builder, 1, "failures", report.failures(), false);
        builder.append("}\n");
        return builder.toString();
    }

    private static String transitionMatrixJson(ExecutionTransitionMatrixReport report) {
        StringBuilder builder = new StringBuilder();
        builder.append("{\n");
        field(builder, 1, "kind", "execution-transition-matrix", true);
        field(builder, 1, "generatedAt", Instant.now().toString(), true);
        builder.append(indent(1)).append("\"summary\": {\n");
        numberField(builder, 2, "totalScenarios", report.totalScenarios(), true);
        numberField(builder, 2, "successfulScenarios", report.successfulScenarios(), true);
        numberField(builder, 2, "successRate", report.successRate(), false);
        builder.append(indent(1)).append("},\n");
        builder.append(indent(1)).append("\"families\": [\n");
        Iterator<Map.Entry<ExecutionScenarioFamily, ExecutionReadinessReport.FamilySummary>> familyIterator = report.familySummaries().entrySet().iterator();
        while (familyIterator.hasNext()) {
            Map.Entry<ExecutionScenarioFamily, ExecutionReadinessReport.FamilySummary> entry = familyIterator.next();
            builder.append(indent(2)).append("{\n");
            field(builder, 3, "family", entry.getKey().name(), true);
            numberField(builder, 3, "total", entry.getValue().total(), true);
            numberField(builder, 3, "successful", entry.getValue().successful(), true);
            numberField(builder, 3, "successRate", entry.getValue().successRate(), false);
            builder.append(indent(2)).append("}");
            if (familyIterator.hasNext()) {
                builder.append(',');
            }
            builder.append('\n');
        }
        builder.append(indent(1)).append("],\n");
        builder.append(indent(1)).append("\"scenarios\": [\n");
        Iterator<ExecutionTransitionMatrixReport.ScenarioResult> scenarioIterator = report.scenarioResults().iterator();
        while (scenarioIterator.hasNext()) {
            ExecutionTransitionMatrixReport.ScenarioResult scenario = scenarioIterator.next();
            builder.append(indent(2)).append("{\n");
            field(builder, 3, "name", scenario.scenarioName(), true);
            field(builder, 3, "family", scenario.family().name(), true);
            field(builder, 3, "tier", scenario.capabilityTier().name(), true);
            booleanField(builder, 3, "planFound", scenario.planFound(), true);
            booleanField(builder, 3, "expectedFeasible", scenario.expectedFeasible(), true);
            booleanField(builder, 3, "actualFeasible", scenario.actualFeasible(), true);
            field(builder, 3, "transitionKind", scenario.transitionKind(), true);
            numberField(builder, 3, "waypointCount", scenario.waypointCount(), true);
            field(builder, 3, "planTrace", scenario.planTrace(), true);
            field(builder, 3, "failureKind", scenario.failureKind(), true);
            field(builder, 3, "message", scenario.message(), false);
            builder.append(indent(2)).append("}");
            if (scenarioIterator.hasNext()) {
                builder.append(',');
            }
            builder.append('\n');
        }
        builder.append(indent(1)).append("]\n");
        builder.append("}\n");
        return builder.toString();
    }

    private static String partialBlockCatalogJson(PartialBlockCatalogReport report) {
        StringBuilder builder = new StringBuilder();
        builder.append("{\n");
        field(builder, 1, "kind", "partial-block-catalog", true);
        field(builder, 1, "generatedAt", Instant.now().toString(), true);
        builder.append(indent(1)).append("\"summary\": {\n");
        numberField(builder, 2, "totalScenarios", report.totalScenarios(), true);
        numberField(builder, 2, "positiveScenarios", report.positiveScenarios(), true);
        numberField(builder, 2, "negativeScenarios", report.negativeScenarios(), true);
        numberField(builder, 2, "fullCombinationScenarios", report.fullCombinationScenarios(), true);
        numberField(builder, 2, "multiPartialCombinationScenarios", report.multiPartialCombinationScenarios(), true);
        numberField(builder, 2, "fullAndMultiPartialCombinationScenarios", report.fullAndMultiPartialCombinationScenarios(), true);
        numberField(builder, 2, "maxPartialFamiliesInScenario", report.maxPartialFamiliesInScenario(), false);
        builder.append(indent(1)).append("},\n");
        builder.append(indent(1)).append("\"complexities\": [\n");
        Iterator<Map.Entry<PartialBlockScenarioComplexity, Integer>> complexityIterator = report.complexityCounts().entrySet().iterator();
        while (complexityIterator.hasNext()) {
            Map.Entry<PartialBlockScenarioComplexity, Integer> entry = complexityIterator.next();
            builder.append(indent(2)).append("{\n");
            field(builder, 3, "complexity", entry.getKey().name(), true);
            numberField(builder, 3, "count", entry.getValue(), false);
            builder.append(indent(2)).append("}");
            if (complexityIterator.hasNext()) {
                builder.append(',');
            }
            builder.append('\n');
        }
        builder.append(indent(1)).append("],\n");
        builder.append(indent(1)).append("\"families\": [\n");
        Iterator<Map.Entry<PartialBlockFamily, PartialBlockCatalogReport.FamilyCoverage>> familyIterator = report.familyCoverage().entrySet().iterator();
        while (familyIterator.hasNext()) {
            Map.Entry<PartialBlockFamily, PartialBlockCatalogReport.FamilyCoverage> entry = familyIterator.next();
            builder.append(indent(2)).append("{\n");
            field(builder, 3, "family", entry.getKey().name(), true);
            numberField(builder, 3, "total", entry.getValue().total(), true);
            numberField(builder, 3, "simple", entry.getValue().simple(), true);
            numberField(builder, 3, "mixed", entry.getValue().mixed(), true);
            numberField(builder, 3, "complex", entry.getValue().complex(), true);
            numberField(builder, 3, "withFullBlockCombination", entry.getValue().withFullBlockCombination(), false);
            builder.append(indent(2)).append("}");
            if (familyIterator.hasNext()) {
                builder.append(',');
            }
            builder.append('\n');
        }
        builder.append(indent(1)).append("],\n");
        builder.append(indent(1)).append("\"coverageTags\": [\n");
        Iterator<Map.Entry<PartialBlockCoverageTag, Integer>> tagIterator = report.tagCounts().entrySet().iterator();
        while (tagIterator.hasNext()) {
            Map.Entry<PartialBlockCoverageTag, Integer> entry = tagIterator.next();
            builder.append(indent(2)).append("{\n");
            field(builder, 3, "tag", entry.getKey().name(), true);
            numberField(builder, 3, "count", entry.getValue(), false);
            builder.append(indent(2)).append("}");
            if (tagIterator.hasNext()) {
                builder.append(',');
            }
            builder.append('\n');
        }
        builder.append(indent(1)).append("],\n");
        builder.append(indent(1)).append("\"scenarios\": [\n");
        Iterator<PartialBlockCatalogReport.ScenarioSummary> scenarioIterator = report.scenarios().iterator();
        while (scenarioIterator.hasNext()) {
            PartialBlockCatalogReport.ScenarioSummary scenario = scenarioIterator.next();
            builder.append(indent(2)).append("{\n");
            field(builder, 3, "name", scenario.name(), true);
            field(builder, 3, "complexity", scenario.complexity().name(), true);
            field(builder, 3, "expectation", scenario.expectation().name(), true);
            field(builder, 3, "intent", scenario.intent(), true);
            stringArrayField(builder, 3, "families", scenario.families(), true);
            stringArrayField(builder, 3, "tags", scenario.tags(), true);
            stringArrayField(builder, 3, "blockTypes", scenario.blockTypes(), true);
            numberField(builder, 3, "blockCount", scenario.blockCount(), true);
            numberField(builder, 3, "fullBlockCount", scenario.fullBlockCount(), true);
            numberField(builder, 3, "partialBlockCount", scenario.partialBlockCount(), true);
            field(builder, 3, "startAnchor", scenario.startAnchor(), true);
            field(builder, 3, "goalAnchor", scenario.goalAnchor(), true);
            builder.append(indent(3)).append("\"placements\": [\n");
            Iterator<PartialBlockCatalogReport.PlacedBlock> placementIterator = scenario.placements().iterator();
            while (placementIterator.hasNext()) {
                PartialBlockCatalogReport.PlacedBlock placement = placementIterator.next();
                builder.append(indent(4)).append("{\n");
                field(builder, 5, "pos", placement.pos(), true);
                field(builder, 5, "type", placement.type(), true);
                field(builder, 5, "family", placement.family(), false);
                builder.append(indent(4)).append("}");
                if (placementIterator.hasNext()) {
                    builder.append(',');
                }
                builder.append('\n');
            }
            builder.append(indent(3)).append("]\n");
            builder.append(indent(2)).append("}");
            if (scenarioIterator.hasNext()) {
                builder.append(',');
            }
            builder.append('\n');
        }
        builder.append(indent(1)).append("]\n");
        builder.append("}\n");
        return builder.toString();
    }

    private static String partialBlockSemanticJson(PartialBlockSemanticReport report) {
        StringBuilder builder = new StringBuilder();
        builder.append("{\n");
        field(builder, 1, "kind", "partial-block-semantic", true);
        field(builder, 1, "generatedAt", Instant.now().toString(), true);
        builder.append(indent(1)).append("\"summary\": {\n");
        numberField(builder, 2, "totalScenarios", report.totalScenarios(), true);
        numberField(builder, 2, "successfulScenarios", report.successfulScenarios(), true);
        numberField(builder, 2, "successRate", report.successRate(), false);
        builder.append(indent(1)).append("},\n");
        builder.append(indent(1)).append("\"tagCoverage\": [\n");
        Iterator<Map.Entry<PartialBlockCoverageTag, Integer>> tagIterator = report.tagCoverage().entrySet().iterator();
        while (tagIterator.hasNext()) {
            Map.Entry<PartialBlockCoverageTag, Integer> entry = tagIterator.next();
            builder.append(indent(2)).append("{\n");
            field(builder, 3, "tag", entry.getKey().name(), true);
            numberField(builder, 3, "count", entry.getValue(), false);
            builder.append(indent(2)).append("}");
            if (tagIterator.hasNext()) {
                builder.append(',');
            }
            builder.append('\n');
        }
        builder.append(indent(1)).append("],\n");
        builder.append(indent(1)).append("\"scenarios\": [\n");
        Iterator<PartialBlockSemanticReport.ScenarioResult> scenarioIterator = report.scenarioResults().iterator();
        while (scenarioIterator.hasNext()) {
            PartialBlockSemanticReport.ScenarioResult scenario = scenarioIterator.next();
            builder.append(indent(2)).append("{\n");
            field(builder, 3, "name", scenario.scenarioName(), true);
            field(builder, 3, "complexity", scenario.complexity().name(), true);
            field(builder, 3, "expectation", scenario.expectation().name(), true);
            stringArrayField(builder, 3, "tags", scenario.tags(), true);
            booleanField(builder, 3, "valid", scenario.valid(), true);
            field(builder, 3, "message", scenario.message(), false);
            builder.append(indent(2)).append("}");
            if (scenarioIterator.hasNext()) {
                builder.append(',');
            }
            builder.append('\n');
        }
        builder.append(indent(1)).append("]\n");
        builder.append("}\n");
        return builder.toString();
    }

    private static String partialBlockExecutionJson(PartialBlockExecutionReport report) {
        StringBuilder builder = new StringBuilder();
        builder.append("{\n");
        field(builder, 1, "kind", "partial-block-execution", true);
        field(builder, 1, "generatedAt", Instant.now().toString(), true);
        field(builder, 1, "bodyName", report.bodyName(), true);
        builder.append(indent(1)).append("\"body\": {\n");
        numberField(builder, 2, "width", report.bodyWidth(), true);
        numberField(builder, 2, "height", report.bodyHeight(), false);
        builder.append(indent(1)).append("},\n");
        builder.append(indent(1)).append("\"summary\": {\n");
        numberField(builder, 2, "totalScenarios", report.totalScenarios(), true);
        numberField(builder, 2, "successfulScenarios", report.successfulScenarios(), true);
        numberField(builder, 2, "successRate", report.successRate(), true);
        numberField(builder, 2, "positiveScenarios", report.positiveScenarios(), true);
        numberField(builder, 2, "positiveSuccessful", report.positiveSuccessful(), true);
        numberField(builder, 2, "negativeScenarios", report.negativeScenarios(), true);
        numberField(builder, 2, "negativeSuccessful", report.negativeSuccessful(), false);
        builder.append(indent(1)).append("},\n");
        builder.append(indent(1)).append("\"families\": [\n");
        Iterator<Map.Entry<PartialBlockFamily, ExecutionReadinessReport.FamilySummary>> familyIterator = report.familySummaries().entrySet().iterator();
        while (familyIterator.hasNext()) {
            Map.Entry<PartialBlockFamily, ExecutionReadinessReport.FamilySummary> entry = familyIterator.next();
            builder.append(indent(2)).append("{\n");
            field(builder, 3, "family", entry.getKey().name(), true);
            numberField(builder, 3, "total", entry.getValue().total(), true);
            numberField(builder, 3, "successful", entry.getValue().successful(), true);
            numberField(builder, 3, "successRate", entry.getValue().successRate(), false);
            builder.append(indent(2)).append("}");
            if (familyIterator.hasNext()) {
                builder.append(',');
            }
            builder.append('\n');
        }
        builder.append(indent(1)).append("],\n");
        builder.append(indent(1)).append("\"scenarios\": [\n");
        Iterator<PartialBlockExecutionReport.ScenarioResult> scenarioIterator = report.scenarioResults().iterator();
        while (scenarioIterator.hasNext()) {
            PartialBlockExecutionReport.ScenarioResult scenario = scenarioIterator.next();
            builder.append(indent(2)).append("{\n");
            field(builder, 3, "name", scenario.scenarioName(), true);
            field(builder, 3, "complexity", scenario.complexity().name(), true);
            field(builder, 3, "expectation", scenario.expectation().name(), true);
            booleanField(builder, 3, "pathFound", scenario.pathFound(), true);
            booleanField(builder, 3, "analysisValid", scenario.analysisValid(), true);
            booleanField(builder, 3, "passed", scenario.passed(), true);
            numberField(builder, 3, "failedEdgeIndex", scenario.failedEdgeIndex(), true);
            numberField(builder, 3, "planCount", scenario.planCount(), true);
            field(builder, 3, "lastPlanKind", scenario.lastPlanKind(), true);
            field(builder, 3, "lastPlanTrace", scenario.lastPlanTrace(), true);
            field(builder, 3, "pathSignature", scenario.pathSignature(), true);
            field(builder, 3, "message", scenario.message(), false);
            builder.append(indent(2)).append("}");
            if (scenarioIterator.hasNext()) {
                builder.append(',');
            }
            builder.append('\n');
        }
        builder.append(indent(1)).append("]\n");
        builder.append("}\n");
        return builder.toString();
    }

    private static void stringArrayField(StringBuilder builder, int indentLevel, String name, Iterable<String> values, boolean trailingComma) {
        builder.append(indent(indentLevel)).append('"').append(name).append("\": [\n");
        Iterator<String> iterator = values.iterator();
        while (iterator.hasNext()) {
            builder.append(indent(indentLevel + 1)).append('"').append(escape(iterator.next())).append('"');
            if (iterator.hasNext()) {
                builder.append(',');
            }
            builder.append('\n');
        }
        builder.append(indent(indentLevel)).append(']');
        if (trailingComma) {
            builder.append(',');
        }
        builder.append('\n');
    }

    private static void field(StringBuilder builder, int indentLevel, String name, String value, boolean trailingComma) {
        builder.append(indent(indentLevel))
                .append('"').append(name).append("\": ")
                .append('"').append(escape(value)).append('"');
        if (trailingComma) {
            builder.append(',');
        }
        builder.append('\n');
    }

    private static void numberField(StringBuilder builder, int indentLevel, String name, double value, boolean trailingComma) {
        builder.append(indent(indentLevel))
                .append('"').append(name).append("\": ")
                .append(Double.toString(value));
        if (trailingComma) {
            builder.append(',');
        }
        builder.append('\n');
    }

    private static void numberField(StringBuilder builder, int indentLevel, String name, int value, boolean trailingComma) {
        builder.append(indent(indentLevel))
                .append('"').append(name).append("\": ")
                .append(value);
        if (trailingComma) {
            builder.append(',');
        }
        builder.append('\n');
    }

    private static void booleanField(StringBuilder builder, int indentLevel, String name, boolean value, boolean trailingComma) {
        builder.append(indent(indentLevel))
                .append('"').append(name).append("\": ")
                .append(value);
        if (trailingComma) {
            builder.append(',');
        }
        builder.append('\n');
    }

    private static String sanitize(String value) {
        return value.replaceAll("[^a-zA-Z0-9._-]+", "-");
    }

    private static String indent(int level) {
        return "  ".repeat(level);
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n")
                .replace("\t", "\\t");
    }
}
