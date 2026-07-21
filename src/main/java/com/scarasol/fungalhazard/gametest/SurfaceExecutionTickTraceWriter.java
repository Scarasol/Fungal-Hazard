package com.scarasol.fungalhazard.gametest;

import com.google.gson.GsonBuilder;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerResult;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerTickTrace;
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
                      SurfacePathFollowerResult result) {
        Path output = root
                .resolve("surface-execution-tick-traces")
                .resolve(sanitize(implementation))
                .resolve(sanitize(bodyProfile))
                .resolve(sanitize(scenarioName) + ".json");

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("schemaVersion", 1);
        payload.put("implementation", implementation);
        payload.put("bodyProfile", bodyProfile);
        payload.put("scenario", scenarioName);
        payload.put("pathSource", pathSource.name());
        payload.put("success", result.success());
        payload.put("message", result.message());
        payload.put("tickCount", result.tickCount());
        payload.put("recoveryCount", result.recoveryCount());
        payload.put("replanCount", result.replanCount());
        payload.put("recoveryAttemptCount", result.recoveryAttemptCount());
        payload.put("replanAttemptCount", result.replanAttemptCount());
        payload.put("finalPosition", positionPayload(result.finalPosition()));
        payload.put("events", result.executionTrace());
        payload.put("ticks", result.tickTrace().stream()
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

    private static Map<String, Object> tickPayload(SurfacePathFollowerTickTrace tick) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tick", tick.tick());
        payload.put("phase", tick.phase());
        payload.put("status", tick.status());
        payload.put("edgeIndex", tick.edgeIndex());
        payload.put("waypointIndex", tick.waypointIndex());
        payload.put("position", positionPayload(tick.position()));
        payload.put("target", tick.target() == null ? null : positionPayload(tick.target()));
        payload.put("distanceToTarget", tick.distanceToTarget());
        payload.put("transitionKind", tick.transitionKind());
        payload.put("primarySide", tick.primarySide());
        payload.put("transitioning", tick.transitioning());
        payload.put("recoveryCount", tick.recoveryCount());
        payload.put("replanCount", tick.replanCount());
        payload.put("message", tick.message());
        return payload;
    }

    private static List<Double> positionPayload(Vec3 position) {
        return List.of(position.x, position.y, position.z);
    }

    private static String sanitize(String value) {
        return value.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
