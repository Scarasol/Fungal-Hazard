package com.scarasol.fungalhazard.entity.ai.surface.test;

import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashSet;
import java.util.Set;

public class GridWorldView implements SurfaceWorldView {

    private final Set<BlockPos> solidBlocks;

    public GridWorldView(Set<BlockPos> solidBlocks) {
        this.solidBlocks = Set.copyOf(solidBlocks);
    }

    @Override
    public VoxelShape collisionShape(BlockPos pos) {
        return solidBlocks.contains(pos) ? Shapes.block() : Shapes.empty();
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private final Set<BlockPos> solids = new HashSet<>();

        public Builder block(int x, int y, int z) {
            solids.add(new BlockPos(x, y, z));
            return this;
        }

        public Builder fill(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y <= maxY; y++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        block(x, y, z);
                    }
                }
            }
            return this;
        }

        public GridWorldView build() {
            return new GridWorldView(solids);
        }
    }
}
