package com.scarasol.fungalhazard.entity.ai.surface.execution;

import net.minecraft.world.phys.Vec3;

import java.util.List;

public record SurfacePathFollowerResult(
        SurfacePathFollowerStatus status,
        boolean success,
        int tickCount,
        int pathNodeCount,
        int stepCount,
        double averageStepLength,
        int pauseTicks,
        int maxPauseStreak,
        int recoveryCount,
        int replanCount,
        Vec3 finalPosition,
        String message,
        List<String> executionTrace,
        List<SurfacePathFollowerTickTrace> tickTrace
) {

    public int recoveryAttemptCount() {
        return Math.max(recoveryCount, countTraceEvents("recovery-start "));
    }

    public int replanAttemptCount() {
        return Math.max(replanCount, countTraceEvents("replan-start "));
    }

    private int countTraceEvents(String prefix) {
        if (executionTrace == null || executionTrace.isEmpty()) {
            return 0;
        }
        return (int) executionTrace.stream()
                .filter(event -> event != null && event.startsWith(prefix))
                .count();
    }
}
