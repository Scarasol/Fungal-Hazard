package com.scarasol.fungalhazard.gametest;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionPathSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SurfaceExecutionCasePathPolicyTest {

    @Test
    void diagnosticsCannotReplaceTheProductionResult() {
        AtomicInteger order = new AtomicInteger();

        SurfaceExecutionCaseDiagnosticProbe.Result<String, String> result =
                SurfaceExecutionCaseDiagnosticProbe.run(
                        () -> {
                            assertEquals(0, order.getAndIncrement());
                            return "production";
                        },
                        () -> {
                            assertEquals(1, order.getAndIncrement());
                            return "diagnostic";
                        }
                );

        assertEquals("production", result.productionResult());
        assertEquals("diagnostic", result.diagnosticResult());
    }

    @Test
    void v2ReportsMissingWhenItsPrimaryPlannerReturnsNoPath() {
        SurfaceExecutionCasePathPolicy.PathChoice choice =
                SurfaceExecutionCasePathPolicy.selectV2(List.of());

        assertEquals(TopLevelExecutionPathSource.MISSING, choice.source());
        assertEquals(List.of(), choice.path());
    }

    @Test
    void v2UsesExactlyThePrimaryPlannerPath() {
        List<SurfacePathNode> primary = List.of(
                new SurfacePathNode(BlockPos.ZERO, Direction.DOWN),
                new SurfacePathNode(BlockPos.ZERO.east(), Direction.DOWN)
        );

        SurfaceExecutionCasePathPolicy.PathChoice choice =
                SurfaceExecutionCasePathPolicy.selectV2(primary);

        assertEquals(TopLevelExecutionPathSource.EXECUTION_AWARE, choice.source());
        assertEquals(primary, choice.path());
    }
}
