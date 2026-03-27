package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;
import com.scarasol.fungalhazard.entity.ai.surface.test.GridWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

public final class SampledSurfaceTransitionOracle {

    private static final double SAMPLE_SPACING = 0.1D;
    private static final double CONTACT_EPSILON = 1.0E-3D;
    private static final double INTERSECTION_EPSILON = 1.0E-6D;

    public ValidationResult validatePath(GridWorldView world, SurfaceTraversalBody body, List<SurfacePathNode> path) {
        if (path.size() < 2) {
            return ValidationResult.success();
        }

        for (int i = 1; i < path.size(); i++) {
            ValidationResult edgeResult = validateTransition(world, body, path.get(i - 1), path.get(i));
            if (!edgeResult.valid()) {
                return new ValidationResult(false, i - 1, edgeResult.failureKind(), "edge " + (i - 1) + ": " + edgeResult.message());
            }
        }

        return ValidationResult.success();
    }

    public ValidationResult validateTransition(GridWorldView world, SurfaceTraversalBody body, SurfacePathNode fromNode, SurfacePathNode toNode) {
        List<TransitionSegment> segments = buildSegments(body, fromNode, toNode);
        if (segments == null) {
            return new ValidationResult(false, -1, FailureKind.UNCLASSIFIED_TRANSITION,
                    "unsupported transition from " + fromNode + " to " + toNode);
        }

        for (TransitionSegment segment : segments) {
            ValidationResult result = validateSegment(world, body, segment);
            if (!result.valid()) {
                return result;
            }
        }

        return ValidationResult.success();
    }

    private ValidationResult validateSegment(GridWorldView world, SurfaceTraversalBody body, TransitionSegment segment) {
        Vec3 delta = segment.to().subtract(segment.from());
        double distance = delta.length();
        int steps = Math.max(1, (int) Math.ceil(distance / SAMPLE_SPACING));

        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            Vec3 point = segment.from().lerp(segment.to(), t);
            AABB box = body.aabbAt(point);

            if (collides(world, box)) {
                return new ValidationResult(false, -1, FailureKind.COLLISION,
                        "collision at " + point + " on segment " + segment);
            }
            if (!hasSupport(world, box, segment.allowedSides())) {
                return new ValidationResult(false, -1, FailureKind.ATTACHMENT_LOSS,
                        "lost support at " + point + " on segment " + segment);
            }
        }

        return ValidationResult.success();
    }

    private static List<TransitionSegment> buildSegments(SurfaceTraversalBody body, SurfacePathNode fromNode, SurfacePathNode toNode) {
        Vec3 fromPoint = anchorPoint(fromNode, body);
        Vec3 toPoint = anchorPoint(toNode, body);

        if (fromNode.side() == toNode.side()) {
            return List.of(new TransitionSegment(fromPoint, toPoint, EnumSet.of(fromNode.side())));
        }

        if (fromNode.pos().equals(toNode.pos())) {
            Vec3 pivot = pivotForSameCell(body, fromNode, toNode);
            if (pivot == null) {
                return null;
            }
            EnumSet<Direction> transitionSides = EnumSet.of(fromNode.side(), toNode.side());

            return List.of(
                    new TransitionSegment(fromPoint, pivot, transitionSides),
                    new TransitionSegment(pivot, toPoint, transitionSides)
            );
        }

        BlockPos sharedSupport = fromNode.pos().relative(fromNode.side());
        if (sharedSupport.equals(toNode.pos().relative(toNode.side())) && fromNode.side().getAxis() != toNode.side().getAxis()) {
            Vec3 pivot = pivotForSharedSupport(body, sharedSupport, fromNode, toNode);
            EnumSet<Direction> transitionSides = EnumSet.of(fromNode.side(), toNode.side());
            return List.of(
                    new TransitionSegment(fromPoint, pivot, transitionSides),
                    new TransitionSegment(pivot, toPoint, transitionSides)
            );
        }

        return null;
    }

    private static Vec3 pivotForSameCell(SurfaceTraversalBody body, SurfacePathNode fromNode, SurfacePathNode toNode) {
        if (fromNode.side().getAxis() == toNode.side().getAxis()) {
            Vec3 center = Vec3.atCenterOf(fromNode.pos());
            return center;
        }

        BlockPos fromSupport = fromNode.pos().relative(fromNode.side());
        BlockPos toSupport = toNode.pos().relative(toNode.side());
        Vec3 cellCenter = Vec3.atCenterOf(fromNode.pos());
        return new Vec3(
                pivotAxisCoordinate(body, Direction.Axis.X, fromNode.side(), fromSupport, toNode.side(), toSupport, cellCenter.x),
                pivotAxisCoordinate(body, Direction.Axis.Y, fromNode.side(), fromSupport, toNode.side(), toSupport, cellCenter.y),
                pivotAxisCoordinate(body, Direction.Axis.Z, fromNode.side(), fromSupport, toNode.side(), toSupport, cellCenter.z)
        );
    }

    private static Vec3 pivotForSharedSupport(SurfaceTraversalBody body, BlockPos sharedSupport, SurfacePathNode fromNode, SurfacePathNode toNode) {
        Vec3 fromPoint = anchorPoint(fromNode, body);
        Vec3 toPoint = anchorPoint(toNode, body);
        return new Vec3(
                pivotAxisCoordinate(body, Direction.Axis.X, fromNode.side(), sharedSupport, toNode.side(), sharedSupport, (fromPoint.x + toPoint.x) * 0.5D),
                pivotAxisCoordinate(body, Direction.Axis.Y, fromNode.side(), sharedSupport, toNode.side(), sharedSupport, (fromPoint.y + toPoint.y) * 0.5D),
                pivotAxisCoordinate(body, Direction.Axis.Z, fromNode.side(), sharedSupport, toNode.side(), sharedSupport, (fromPoint.z + toPoint.z) * 0.5D)
        );
    }

    private static double pivotAxisCoordinate(SurfaceTraversalBody body,
                                              Direction.Axis axis,
                                              Direction firstSide,
                                              BlockPos firstSupport,
                                              Direction secondSide,
                                              BlockPos secondSupport,
                                              double fallback) {
        if (firstSide.getAxis() == axis && secondSide.getAxis() == axis) {
            return fallback;
        }
        if (firstSide.getAxis() == axis) {
            return supportTouchCoordinate(firstSupport, firstSide, body);
        }
        if (secondSide.getAxis() == axis) {
            return supportTouchCoordinate(secondSupport, secondSide, body);
        }
        return fallback;
    }

    private static Vec3 anchorPoint(SurfacePathNode node, SurfaceTraversalBody body) {
        Vec3 center = Vec3.atCenterOf(node.pos());
        double offset = (1.0D - body.sizeOnAxis(node.side().getAxis())) * 0.5D;
        return center.add(
                node.side().getStepX() * offset,
                node.side().getStepY() * offset,
                node.side().getStepZ() * offset
        );
    }

    private static double supportTouchCoordinate(BlockPos supportPos, Direction side, SurfaceTraversalBody body) {
        return switch (side) {
            case EAST -> supportPos.getX() - body.halfWidth();
            case WEST -> supportPos.getX() + 1.0D + body.halfWidth();
            case UP -> supportPos.getY() - body.halfHeight();
            case DOWN -> supportPos.getY() + 1.0D + body.halfHeight();
            case SOUTH -> supportPos.getZ() - body.halfWidth();
            case NORTH -> supportPos.getZ() + 1.0D + body.halfWidth();
        };
    }

    private static boolean hasSupport(GridWorldView world, AABB box, EnumSet<Direction> allowedSides) {
        for (Direction side : allowedSides) {
            AABB nudged = box.move(
                    side.getStepX() * CONTACT_EPSILON,
                    side.getStepY() * CONTACT_EPSILON,
                    side.getStepZ() * CONTACT_EPSILON
            );
            if (collides(world, nudged)) {
                return true;
            }
        }

        List<Direction> sides = new ArrayList<>(allowedSides);
        for (int i = 0; i < sides.size(); i++) {
            for (int j = i + 1; j < sides.size(); j++) {
                Direction first = sides.get(i);
                Direction second = sides.get(j);
                AABB nudged = box.move(
                        (first.getStepX() + second.getStepX()) * CONTACT_EPSILON,
                        (first.getStepY() + second.getStepY()) * CONTACT_EPSILON,
                        (first.getStepZ() + second.getStepZ()) * CONTACT_EPSILON
                );
                if (collides(world, nudged)) {
                    return true;
                }
            }
        }

        return false;
    }

    private static boolean collides(GridWorldView world, AABB box) {
        int minX = (int) Math.floor(box.minX + INTERSECTION_EPSILON);
        int minY = (int) Math.floor(box.minY + INTERSECTION_EPSILON);
        int minZ = (int) Math.floor(box.minZ + INTERSECTION_EPSILON);
        int maxX = (int) Math.ceil(box.maxX - INTERSECTION_EPSILON) - 1;
        int maxY = (int) Math.ceil(box.maxY - INTERSECTION_EPSILON) - 1;
        int maxZ = (int) Math.ceil(box.maxZ - INTERSECTION_EPSILON) - 1;

        if (maxX < minX || maxY < minY || maxZ < minZ) {
            return false;
        }

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos blockPos = new BlockPos(x, y, z);
                    if (!world.isSolid(blockPos)) {
                        continue;
                    }
                    if (intersectsUnitBlock(box, x, y, z)) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private static boolean intersectsUnitBlock(AABB box, int x, int y, int z) {
        return box.maxX > x + INTERSECTION_EPSILON
                && box.minX < x + 1.0D - INTERSECTION_EPSILON
                && box.maxY > y + INTERSECTION_EPSILON
                && box.minY < y + 1.0D - INTERSECTION_EPSILON
                && box.maxZ > z + INTERSECTION_EPSILON
                && box.minZ < z + 1.0D - INTERSECTION_EPSILON;
    }

    public enum FailureKind {
        COLLISION,
        ATTACHMENT_LOSS,
        UNCLASSIFIED_TRANSITION
    }

    public record ValidationResult(boolean valid, int edgeIndex, FailureKind failureKind, String message) {
        public static ValidationResult success() {
            return new ValidationResult(true, -1, null, "");
        }
    }

    private record TransitionSegment(Vec3 from, Vec3 to, EnumSet<Direction> allowedSides) {
        private TransitionSegment {
            allowedSides = EnumSet.copyOf(allowedSides);
        }
    }
}
