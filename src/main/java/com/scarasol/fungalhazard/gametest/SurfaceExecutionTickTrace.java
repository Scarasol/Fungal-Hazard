package com.scarasol.fungalhazard.gametest;

import net.minecraft.world.phys.Vec3;

import java.util.Map;

/** GameTest-owned observation captured through the production snapshot API. */
record SurfaceExecutionTickTrace(
        int tick,
        String phase,
        String status,
        int edgeIndex,
        int waypointIndex,
        Vec3 position,
        String transitionKind,
        String primarySide,
        boolean transitioning,
        int recoveryCount,
        int replanCount,
        String message,
        Map<String, Object> diagnostics
) {

    SurfaceExecutionTickTrace {
        diagnostics = Map.copyOf(diagnostics);
    }
}
