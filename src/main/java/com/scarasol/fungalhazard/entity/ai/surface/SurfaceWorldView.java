package com.scarasol.fungalhazard.entity.ai.surface;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

public interface SurfaceWorldView {

    VoxelShape collisionShape(BlockPos pos);

    default boolean collides(AABB box) {
        return !SurfaceShapeGeometry.collectCollidingBoxes(this, box).isEmpty();
    }

    default boolean canMove(AABB box, Vec3 delta) {
        if (delta.lengthSqr() <= 1.0E-12D) {
            return !collides(box);
        }

        double distance = delta.length();
        int steps = Math.max(1, (int) Math.ceil(distance / 0.1D));
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            if (collides(box.move(delta.scale(t)))) {
                return false;
            }
        }
        return true;
    }

    default boolean isSolid(BlockPos pos) {
        return !collisionShape(pos).isEmpty();
    }

    default boolean isTraversableSpace(BlockPos pos) {
        return collisionShape(pos).isEmpty();
    }

    default boolean isEmpty(BlockPos pos) {
        return !isSolid(pos);
    }

    default boolean isClimbable(BlockPos pos) {
        return isSolid(pos);
    }
}
