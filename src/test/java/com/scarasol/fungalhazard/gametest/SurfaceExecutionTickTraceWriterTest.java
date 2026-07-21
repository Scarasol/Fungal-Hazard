package com.scarasol.fungalhazard.gametest;

import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerResult;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerStatus;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerTickTrace;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionPathSource;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SurfaceExecutionTickTraceWriterTest {

    @TempDir
    Path tempDir;

    @Test
    void writesOneStructuredFileForOneCase() throws IOException {
        SurfacePathFollowerTickTrace tick = new SurfacePathFollowerTickTrace(
                3,
                "fail",
                "FAILED",
                1,
                2,
                new Vec3(1.0D, 2.0D, 3.0D),
                new Vec3(2.0D, 2.0D, 3.0D),
                1.0D,
                "DIRECT",
                "down",
                false,
                1,
                1,
                "blocked"
        );
        SurfacePathFollowerResult result = new SurfacePathFollowerResult(
                SurfacePathFollowerStatus.FAILED,
                false,
                3,
                2,
                2,
                0.1D,
                0,
                0,
                0,
                0,
                tick.position(),
                "blocked",
                List.of("replan-start anchor=(0,0,0):down goal=(1,0,0):down", "fail edge=1"),
                List.of(tick)
        );

        Path output = SurfaceExecutionTickTraceWriter.write(
                tempDir,
                "our_v2",
                "large",
                "case21",
                TopLevelExecutionPathSource.EXECUTION_AWARE,
                result
        );

        String json = Files.readString(output);
        assertTrue(json.contains("\"scenario\": \"case21\""));
        assertTrue(json.contains("\"phase\": \"fail\""));
        assertTrue(json.contains("\"distanceToTarget\": 1.0"));
        assertTrue(json.contains("\"replanAttemptCount\": 1"));
    }
}
