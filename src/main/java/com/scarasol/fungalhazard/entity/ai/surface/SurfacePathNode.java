package com.scarasol.fungalhazard.entity.ai.surface;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public record SurfacePathNode(BlockPos pos, Direction side) {
}
