package com.scarasol.fungalhazard.entity.ai.surface;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

public class LevelSurfaceWorldView implements SurfaceWorldView {

    private final ServerLevel level;

    public LevelSurfaceWorldView(ServerLevel level) {
        this.level = level;
    }

    @Override
    public VoxelShape collisionShape(BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        VoxelShape shape = state.getCollisionShape(level, pos);
        return shape.isEmpty() ? Shapes.empty() : shape;
    }

    @Override
    public boolean collides(AABB box) {
        return !level.noCollision(box);
    }

    @Override
    public List<AABB> collisionBoxes(AABB bounds) {
        List<AABB> boxes = new ArrayList<>();
        for (VoxelShape shape : level.getBlockCollisions(null, bounds)) {
            boxes.addAll(shape.toAabbs());
        }
        return List.copyOf(boxes);
    }

    @Override
    public Vec3 clipMovement(AABB box, Vec3 delta) {
        return Entity.collideBoundingBox(null, delta, box, level, List.of());
    }

    @Override
    public boolean canMove(AABB box, Vec3 delta) {
        if (delta.lengthSqr() <= 1.0E-12D) {
            return level.noCollision(box);
        }
        Vec3 allowed = clipMovement(box, delta);
        return approximatelyEqual(allowed.x, delta.x)
                && approximatelyEqual(allowed.y, delta.y)
                && approximatelyEqual(allowed.z, delta.z);
    }

    private static boolean approximatelyEqual(double actual, double expected) {
        return Math.abs(actual - expected) <= 1.0E-6D;
    }

    public ServerLevel level() {
        return level;
    }
}
