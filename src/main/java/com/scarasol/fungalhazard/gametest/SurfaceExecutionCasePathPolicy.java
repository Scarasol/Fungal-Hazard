package com.scarasol.fungalhazard.gametest;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionPathSource;

import java.util.List;

final class SurfaceExecutionCasePathPolicy {

    private SurfaceExecutionCasePathPolicy() {
    }

    static PathChoice selectV2(List<SurfacePathNode> primaryPath) {
        List<SurfacePathNode> path = primaryPath == null ? List.of() : List.copyOf(primaryPath);
        TopLevelExecutionPathSource source = path.isEmpty()
                ? TopLevelExecutionPathSource.MISSING
                : TopLevelExecutionPathSource.EXECUTION_AWARE;
        return new PathChoice(path, source);
    }

    record PathChoice(List<SurfacePathNode> path, TopLevelExecutionPathSource source) {
        PathChoice {
            path = List.copyOf(path);
        }
    }
}
