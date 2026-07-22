package com.scarasol.fungalhazard.gametest;

import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerResult;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerStatus;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionPathSource;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SurfaceExecutionTickTraceWriterTest {

    @TempDir
    Path tempDir;

    @Test
    void writesOneStructuredFileForOneCase() throws IOException {
        SurfaceExecutionTickTrace tick = new SurfaceExecutionTickTrace(
                3,
                "fail",
                "FAILED",
                1,
                2,
                new Vec3(1.0D, 2.0D, 3.0D),
                "DIRECT",
                "down",
                false,
                1,
                1,
                "blocked",
                Map.of("diagnosticScope", "GAME_TEST_OBSERVER")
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
                "blocked"
        );

        Path output = SurfaceExecutionTickTraceWriter.write(
                tempDir,
                "our_v2",
                "large",
                "case21",
                TopLevelExecutionPathSource.EXECUTION_AWARE,
                List.of(
                        new SurfacePathNode(BlockPos.ZERO, Direction.DOWN),
                        new SurfacePathNode(BlockPos.ZERO.east(), Direction.DOWN)
                ),
                result,
                List.of(tick)
        );

        String json = Files.readString(output);
        assertTrue(json.contains("\"scenario\": \"case21\""));
        assertTrue(json.contains("\"phase\": \"fail\""));
        assertTrue(json.contains("\"diagnosticScope\": \"GAME_TEST_OBSERVER\""));
        assertTrue(json.contains("(0,0,0):down"));
    }
}
