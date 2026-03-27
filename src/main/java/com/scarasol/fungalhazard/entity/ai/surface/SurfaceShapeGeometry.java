package com.scarasol.fungalhazard.entity.ai.surface;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

public final class SurfaceShapeGeometry {

    public static final double INTERSECTION_EPSILON = 1.0E-6D;
    private static final double BROAD_FACE_MIN_SPAN = 0.75D;
    private static final double SURMOUNTABLE_HEIGHT_MIN = 1.0D + 1.0E-6D;
    private static final double ELEVATED_TOP_DELTA = 0.25D;
    private static final double THIN_OCCUPANT_MAX_THICKNESS = 0.25D;
    private static final double THIN_OCCUPANT_MIN_HEIGHT = 0.75D;

    private SurfaceShapeGeometry() {
    }

    public static boolean supportsAttachmentFace(SurfaceWorldView world, BlockPos supportPos, Direction side) {
        List<AABB> boxes = localBoxes(world.collisionShape(supportPos));
        if (boxes.isEmpty()) {
            return false;
        }

        if (hasBroadFace(boxes, side)) {
            return true;
        }

        return side == Direction.DOWN && isSurmountableBarrier(boxes);
    }

    public static boolean hasBroadAttachmentFace(SurfaceWorldView world, BlockPos supportPos, Direction side) {
        List<AABB> boxes = localBoxes(world.collisionShape(supportPos));
        return !boxes.isEmpty() && hasBroadFace(boxes, side);
    }

    public static boolean isSurmountableBarrierSupport(SurfaceWorldView world, BlockPos supportPos, Direction side) {
        if (side != Direction.DOWN) {
            return false;
        }
        List<AABB> boxes = localBoxes(world.collisionShape(supportPos));
        return !boxes.isEmpty() && hasSurmountableDownProfile(boxes);
    }

    public static boolean isTraversableThinOccupant(VoxelShape shape) {
        List<AABB> boxes = localBoxes(shape);
        if (boxes.isEmpty()) {
            return false;
        }
        if (hasBroadFace(boxes, Direction.DOWN) || hasBroadFace(boxes, Direction.UP)) {
            return false;
        }

        boolean hasBroadWallFace = hasBroadFace(boxes, Direction.NORTH)
                || hasBroadFace(boxes, Direction.SOUTH)
                || hasBroadFace(boxes, Direction.EAST)
                || hasBroadFace(boxes, Direction.WEST);
        if (!hasBroadWallFace) {
            return false;
        }

        for (AABB box : boxes) {
            if (!isBoundaryThinVerticalPanel(box)) {
                return false;
            }
        }
        return true;
    }

    public static double attachmentSurfaceCoordinate(SurfaceWorldView world, BlockPos supportPos, Direction side) {
        List<AABB> boxes = localBoxes(world.collisionShape(supportPos));
        if (boxes.isEmpty()) {
            return fallbackBoundary(supportPos, side);
        }

        List<AABB> candidateBoxes = attachmentCandidateBoxes(boxes, side);
        double localCoordinate = switch (side) {
            case DOWN -> maxCoordinate(candidateBoxes, Direction.Axis.Y);
            case UP -> minCoordinate(candidateBoxes, Direction.Axis.Y);
            case NORTH -> maxCoordinate(candidateBoxes, Direction.Axis.Z);
            case SOUTH -> minCoordinate(candidateBoxes, Direction.Axis.Z);
            case EAST -> minCoordinate(candidateBoxes, Direction.Axis.X);
            case WEST -> maxCoordinate(candidateBoxes, Direction.Axis.X);
        };
        return baseCoordinate(supportPos, side.getAxis()) + localCoordinate;
    }

    public static Vec3 attachmentSurfacePoint(SurfaceWorldView world, BlockPos supportPos, Direction side) {
        VoxelShape shape = world.collisionShape(supportPos);
        List<AABB> boxes = localBoxes(shape);
        if (boxes.isEmpty()) {
            return Vec3.atCenterOf(supportPos);
        }

        if (side == Direction.DOWN && isTraversableThinOccupant(shape)) {
            return new Vec3(
                    supportPos.getX() + 0.5D,
                    supportPos.getY() + maxCoordinate(boxes, Direction.Axis.Y),
                    supportPos.getZ() + 0.5D
            );
        }

        List<AABB> candidateBoxes = attachmentCandidateBoxes(boxes, side);
        AABB bounds = union(candidateBoxes);
        double x = baseCoordinate(supportPos, Direction.Axis.X) + switch (side) {
            case EAST -> minCoordinate(candidateBoxes, Direction.Axis.X);
            case WEST -> maxCoordinate(candidateBoxes, Direction.Axis.X);
            default -> (bounds.minX + bounds.maxX) * 0.5D;
        };
        double y = baseCoordinate(supportPos, Direction.Axis.Y) + switch (side) {
            case DOWN -> maxCoordinate(candidateBoxes, Direction.Axis.Y);
            case UP -> minCoordinate(candidateBoxes, Direction.Axis.Y);
            default -> (bounds.minY + bounds.maxY) * 0.5D;
        };
        double z = baseCoordinate(supportPos, Direction.Axis.Z) + switch (side) {
            case NORTH -> maxCoordinate(candidateBoxes, Direction.Axis.Z);
            case SOUTH -> minCoordinate(candidateBoxes, Direction.Axis.Z);
            default -> (bounds.minZ + bounds.maxZ) * 0.5D;
        };
        return new Vec3(x, y, z);
    }

    public static boolean collides(SurfaceWorldView world, AABB box) {
        return !collectCollidingBoxes(world, box).isEmpty();
    }

    public static List<AABB> collectCollidingBoxes(SurfaceWorldView world, AABB box) {
        List<AABB> colliding = new ArrayList<>();
        int minX = (int) Math.floor(box.minX + INTERSECTION_EPSILON) - 1;
        int minY = (int) Math.floor(box.minY + INTERSECTION_EPSILON) - 1;
        int minZ = (int) Math.floor(box.minZ + INTERSECTION_EPSILON) - 1;
        int maxX = (int) Math.ceil(box.maxX - INTERSECTION_EPSILON);
        int maxY = (int) Math.ceil(box.maxY - INTERSECTION_EPSILON);
        int maxZ = (int) Math.ceil(box.maxZ - INTERSECTION_EPSILON);

        if (maxX < minX || maxY < minY || maxZ < minZ) {
            return colliding;
        }

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    for (AABB translated : translatedBoxes(world, pos)) {
                        if (intersects(box, translated)) {
                            colliding.add(translated);
                        }
                    }
                }
            }
        }

        return colliding;
    }

    public static List<AABB> translatedBoxes(SurfaceWorldView world, BlockPos pos) {
        VoxelShape shape = world.collisionShape(pos);
        if (shape.isEmpty()) {
            return List.of();
        }
        List<AABB> translated = new ArrayList<>();
        for (AABB localBox : shape.toAabbs()) {
            translated.add(localBox.move(pos.getX(), pos.getY(), pos.getZ()));
        }
        return translated;
    }

    private static List<AABB> localBoxes(VoxelShape shape) {
        return shape.isEmpty() ? List.of() : shape.toAabbs();
    }

    private static boolean hasBroadFace(List<AABB> boxes, Direction side) {
        return !broadFaceBoxes(boxes, side).isEmpty();
    }

    private static List<AABB> attachmentCandidateBoxes(List<AABB> boxes, Direction side) {
        List<AABB> preferredBoxes = broadFaceBoxes(boxes, side);
        if (side == Direction.DOWN && hasElevatedTopBeyondBroadFace(boxes, preferredBoxes)) {
            double maxY = maxCoordinate(boxes, Direction.Axis.Y);
            List<AABB> topmost = new ArrayList<>();
            for (AABB box : boxes) {
                if (Math.abs(box.maxY - maxY) <= INTERSECTION_EPSILON) {
                    topmost.add(box);
                }
            }
            if (!topmost.isEmpty()) {
                return topmost;
            }
        }
        return preferredBoxes.isEmpty() ? boxes : preferredBoxes;
    }

    private static boolean isSurmountableBarrier(List<AABB> boxes) {
        return maxCoordinate(boxes, Direction.Axis.Y) >= SURMOUNTABLE_HEIGHT_MIN;
    }

    private static boolean hasSurmountableDownProfile(List<AABB> boxes) {
        List<AABB> broadDownFaces = broadFaceBoxes(boxes, Direction.DOWN);
        return (!hasBroadFace(boxes, Direction.DOWN) && isSurmountableBarrier(boxes))
                || hasElevatedTopBeyondBroadFace(boxes, broadDownFaces)
                || hasTopReachableThinPanel(boxes);
    }

    private static boolean hasTopReachableThinPanel(List<AABB> boxes) {
        if (boxes.isEmpty()) {
            return false;
        }
        for (AABB box : boxes) {
            if (!isBoundaryThinVerticalPanel(box)) {
                return false;
            }
        }
        return maxCoordinate(boxes, Direction.Axis.Y) >= THIN_OCCUPANT_MIN_HEIGHT;
    }

    private static boolean hasElevatedTopBeyondBroadFace(List<AABB> boxes, List<AABB> broadFaceBoxes) {
        if (broadFaceBoxes.isEmpty()) {
            return false;
        }
        return maxCoordinate(boxes, Direction.Axis.Y) - maxCoordinate(broadFaceBoxes, Direction.Axis.Y) >= ELEVATED_TOP_DELTA;
    }

    private static boolean isBoundaryThinVerticalPanel(AABB box) {
        double xSpan = box.maxX - box.minX;
        double ySpan = box.maxY - box.minY;
        double zSpan = box.maxZ - box.minZ;
        if (ySpan < THIN_OCCUPANT_MIN_HEIGHT) {
            return false;
        }

        boolean thinOnX = xSpan <= THIN_OCCUPANT_MAX_THICKNESS
                && zSpan >= BROAD_FACE_MIN_SPAN
                && touchesBoundary(box.minX, box.maxX, xSpan);
        boolean thinOnZ = zSpan <= THIN_OCCUPANT_MAX_THICKNESS
                && xSpan >= BROAD_FACE_MIN_SPAN
                && touchesBoundary(box.minZ, box.maxZ, zSpan);
        return thinOnX || thinOnZ;
    }

    private static boolean touchesBoundary(double min, double max, double span) {
        return Math.abs(min) <= INTERSECTION_EPSILON
                || Math.abs(1.0D - max) <= INTERSECTION_EPSILON
                || span >= 1.0D - INTERSECTION_EPSILON;
    }

    private static double faceSpan(AABB box, Direction side) {
        return switch (side.getAxis()) {
            case X -> box.maxY - box.minY;
            case Y -> box.maxX - box.minX;
            case Z -> box.maxX - box.minX;
        };
    }

    private static double secondaryFaceSpan(AABB box, Direction side) {
        return switch (side.getAxis()) {
            case X -> box.maxZ - box.minZ;
            case Y -> box.maxZ - box.minZ;
            case Z -> box.maxY - box.minY;
        };
    }

    private static List<AABB> broadFaceBoxes(List<AABB> boxes, Direction side) {
        List<AABB> preferred = new ArrayList<>();
        for (AABB box : boxes) {
            if (faceSpan(box, side) >= BROAD_FACE_MIN_SPAN && secondaryFaceSpan(box, side) >= BROAD_FACE_MIN_SPAN) {
                preferred.add(box);
            }
        }
        return preferred;
    }

    private static double minCoordinate(List<AABB> boxes, Direction.Axis axis) {
        double min = Double.POSITIVE_INFINITY;
        for (AABB box : boxes) {
            min = Math.min(min, axisMin(box, axis));
        }
        return min;
    }

    private static double maxCoordinate(List<AABB> boxes, Direction.Axis axis) {
        double max = Double.NEGATIVE_INFINITY;
        for (AABB box : boxes) {
            max = Math.max(max, axisMax(box, axis));
        }
        return max;
    }

    private static double axisMin(AABB box, Direction.Axis axis) {
        return switch (axis) {
            case X -> box.minX;
            case Y -> box.minY;
            case Z -> box.minZ;
        };
    }

    private static double axisMax(AABB box, Direction.Axis axis) {
        return switch (axis) {
            case X -> box.maxX;
            case Y -> box.maxY;
            case Z -> box.maxZ;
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

    private static double baseCoordinate(BlockPos pos, Direction.Axis axis) {
        return switch (axis) {
            case X -> pos.getX();
            case Y -> pos.getY();
            case Z -> pos.getZ();
        };
    }

    private static AABB union(List<AABB> boxes) {
        AABB current = boxes.get(0);
        for (int i = 1; i < boxes.size(); i++) {
            current = current.minmax(boxes.get(i));
        }
        return current;
    }

    private static boolean intersects(AABB left, AABB right) {
        return left.maxX > right.minX + INTERSECTION_EPSILON
                && left.minX < right.maxX - INTERSECTION_EPSILON
                && left.maxY > right.minY + INTERSECTION_EPSILON
                && left.minY < right.maxY - INTERSECTION_EPSILON
                && left.maxZ > right.minZ + INTERSECTION_EPSILON
                && left.minZ < right.maxZ - INTERSECTION_EPSILON;
    }
}
