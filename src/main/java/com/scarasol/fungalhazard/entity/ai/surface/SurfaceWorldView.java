package com.scarasol.fungalhazard.entity.ai.surface;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

public interface SurfaceWorldView {

    VoxelShape collisionShape(BlockPos pos);

    default List<AABB> collisionBoxes(AABB bounds) {
        List<AABB> boxes = new ArrayList<>();
        int minX = (int) Math.floor(bounds.minX + Shapes.EPSILON) - 1;
        int minY = (int) Math.floor(bounds.minY + Shapes.EPSILON) - 1;
        int minZ = (int) Math.floor(bounds.minZ + Shapes.EPSILON) - 1;
        int maxX = (int) Math.ceil(bounds.maxX - Shapes.EPSILON);
        int maxY = (int) Math.ceil(bounds.maxY - Shapes.EPSILON);
        int maxZ = (int) Math.ceil(bounds.maxZ - Shapes.EPSILON);

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    for (AABB local : collisionShape(pos).toAabbs()) {
                        AABB worldBox = local.move(x, y, z);
                        if (intersects(bounds, worldBox)) {
                            boxes.add(worldBox);
                        }
                    }
                }
            }
        }
        return List.copyOf(boxes);
    }

    default boolean collides(AABB box) {
        return !collisionBoxes(box).isEmpty();
    }

    /** Clips a requested movement using Minecraft's Y-then-shorter-horizontal-axis order. */
    default Vec3 clipMovement(AABB box, Vec3 delta) {
        if (delta.lengthSqr() <= 1.0E-12D) {
            return delta;
        }

        List<VoxelShape> shapes = collisionBoxes(box.expandTowards(delta)).stream()
                .map(Shapes::create)
                .toList();
        if (shapes.isEmpty()) {
            return delta;
        }

        double dx = delta.x;
        double dy = delta.y;
        double dz = delta.z;
        if (dy != 0.0D) {
            dy = Shapes.collide(Direction.Axis.Y, box, shapes, dy);
            if (dy != 0.0D) {
                box = box.move(0.0D, dy, 0.0D);
            }
        }

        boolean zFirst = Math.abs(dx) < Math.abs(dz);
        if (zFirst && dz != 0.0D) {
            dz = Shapes.collide(Direction.Axis.Z, box, shapes, dz);
            if (dz != 0.0D) {
                box = box.move(0.0D, 0.0D, dz);
            }
        }
        if (dx != 0.0D) {
            dx = Shapes.collide(Direction.Axis.X, box, shapes, dx);
            if (!zFirst && dx != 0.0D) {
                box = box.move(dx, 0.0D, 0.0D);
            }
        }
        if (!zFirst && dz != 0.0D) {
            dz = Shapes.collide(Direction.Axis.Z, box, shapes, dz);
        }
        return new Vec3(dx, dy, dz);
    }

    default boolean canMove(AABB box, Vec3 delta) {
        if (delta.lengthSqr() <= 1.0E-12D) {
            return !collides(box);
        }
        Vec3 allowed = clipMovement(box, delta);
        return approximatelyEqual(allowed.x, delta.x)
                && approximatelyEqual(allowed.y, delta.y)
                && approximatelyEqual(allowed.z, delta.z);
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

    private static boolean approximatelyEqual(double actual, double expected) {
        return Math.abs(actual - expected) <= Shapes.BIG_EPSILON;
    }

    private static boolean intersects(AABB left, AABB right) {
        return left.maxX > right.minX + Shapes.EPSILON
                && left.minX < right.maxX - Shapes.EPSILON
                && left.maxY > right.minY + Shapes.EPSILON
                && left.minY < right.maxY - Shapes.EPSILON
                && left.maxZ > right.minZ + Shapes.EPSILON
                && left.minZ < right.maxZ - Shapes.EPSILON;
    }
}
