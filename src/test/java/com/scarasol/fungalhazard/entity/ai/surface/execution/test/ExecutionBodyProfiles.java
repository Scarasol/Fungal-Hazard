package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;

public final class ExecutionBodyProfiles {

    public static final SurfaceTraversalBody SMALL_BODY = new SurfaceTraversalBody(0.7D, 0.5D);
    public static final SurfaceTraversalBody DEFAULT_BODY = new SurfaceTraversalBody(1.4D, 0.9D);
    public static final SurfaceTraversalBody LARGE_BODY = new SurfaceTraversalBody(2.4D, 1.5D);

    private ExecutionBodyProfiles() {
    }
}
