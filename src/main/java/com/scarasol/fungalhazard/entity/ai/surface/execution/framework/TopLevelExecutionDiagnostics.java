package com.scarasol.fungalhazard.entity.ai.surface.execution.framework;

public record TopLevelExecutionDiagnostics(
        TopLevelExecutionPathSource pathSource,
        String resolvedPathSignature,
        int resolvedPathNodeCount,
        boolean resolvedPathExecutable,
        String resolvedPathExecutionMessage,
        boolean referencePathAvailable,
        String referencePathSignature,
        int referencePathNodeCount,
        boolean referencePathExecutable,
        String referencePathExecutionMessage,
        boolean resolvedPathMatchesReference
) {

    public static TopLevelExecutionDiagnostics empty() {
        return new TopLevelExecutionDiagnostics(
                TopLevelExecutionPathSource.MISSING,
                "",
                -1,
                false,
                "",
                false,
                "",
                -1,
                false,
                "",
                false
        );
    }
}
