package com.scarasol.fungalhazard.gametest;

import com.google.gson.GsonBuilder;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerResult;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionPathSource;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class SurfaceExecutionTickTraceWriter {

    private SurfaceExecutionTickTraceWriter() {
    }

    static Path write(Path root,
                      String implementation,
                      String bodyProfile,
                      String scenarioName,
                      TopLevelExecutionPathSource pathSource,
                      List<SurfacePathNode> path,
                      SurfacePathFollowerResult result,
                      List<SurfaceExecutionTickTrace> ticks) {
        Path output = outputPath(root, implementation, bodyProfile, scenarioName);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("schemaVersion", 2);
        payload.put("implementation", implementation);
        payload.put("bodyProfile", bodyProfile);
        payload.put("scenario", scenarioName);
        payload.put("pathSource", pathSource.name());
        payload.put("path", path.stream().map(SurfaceExecutionTickTraceWriter::nodeSignature).toList());
        payload.put("success", result.success());
        payload.put("message", result.message());
        payload.put("tickCount", result.tickCount());
        payload.put("recoveryCount", result.recoveryCount());
        payload.put("replanCount", result.replanCount());
        payload.put("finalPosition", positionPayload(result.finalPosition()));
        payload.put("ticks", ticks.stream()
                .map(SurfaceExecutionTickTraceWriter::tickPayload)
                .toList());

        try {
            Files.createDirectories(output.getParent());
            Files.writeString(
                    output,
                    new GsonBuilder().setPrettyPrinting().create().toJson(payload),
                    StandardCharsets.UTF_8
            );
            return output;
        } catch (IOException exception) {
            throw new IllegalStateException("failed to write execution tick trace to " + output, exception);
        }
    }

    static void deleteIfExists(Path root,
                               String implementation,
                               String bodyProfile,
                               String scenarioName) {
        Path output = outputPath(root, implementation, bodyProfile, scenarioName);
        try {
            Files.deleteIfExists(output);
        } catch (IOException exception) {
            throw new IllegalStateException("failed to delete stale execution tick trace " + output, exception);
        }
    }

    private static Path outputPath(Path root,
                                   String implementation,
                                   String bodyProfile,
                                   String scenarioName) {
        return root
                .resolve("surface-execution-tick-traces")
                .resolve(sanitize(implementation))
                .resolve(sanitize(bodyProfile))
                .resolve(sanitize(scenarioName) + ".json");
    }

    private static Map<String, Object> tickPayload(SurfaceExecutionTickTrace tick) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tick", tick.tick());
        payload.put("phase", tick.phase());
        payload.put("status", tick.status());
        payload.put("edgeIndex", tick.edgeIndex());
        payload.put("waypointIndex", tick.waypointIndex());
        payload.put("position", positionPayload(tick.position()));
        payload.put("transitionKind", tick.transitionKind());
        payload.put("primarySide", tick.primarySide());
        payload.put("transitioning", tick.transitioning());
        payload.put("recoveryCount", tick.recoveryCount());
        payload.put("replanCount", tick.replanCount());
        payload.put("message", tick.message());
        if (!tick.diagnostics().isEmpty()) {
            payload.put("diagnostics", tick.diagnostics());
        }
        return payload;
    }

    private static String nodeSignature(SurfacePathNode node) {
        return "(" + node.pos().getX() + "," + node.pos().getY() + "," + node.pos().getZ() + "):"
                + node.side().getName() + "#" + node.region();
    }

    private static List<Double> positionPayload(Vec3 position) {
        return List.of(position.x, position.y, position.z);
    }

    private static String sanitize(String value) {
        return value.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
