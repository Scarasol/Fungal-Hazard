package com.scarasol.fungalhazard.entity.ai.surface.benchmark;

import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class VoxelSurfaceWorldView implements SurfaceWorldView {

    private final Set<BlockPos> solidBlocks;
    private final BlockPos minBounds;
    private final BlockPos maxBounds;

    public VoxelSurfaceWorldView(Set<BlockPos> solidBlocks, BlockPos minBounds, BlockPos maxBounds) {
        this.solidBlocks = Set.copyOf(solidBlocks);
        this.minBounds = minBounds;
        this.maxBounds = maxBounds;
    }

    @Override
    public VoxelShape collisionShape(BlockPos pos) {
        return solidBlocks.contains(pos) ? Shapes.block() : Shapes.empty();
    }

    public Set<BlockPos> solidBlocks() {
        return Collections.unmodifiableSet(solidBlocks);
    }

    public BlockPos minBounds() {
        return minBounds;
    }

    public BlockPos maxBounds() {
        return maxBounds;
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

        public Builder block(BlockPos pos) {
            solids.add(pos.immutable());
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

        public VoxelSurfaceWorldView build() {
            if (solids.isEmpty()) {
                return new VoxelSurfaceWorldView(Set.of(), BlockPos.ZERO, BlockPos.ZERO);
            }

            int minX = Integer.MAX_VALUE;
            int minY = Integer.MAX_VALUE;
            int minZ = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE;
            int maxY = Integer.MIN_VALUE;
            int maxZ = Integer.MIN_VALUE;

            for (BlockPos pos : solids) {
                minX = Math.min(minX, pos.getX());
                minY = Math.min(minY, pos.getY());
                minZ = Math.min(minZ, pos.getZ());
                maxX = Math.max(maxX, pos.getX());
                maxY = Math.max(maxY, pos.getY());
                maxZ = Math.max(maxZ, pos.getZ());
            }

            return new VoxelSurfaceWorldView(solids, new BlockPos(minX, minY, minZ), new BlockPos(maxX, maxY, maxZ));
        }
    }
}
