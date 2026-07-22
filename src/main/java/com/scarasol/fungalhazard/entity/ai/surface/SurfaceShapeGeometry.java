package com.scarasol.fungalhazard.entity.ai.surface;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Geometry shared by surface topology and execution. Collision truth remains
 * in Minecraft's {@link VoxelShape}; this class only exposes its axis-aligned
 * contact faces in world coordinates.
 */
public final class SurfaceShapeGeometry {

    public static final double INTERSECTION_EPSILON = 1.0E-6D;

    private SurfaceShapeGeometry() {
    }

    public static boolean supportsAttachmentFace(SurfaceWorldView world, BlockPos supportPos, Direction side) {
        return !attachmentPatches(world, supportPos, side).isEmpty();
    }

    public static List<AttachmentPatch> attachmentPatches(SurfaceWorldView world,
                                                           BlockPos supportPos,
                                                           Direction side) {
        List<AABB> boxes = translatedBoxes(world, supportPos);
        if (boxes.isEmpty()) {
            return List.of();
        }

        List<AttachmentPatch> patches = new ArrayList<>(boxes.size());
        for (AABB box : boxes) {
            double plane = faceCoordinate(box, side);
            AABB face = faceBounds(box, side.getAxis(), plane);
            AttachmentPatch patch = new AttachmentPatch(side, plane, face);
            if (!patches.contains(patch)) {
                patches.add(patch);
            }
        }
        patches.sort(attachmentOrder(side));
        return List.copyOf(patches);
    }

    public static double attachmentSurfaceCoordinate(SurfaceWorldView world,
                                                     BlockPos supportPos,
                                                     Direction side) {
        List<AttachmentPatch> patches = attachmentPatches(world, supportPos, side);
        return patches.isEmpty() ? fallbackBoundary(supportPos, side) : patches.get(0).plane();
    }

    public static Vec3 attachmentSurfacePoint(SurfaceWorldView world,
                                              BlockPos supportPos,
                                              Direction side) {
        List<AttachmentPatch> patches = attachmentPatches(world, supportPos, side);
        if (patches.isEmpty()) {
            return Vec3.atCenterOf(supportPos);
        }
        AABB face = patches.get(0).faceBounds();
        return new Vec3(
                (face.minX + face.maxX) * 0.5D,
                (face.minY + face.maxY) * 0.5D,
                (face.minZ + face.maxZ) * 0.5D
        );
    }

    private static List<AABB> translatedBoxes(SurfaceWorldView world, BlockPos pos) {
        VoxelShape shape = world.collisionShape(pos);
        if (shape.isEmpty()) {
            return List.of();
        }
        List<AABB> translated = new ArrayList<>();
        for (AABB localBox : shape.toAabbs()) {
            translated.add(localBox.move(pos.getX(), pos.getY(), pos.getZ()));
        }
        return List.copyOf(translated);
    }

    public static double axisMin(AABB box, Direction.Axis axis) {
        return switch (axis) {
            case X -> box.minX;
            case Y -> box.minY;
            case Z -> box.minZ;
        };
    }

    public static double axisMax(AABB box, Direction.Axis axis) {
        return switch (axis) {
            case X -> box.maxX;
            case Y -> box.maxY;
            case Z -> box.maxZ;
        };
    }

    private static Comparator<AttachmentPatch> attachmentOrder(Direction side) {
        Comparator<AttachmentPatch> byPlane = Comparator.comparingDouble(AttachmentPatch::plane);
        if (side == Direction.DOWN || side == Direction.NORTH || side == Direction.WEST) {
            byPlane = byPlane.reversed();
        }
        return byPlane.thenComparing(Comparator.comparingDouble(AttachmentPatch::area).reversed());
    }

    private static double faceCoordinate(AABB box, Direction side) {
        return switch (side) {
            case DOWN -> box.maxY;
            case UP -> box.minY;
            case NORTH -> box.maxZ;
            case SOUTH -> box.minZ;
            case EAST -> box.minX;
            case WEST -> box.maxX;
        };
    }

    private static AABB faceBounds(AABB box, Direction.Axis normalAxis, double plane) {
        return switch (normalAxis) {
            case X -> new AABB(plane, box.minY, box.minZ, plane, box.maxY, box.maxZ);
            case Y -> new AABB(box.minX, plane, box.minZ, box.maxX, plane, box.maxZ);
            case Z -> new AABB(box.minX, box.minY, plane, box.maxX, box.maxY, plane);
        };
    }

    private static double fallbackBoundary(BlockPos supportPos, Direction side) {
        return switch (side) {
            case DOWN -> supportPos.getY() + 1.0D;
            case UP -> supportPos.getY();
            case NORTH -> supportPos.getZ() + 1.0D;
            case SOUTH -> supportPos.getZ();
            case EAST -> supportPos.getX();
            case WEST -> supportPos.getX() + 1.0D;
        };
    }

    public record AttachmentPatch(Direction side, double plane, AABB faceBounds) {
        public double min(Direction.Axis axis) {
            return axisMin(faceBounds, axis);
        }

        public double max(Direction.Axis axis) {
            return axisMax(faceBounds, axis);
        }

        private double area() {
            return switch (side.getAxis()) {
                case X -> faceBounds.getYsize() * faceBounds.getZsize();
                case Y -> faceBounds.getXsize() * faceBounds.getZsize();
                case Z -> faceBounds.getXsize() * faceBounds.getYsize();
            };
        }
    }
}
