package com.scarasol.fungalhazard.entity.ai.surface.debug;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import net.minecraft.server.level.ServerLevel;

import java.util.List;

public interface SurfacePathExecutor {

    void execute(ServerLevel level, List<SurfacePathNode> path, SurfacePathPreviewStyle style, int durationTicks);
}
