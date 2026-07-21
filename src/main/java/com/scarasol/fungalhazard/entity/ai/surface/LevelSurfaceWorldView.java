package com.scarasol.fungalhazard.entity.ai.surface;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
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
    public boolean canMove(AABB box, Vec3 delta) {
        if (delta.lengthSqr() <= 1.0E-12D) {
            return !level.noCollision(box);
        }

        List<VoxelShape> shapes = new ArrayList<>();
        for (VoxelShape shape : level.getBlockCollisions(null, box.expandTowards(delta).inflate(1.0E-7D))) {
            shapes.add(shape);
        }
        if (shapes.isEmpty()) {
            return true;
        }

        double dx = delta.x;
        double dy = delta.y;
        double dz = delta.z;

        if (Math.abs(dy) > 1.0E-9D) {
            dy = Shapes.collide(Direction.Axis.Y, box, shapes, dy);
            box = box.move(0.0D, dy, 0.0D);
        }

        boolean xFirst = Math.abs(dx) >= Math.abs(dz);
        if (xFirst) {
            if (Math.abs(dx) > 1.0E-9D) {
                dx = Shapes.collide(Direction.Axis.X, box, shapes, dx);
                box = box.move(dx, 0.0D, 0.0D);
            }
            if (Math.abs(dz) > 1.0E-9D) {
                dz = Shapes.collide(Direction.Axis.Z, box, shapes, dz);
            }
        } else {
            if (Math.abs(dz) > 1.0E-9D) {
                dz = Shapes.collide(Direction.Axis.Z, box, shapes, dz);
                box = box.move(0.0D, 0.0D, dz);
            }
            if (Math.abs(dx) > 1.0E-9D) {
                dx = Shapes.collide(Direction.Axis.X, box, shapes, dx);
            }
        }

        return approximatelyEqual(dx, delta.x)
                && approximatelyEqual(dy, delta.y)
                && approximatelyEqual(dz, delta.z);
    }

    private static boolean approximatelyEqual(double actual, double expected) {
        return Math.abs(actual - expected) <= 1.0E-6D;
    }

    public ServerLevel level() {
        return level;
    }
}
