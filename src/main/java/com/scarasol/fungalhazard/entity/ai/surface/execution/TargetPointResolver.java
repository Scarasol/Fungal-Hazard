package com.scarasol.fungalhazard.entity.ai.surface.execution;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceShapeGeometry;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;

public class TargetPointResolver {

    private static final int MAX_PROJECTION_STEPS = 8;

    public Vec3 resolveAnchorPoint(SurfaceWorldView world, SurfacePathNode node, SurfaceTraversalBody body) {
        BlockPos supportPos = node.pos().relative(node.side());
        Vec3 surfacePoint = SurfaceShapeGeometry.attachmentSurfacePoint(world, supportPos, node.side());
        Vec3 point = switch (node.side()) {
            case DOWN -> new Vec3(surfacePoint.x, surfacePoint.y + body.halfHeight(), surfacePoint.z);
            case UP -> new Vec3(surfacePoint.x, surfacePoint.y - body.halfHeight(), surfacePoint.z);
            case NORTH -> new Vec3(surfacePoint.x, surfacePoint.y, surfacePoint.z + body.halfWidth());
            case SOUTH -> new Vec3(surfacePoint.x, surfacePoint.y, surfacePoint.z - body.halfWidth());
            case EAST -> new Vec3(surfacePoint.x - body.halfWidth(), surfacePoint.y, surfacePoint.z);
            case WEST -> new Vec3(surfacePoint.x + body.halfWidth(), surfacePoint.y, surfacePoint.z);
        };
        return projectAnchorOutOfCollision(world, body, point, orderedAnchorAxes(node.side()));
    }

    @Nullable
    public Vec3 resolveSameCellPivot(SurfaceWorldView world, SurfaceTraversalBody body, SurfacePathNode fromNode, SurfacePathNode toNode) {
        if (!fromNode.pos().equals(toNode.pos())) {
            return null;
        }

        if (fromNode.side().getAxis() == toNode.side().getAxis()) {
            return projectTransitionPointOutOfCollision(world, body, Vec3.atCenterOf(fromNode.pos()), EnumSet.of(fromNode.side().getAxis()));
        }

        BlockPos fromSupport = fromNode.pos().relative(fromNode.side());
        BlockPos toSupport = toNode.pos().relative(toNode.side());
        Vec3 cellCenter = Vec3.atCenterOf(fromNode.pos());
        Vec3 point = new Vec3(
                pivotAxisCoordinate(world, body, Direction.Axis.X, fromNode.side(), fromSupport, toNode.side(), toSupport, cellCenter.x),
                pivotAxisCoordinate(world, body, Direction.Axis.Y, fromNode.side(), fromSupport, toNode.side(), toSupport, cellCenter.y),
                pivotAxisCoordinate(world, body, Direction.Axis.Z, fromNode.side(), fromSupport, toNode.side(), toSupport, cellCenter.z)
        );
        return projectTransitionPointOutOfCollision(world, body, point, EnumSet.of(fromNode.side().getAxis(), toNode.side().getAxis()));
    }

    public Vec3 resolveSharedSupportPivot(SurfaceWorldView world, SurfaceTraversalBody body, BlockPos sharedSupport, SurfacePathNode fromNode, SurfacePathNode toNode) {
        Vec3 fromPoint = resolveAnchorPoint(world, fromNode, body);
        Vec3 toPoint = resolveAnchorPoint(world, toNode, body);
        Vec3 point = new Vec3(
                pivotAxisCoordinate(world, body, Direction.Axis.X, fromNode.side(), sharedSupport, toNode.side(), sharedSupport, (fromPoint.x + toPoint.x) * 0.5D),
                pivotAxisCoordinate(world, body, Direction.Axis.Y, fromNode.side(), sharedSupport, toNode.side(), sharedSupport, (fromPoint.y + toPoint.y) * 0.5D),
                pivotAxisCoordinate(world, body, Direction.Axis.Z, fromNode.side(), sharedSupport, toNode.side(), sharedSupport, (fromPoint.z + toPoint.z) * 0.5D)
        );
        return projectTransitionPointOutOfCollision(world, body, point, EnumSet.of(fromNode.side().getAxis(), toNode.side().getAxis()));
    }

    private static double pivotAxisCoordinate(SurfaceWorldView world,
                                              SurfaceTraversalBody body,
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
            return supportTouchCoordinate(world, firstSupport, firstSide, body);
        }
        if (secondSide.getAxis() == axis) {
            return supportTouchCoordinate(world, secondSupport, secondSide, body);
        }
        return fallback;
    }

    private static double supportTouchCoordinate(SurfaceWorldView world, BlockPos supportPos, Direction side, SurfaceTraversalBody body) {
        double surfaceCoordinate = SurfaceShapeGeometry.attachmentSurfaceCoordinate(world, supportPos, side);
        return switch (side) {
            case EAST -> surfaceCoordinate - body.halfWidth();
            case WEST -> surfaceCoordinate + body.halfWidth();
            case UP -> surfaceCoordinate - body.halfHeight();
            case DOWN -> surfaceCoordinate + body.halfHeight();
            case SOUTH -> surfaceCoordinate - body.halfWidth();
            case NORTH -> surfaceCoordinate + body.halfWidth();
        };
    }

    private static Vec3 projectAnchorOutOfCollision(SurfaceWorldView world,
                                                    SurfaceTraversalBody body,
                                                    Vec3 point,
                                                    List<Direction.Axis> preferredAxes) {
        Vec3 current = point;
        for (int iteration = 0; iteration < MAX_PROJECTION_STEPS; iteration++) {
            List<AABB> collidingBoxes = SurfaceShapeGeometry.collectCollidingBoxes(world, body.aabbAt(current));
            if (collidingBoxes.isEmpty()) {
                return current;
            }

            Translation bestTranslation = null;
            for (Direction.Axis axis : preferredAxes) {
                Translation translation = bestAxisEscape(current, body, collidingBoxes, axis);
                if (translation == null) {
                    continue;
                }
                bestTranslation = chooseBetter(bestTranslation, translation);
            }

            if (bestTranslation == null) {
                return current;
            }

            current = switch (bestTranslation.axis()) {
                case X -> current.add(bestTranslation.distance(), 0.0D, 0.0D);
                case Y -> current.add(0.0D, bestTranslation.distance(), 0.0D);
                case Z -> current.add(0.0D, 0.0D, bestTranslation.distance());
            };
        }

        return current;
    }

    private static Vec3 projectTransitionPointOutOfCollision(SurfaceWorldView world,
                                                             SurfaceTraversalBody body,
                                                             Vec3 point,
                                                             EnumSet<Direction.Axis> lockedAxes) {
        Vec3 current = point;
        for (int iteration = 0; iteration < MAX_PROJECTION_STEPS; iteration++) {
            AABB box = body.aabbAt(current);
            Translation bestTranslation = null;

            for (AABB collisionBox : SurfaceShapeGeometry.collectCollidingBoxes(world, box)) {
                Translation candidate = bestEscape(current, body, collisionBox, lockedAxes);
                if (candidate != null && (bestTranslation == null || Math.abs(candidate.distance()) < Math.abs(bestTranslation.distance()))) {
                    bestTranslation = candidate;
                }
            }

            if (bestTranslation == null) {
                return current;
            }

            current = switch (bestTranslation.axis()) {
                case X -> current.add(bestTranslation.distance(), 0.0D, 0.0D);
                case Y -> current.add(0.0D, bestTranslation.distance(), 0.0D);
                case Z -> current.add(0.0D, 0.0D, bestTranslation.distance());
            };
        }

        return current;
    }

    private static List<Direction.Axis> orderedAnchorAxes(Direction side) {
        return switch (side) {
            case DOWN, UP -> List.of(Direction.Axis.X, Direction.Axis.Z);
            case EAST, WEST -> List.of(Direction.Axis.Z, Direction.Axis.Y);
            case NORTH, SOUTH -> List.of(Direction.Axis.X, Direction.Axis.Y);
        };
    }

    @Nullable
    private static Translation bestAxisEscape(Vec3 point,
                                              SurfaceTraversalBody body,
                                              List<AABB> collidingBoxes,
                                              Direction.Axis axis) {
        Translation best = null;
        for (AABB collisionBox : collidingBoxes) {
            Translation candidate = switch (axis) {
                case X -> escapeAlongAxis(point.x, body.halfWidth(), collisionBox.minX, collisionBox.maxX, Direction.Axis.X);
                case Y -> escapeAlongAxis(point.y, body.halfHeight(), collisionBox.minY, collisionBox.maxY, Direction.Axis.Y);
                case Z -> escapeAlongAxis(point.z, body.halfWidth(), collisionBox.minZ, collisionBox.maxZ, Direction.Axis.Z);
            };
            best = chooseBetter(best, candidate);
        }
        return best;
    }

    @Nullable
    private static Translation bestEscape(Vec3 point,
                                          SurfaceTraversalBody body,
                                          AABB collisionBox,
                                          EnumSet<Direction.Axis> lockedAxes) {
        Translation best = null;
        if (!lockedAxes.contains(Direction.Axis.X)) {
            best = chooseBetter(best, escapeAlongAxis(point.x, body.halfWidth(), collisionBox.minX, collisionBox.maxX, Direction.Axis.X));
        }
        if (!lockedAxes.contains(Direction.Axis.Y)) {
            best = chooseBetter(best, escapeAlongAxis(point.y, body.halfHeight(), collisionBox.minY, collisionBox.maxY, Direction.Axis.Y));
        }
        if (!lockedAxes.contains(Direction.Axis.Z)) {
            best = chooseBetter(best, escapeAlongAxis(point.z, body.halfWidth(), collisionBox.minZ, collisionBox.maxZ, Direction.Axis.Z));
        }
        return best;
    }

    private static Translation chooseBetter(@Nullable Translation current, Translation candidate) {
        if (current == null) {
            return candidate;
        }
        return Math.abs(candidate.distance()) < Math.abs(current.distance()) ? candidate : current;
    }

    private static Translation escapeAlongAxis(double center,
                                               double halfExtent,
                                               double boxMin,
                                               double boxMax,
                                               Direction.Axis axis) {
        double boxCenter = (boxMin + boxMax) * 0.5D;
        double target = center <= boxCenter
                ? boxMin - halfExtent
                : boxMax + halfExtent;
        return new Translation(axis, target - center);
    }

    private record Translation(Direction.Axis axis, double distance) {
    }
}
