package com.scarasol.fungalhazard.entity.ai.surface.debug;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import net.minecraft.server.level.ServerLevel;

import java.util.List;

public class SurfacePathPreviewExecutor implements SurfacePathExecutor {

    public static final SurfacePathPreviewExecutor INSTANCE = new SurfacePathPreviewExecutor();

    private SurfacePathPreviewExecutor() {
    }

    @Override
    public void execute(ServerLevel level, List<SurfacePathNode> path, SurfacePathPreviewStyle style, int durationTicks) {
        SurfacePathPreviewManager.addPreview(level, path, style, durationTicks);
    }
}
