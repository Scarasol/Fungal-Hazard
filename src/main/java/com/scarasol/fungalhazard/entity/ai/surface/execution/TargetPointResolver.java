package com.scarasol.fungalhazard.entity.ai.surface.execution;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceShapeGeometry;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

public class TargetPointResolver {

    private static final int MAX_PROJECTION_STEPS = 8;
    private static final double EDGE_OVERLAP_MARGIN = 0.05D;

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
        boolean tryNonFloorAnchor = node.side() == Direction.UP;
        if (tryNonFloorAnchor) {
            Vec3 ceilingCandidate = resolveNonFloorAnchorPoint(world, body, supportPos, surfacePoint, point, node.side());
            if (ceilingCandidate != null) {
                return ceilingCandidate;
            }
        }
        return projectAnchorOutOfCollision(world, body, point, orderedAnchorAxes(node.side()));
    }

    @Nullable
    private static Vec3 resolveNonFloorAnchorPoint(SurfaceWorldView world,
                                                   SurfaceTraversalBody body,
                                                   BlockPos supportPos,
                                                   Vec3 surfacePoint,
                                                   Vec3 fallbackPoint,
                                                   Direction side) {
        List<AABB> supportBoxes = SurfaceShapeGeometry.translatedBoxes(world, supportPos);
        if (supportBoxes.isEmpty()) {
            return null;
        }

        Direction.Axis[] freeAxes = freeAnchorAxes(side);
        double[] minimums = {Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY};
        double[] maximums = {Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY};
        for (AABB box : supportBoxes) {
            if (!touchesAttachmentPlane(box, side, axisValue(surfacePoint, side.getAxis()))) {
                continue;
            }
            for (int i = 0; i < freeAxes.length; i++) {
                minimums[i] = Math.min(minimums[i], axisMin(box, freeAxes[i]));
                maximums[i] = Math.max(maximums[i], axisMax(box, freeAxes[i]));
            }
        }

        for (int i = 0; i < freeAxes.length; i++) {
            if (!Double.isFinite(minimums[i]) || !Double.isFinite(maximums[i])) {
                return null;
            }
        }

        Vec3 best = null;
        double bestScore = Double.POSITIVE_INFINITY;
        double[] firstAxisCandidates = anchorAxisCandidates(
                axisValue(fallbackPoint, freeAxes[0]),
                minimums[0],
                maximums[0],
                axisHalfExtent(body, freeAxes[0]),
                side == Direction.UP
        );
        double[] secondAxisCandidates = anchorAxisCandidates(
                axisValue(fallbackPoint, freeAxes[1]),
                minimums[1],
                maximums[1],
                axisHalfExtent(body, freeAxes[1]),
                side == Direction.UP
        );
        for (double firstAxisCandidate : firstAxisCandidates) {
            for (double secondAxisCandidate : secondAxisCandidates) {
                if (side == Direction.UP
                        && isEdgeTangentCandidate(firstAxisCandidate, minimums[0], maximums[0], axisHalfExtent(body, freeAxes[0]))
                        && isEdgeTangentCandidate(secondAxisCandidate, minimums[1], maximums[1], axisHalfExtent(body, freeAxes[1]))) {
                    continue;
                }
                Vec3 candidate = withAxis(fallbackPoint, freeAxes[0], firstAxisCandidate);
                candidate = withAxis(candidate, freeAxes[1], secondAxisCandidate);
                Vec3 projected = projectAnchorOutOfCollision(
                        world,
                        body,
                        candidate,
                        orderedAnchorAxes(side)
                );
                if (SurfaceShapeGeometry.collides(world, body.aabbAt(projected))) {
                    continue;
                }

                double score = projected.distanceToSqr(fallbackPoint);
                if (best == null || score < bestScore) {
                    best = projected;
                    bestScore = score;
                }
            }
        }
        return best;
    }

    private static boolean isEdgeTangentCandidate(double coordinate,
                                                  double min,
                                                  double max,
                                                  double halfExtent) {
        double minTangent = min - halfExtent;
        double maxTangent = max + halfExtent;
        double tangentThreshold = EDGE_OVERLAP_MARGIN * 1.5D;
        return Math.abs(coordinate - minTangent) <= tangentThreshold
                || Math.abs(coordinate - maxTangent) <= tangentThreshold;
    }

    private static boolean touchesAttachmentPlane(AABB box, Direction side, double planeCoordinate) {
        return switch (side) {
            case DOWN -> Math.abs(box.maxY - planeCoordinate) <= 1.0E-6D;
            case UP -> Math.abs(box.minY - planeCoordinate) <= 1.0E-6D;
            case NORTH -> Math.abs(box.maxZ - planeCoordinate) <= 1.0E-6D;
            case SOUTH -> Math.abs(box.minZ - planeCoordinate) <= 1.0E-6D;
            case EAST -> Math.abs(box.minX - planeCoordinate) <= 1.0E-6D;
            case WEST -> Math.abs(box.maxX - planeCoordinate) <= 1.0E-6D;
        };
    }

    private static Direction.Axis[] freeAnchorAxes(Direction side) {
        return switch (side) {
            case DOWN, UP -> new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Z};
            case EAST, WEST -> new Direction.Axis[]{Direction.Axis.Z, Direction.Axis.Y};
            case NORTH, SOUTH -> new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Y};
        };
    }

    private static double axisHalfExtent(SurfaceTraversalBody body, Direction.Axis axis) {
        return axis == Direction.Axis.Y ? body.halfHeight() : body.halfWidth();
    }

    private static double[] anchorAxisCandidates(double center,
                                                 double min,
                                                 double max,
                                                 double halfExtent,
                                                 boolean allowEdgeTangent) {
        List<Double> values = new ArrayList<>();
        addCandidate(values, center);
        addCandidate(values, (min + max) * 0.5D);
        if (allowEdgeTangent) {
            addCandidate(values, min - halfExtent);
            addCandidate(values, max + halfExtent);
        }
        addCandidate(values, min - halfExtent + EDGE_OVERLAP_MARGIN);
        addCandidate(values, max + halfExtent - EDGE_OVERLAP_MARGIN);
        addCandidate(values, min + halfExtent);
        addCandidate(values, max - halfExtent);
        addCandidate(values, ((min - halfExtent + EDGE_OVERLAP_MARGIN) + center) * 0.5D);
        addCandidate(values, ((max + halfExtent - EDGE_OVERLAP_MARGIN) + center) * 0.5D);

        double[] result = new double[values.size()];
        for (int i = 0; i < values.size(); i++) {
            result[i] = values.get(i);
        }
        return result;
    }

    private static void addCandidate(List<Double> values, double candidate) {
        for (double existing : values) {
            if (Math.abs(existing - candidate) <= 1.0E-6D) {
                return;
            }
        }
        values.add(candidate);
    }

    private static Vec3 withAxis(Vec3 source, Direction.Axis axis, double value) {
        return switch (axis) {
            case X -> new Vec3(value, source.y, source.z);
            case Y -> new Vec3(source.x, value, source.z);
            case Z -> new Vec3(source.x, source.y, value);
        };
    }

    private static double axisValue(Vec3 source, Direction.Axis axis) {
        return switch (axis) {
            case X -> source.x;
            case Y -> source.y;
            case Z -> source.z;
        };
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
