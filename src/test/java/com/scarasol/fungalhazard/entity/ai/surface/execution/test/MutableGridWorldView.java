package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashSet;
import java.util.Set;

public final class MutableGridWorldView implements SurfaceWorldView {

    private final Set<BlockPos> solidBlocks;

    private MutableGridWorldView(Set<BlockPos> solidBlocks) {
        this.solidBlocks = new HashSet<>(solidBlocks);
    }

    @Override
    public VoxelShape collisionShape(BlockPos pos) {
        return solidBlocks.contains(pos) ? Shapes.block() : Shapes.empty();
    }

    public void setSolid(BlockPos pos) {
        solidBlocks.add(pos.immutable());
    }

    public void clear(BlockPos pos) {
        solidBlocks.remove(pos);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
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

        public MutableGridWorldView build() {
            return new MutableGridWorldView(solids);
        }
    }
}
