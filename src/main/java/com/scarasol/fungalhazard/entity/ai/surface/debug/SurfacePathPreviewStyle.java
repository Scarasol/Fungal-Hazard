package com.scarasol.fungalhazard.entity.ai.surface.debug;

import org.joml.Vector3f;

public record SurfacePathPreviewStyle(Vector3f color, double nodeSize, double lineStep) {

    public static final SurfacePathPreviewStyle RED = new SurfacePathPreviewStyle(new Vector3f(1.0f, 0.1f, 0.1f), 0.9D, 0.25D);
    public static final SurfacePathPreviewStyle BLUE = new SurfacePathPreviewStyle(new Vector3f(0.1f, 0.35f, 1.0f), 0.9D, 0.25D);
}
