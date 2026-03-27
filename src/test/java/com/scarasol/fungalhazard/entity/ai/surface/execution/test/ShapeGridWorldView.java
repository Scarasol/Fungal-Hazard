package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ShapeGridWorldView implements SurfaceWorldView {

    private final Map<BlockPos, PartialBlockType> blocks;
    private final List<Placement> placements;
    private final Set<PartialBlockFamily> families;

    private ShapeGridWorldView(Map<BlockPos, PartialBlockType> blocks) {
        this.blocks = Map.copyOf(blocks);
        this.placements = this.blocks.entrySet().stream()
                .map(entry -> new Placement(entry.getKey(), entry.getValue()))
                .sorted(Comparator
                        .comparingInt((Placement placement) -> placement.pos().getX())
                        .thenComparingInt(placement -> placement.pos().getY())
                        .thenComparingInt(placement -> placement.pos().getZ())
                        .thenComparing(placement -> placement.type().name()))
                .toList();
        EnumSet<PartialBlockFamily> families = EnumSet.noneOf(PartialBlockFamily.class);
        this.placements.forEach(placement -> families.add(placement.type().family()));
        this.families = Set.copyOf(families);
    }

    @Override
    public VoxelShape collisionShape(BlockPos pos) {
        PartialBlockType type = blockType(pos);
        return type == null ? Shapes.empty() : type.shape();
    }

    public PartialBlockType blockType(BlockPos pos) {
        return blocks.get(pos);
    }

    public VoxelShape shape(BlockPos pos) {
        PartialBlockType type = blockType(pos);
        return type == null ? null : type.shape();
    }

    public List<Placement> placements() {
        return placements;
    }

    public Set<PartialBlockFamily> families() {
        return families;
    }

    public boolean containsFamily(PartialBlockFamily family) {
        return families.contains(family);
    }

    public int countFamily(PartialBlockFamily family) {
        int count = 0;
        for (Placement placement : placements) {
            if (placement.type().family() == family) {
                count++;
            }
        }
        return count;
    }

    public static Builder builder() {
        return new Builder();
    }

    public record Placement(BlockPos pos, PartialBlockType type) {
    }

    public static final class Builder {
        private final Map<BlockPos, PartialBlockType> blocks = new HashMap<>();

        public Builder block(int x, int y, int z, PartialBlockType type) {
            blocks.put(new BlockPos(x, y, z), type);
            return this;
        }

        public Builder full(int x, int y, int z) {
            return block(x, y, z, PartialBlockType.FULL_BLOCK);
        }

        public Builder fill(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, PartialBlockType type) {
            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y <= maxY; y++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        block(x, y, z, type);
                    }
                }
            }
            return this;
        }

        public Builder fillFull(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
            return fill(minX, minY, minZ, maxX, maxY, maxZ, PartialBlockType.FULL_BLOCK);
        }

        public ShapeGridWorldView build() {
            return new ShapeGridWorldView(blocks);
        }
    }
}
