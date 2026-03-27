package com.scarasol.fungalhazard.entity.ai.surface.execution.framework;

import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;

public final class TopLevelExecutionBodyProfiles {

    public static final SurfaceTraversalBody SMALL = new SurfaceTraversalBody(0.7D, 0.5D);
    public static final SurfaceTraversalBody DEFAULT = new SurfaceTraversalBody(1.4D, 0.9D);
    public static final SurfaceTraversalBody LARGE = new SurfaceTraversalBody(2.4D, 1.5D);

    private TopLevelExecutionBodyProfiles() {
    }
}
