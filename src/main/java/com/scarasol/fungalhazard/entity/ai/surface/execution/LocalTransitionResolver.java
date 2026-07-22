package com.scarasol.fungalhazard.entity.ai.surface.execution;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/** Resolves one region-graph edge into a deterministic portal trajectory. */
public final class LocalTransitionResolver {

    private static final double MOVEMENT_EPSILON = Shapes.EPSILON;
    private static final double PORTAL_CLEARANCE = Shapes.EPSILON * 2.0D;

    @Nullable
    public LocalTransitionPlan resolve(SurfaceWorldView world,
                                       SurfaceTraversalBody body,
                                       SurfacePathNode fromNode,
                                       SurfacePathNode toNode) {
        SurfaceNodeEvaluator evaluator = new SurfaceNodeEvaluator(world, body);
        SurfacePathNode resolvedFrom = evaluator.resolveNode(fromNode, Vec3.atCenterOf(fromNode.pos()));
        return resolvedFrom == null
                ? null
                : resolve(world, body, evaluator, resolvedFrom, toNode, evaluator.anchor(resolvedFrom));
    }

    @Nullable
    LocalTransitionPlan resolve(SurfaceWorldView world,
                                SurfaceTraversalBody body,
                                SurfaceNodeEvaluator evaluator,
                                SurfacePathNode fromNode,
                                SurfacePathNode toNode,
                                Vec3 startPoint) {
        if (world.collides(body.aabbAt(startPoint))) {
            return null;
        }

        SurfacePathNode resolvedFrom = evaluator.resolveNode(fromNode, startPoint);
        if (resolvedFrom == null) {
            return null;
        }
        SurfacePathNode resolvedTo = evaluator.resolveConnectedNode(resolvedFrom, toNode, startPoint);
        if (resolvedTo == null) {
            return null;
        }
        SurfaceNodeEvaluator.Portal portal = evaluator.portal(resolvedFrom, resolvedTo);
        if (portal == null) {
            return null;
        }

        Vec3 portalPoint = portal.point();
        Vec3 targetPoint = evaluator.anchor(resolvedTo, portalPoint);
        boolean changesSide = resolvedFrom.side() != resolvedTo.side();
        EnumSet<Direction> sourceSide = EnumSet.of(resolvedFrom.side());
        EnumSet<Direction> targetSide = EnumSet.of(resolvedTo.side());
        List<LocalWaypoint> waypoints;
        if (changesSide) {
            waypoints = resolveSideChangeWaypoints(
                    world, body, evaluator, resolvedFrom, resolvedTo, portal, startPoint
            );
            if (waypoints == null) {
                return null;
            }
        } else {
            waypoints = List.of(new LocalWaypoint(
                    portalPoint,
                    WaypointRole.DIRECT,
                    sourceSide,
                    sourceSide
            ));
        }
        if (portalPoint.distanceToSqr(targetPoint) > MOVEMENT_EPSILON * MOVEMENT_EPSILON) {
            ArrayList<LocalWaypoint> withTarget = new ArrayList<>(waypoints);
            withTarget.add(new LocalWaypoint(
                    targetPoint,
                    WaypointRole.TARGET,
                    targetSide,
                    targetSide
            ));
            waypoints = compact(withTarget);
        }
        return new LocalTransitionPlan(
                transitionKind(resolvedFrom, resolvedTo),
                resolvedFrom,
                resolvedTo,
                startPoint,
                waypoints
        );
    }

    public String explainResolveFailure(SurfaceWorldView world,
                                        SurfaceTraversalBody body,
                                        SurfacePathNode fromNode,
                                        SurfacePathNode toNode) {
        SurfaceNodeEvaluator evaluator = new SurfaceNodeEvaluator(world, body);
        SurfacePathNode resolvedFrom = evaluator.resolveNode(fromNode, Vec3.atCenterOf(fromNode.pos()));
        if (resolvedFrom == null) {
            return "from-node-unoccupiable:" + evaluator.evaluate(fromNode).reason();
        }
        return explainResolveFailure(world, body, evaluator, resolvedFrom, toNode, evaluator.anchor(resolvedFrom));
    }

    String explainResolveFailure(SurfaceWorldView world,
                                 SurfaceTraversalBody body,
                                 SurfaceNodeEvaluator evaluator,
                                 SurfacePathNode fromNode,
                                 SurfacePathNode toNode,
                                 Vec3 startPoint) {
        if (world.collides(body.aabbAt(startPoint))) {
            return "start-point-collision:" + startPoint;
        }
        SurfacePathNode resolvedFrom = evaluator.resolveNode(fromNode, startPoint);
        if (resolvedFrom == null) {
            return "from-node-unoccupiable:" + evaluator.evaluate(fromNode).reason();
        }
        SurfacePathNode resolvedTo = evaluator.resolveConnectedNode(resolvedFrom, toNode, startPoint);
        if (resolvedTo == null) {
            SurfaceNodeEvaluator.Evaluation target = evaluator.evaluate(toNode);
            return target.occupiable()
                    ? "configuration-space-portal-closed"
                    : "to-node-unoccupiable:" + target.reason();
        }
        SurfaceNodeEvaluator.Portal portal = evaluator.portal(resolvedFrom, resolvedTo);
        if (portal == null) {
            return "configuration-space-portal-closed";
        }
        if (resolvedFrom.side() != resolvedTo.side()
                && resolveSideChangeWaypoints(
                world, body, evaluator, resolvedFrom, resolvedTo, portal, startPoint
        ) == null) {
            return "local-surface-approach-blocked";
        }
        return "resolved";
    }

    @Nullable
    LocalTransitionPlan remainingPlan(@Nullable LocalTransitionPlan source,
                                      int waypointIndex,
                                      Vec3 startPoint) {
        if (source == null || waypointIndex >= source.waypoints().size()) {
            return null;
        }
        return new LocalTransitionPlan(
                source.kind(),
                source.fromNode(),
                source.toNode(),
                startPoint,
                source.waypoints().subList(waypointIndex, source.waypoints().size())
        );
    }

    private static TransitionKind transitionKind(SurfacePathNode from, SurfacePathNode to) {
        if (from.side() == to.side()) {
            return TransitionKind.DIRECT;
        }
        if (from.pos().equals(to.pos())) {
            return TransitionKind.SAME_CELL_SIDE_SWITCH;
        }
        if (from.pos().relative(from.side()).equals(to.pos().relative(to.side()))) {
            return TransitionKind.SHARED_SUPPORT_CORNER;
        }
        return TransitionKind.SURFACE_BRIDGE;
    }

    @Nullable
    private static List<LocalWaypoint> resolveSideChangeWaypoints(SurfaceWorldView world,
                                                                   SurfaceTraversalBody body,
                                                                   SurfaceNodeEvaluator evaluator,
                                                                   SurfacePathNode from,
                                                                   SurfacePathNode to,
                                                                   SurfaceNodeEvaluator.Portal portal,
                                                                   Vec3 startPoint) {
        Vec3 portalPoint = portal.point();
        EnumSet<Direction> sourceSide = EnumSet.of(from.side());
        if (isValidAxisPath(world, body, evaluator, from, startPoint, List.of(portalPoint))) {
            return List.of(new LocalWaypoint(
                    portalPoint,
                    WaypointRole.PIVOT,
                    sourceSide,
                    portal.allowedSides()
            ));
        }

        Vec3 sourceApproach = evaluator.insetFromPortal(
                from,
                portalPoint,
                to.side().getAxis(),
                PORTAL_CLEARANCE
        );
        if (sourceApproach == null) {
            return null;
        }

        List<Vec3> approachPoints = firstValidAxisPath(
                world, body, evaluator, from, startPoint, sourceApproach
        );
        if (approachPoints == null) {
            return null;
        }

        ArrayList<LocalWaypoint> waypoints = new ArrayList<>(approachPoints.size() + 1);
        for (Vec3 point : approachPoints) {
            if (point.distanceToSqr(portalPoint) > MOVEMENT_EPSILON * MOVEMENT_EPSILON) {
                waypoints.add(new LocalWaypoint(
                        point,
                        WaypointRole.ALIGNMENT,
                        sourceSide,
                        sourceSide
                ));
            }
        }
        waypoints.add(new LocalWaypoint(
                portalPoint,
                WaypointRole.PIVOT,
                sourceSide,
                portal.allowedSides()
        ));
        return compact(waypoints);
    }

    @Nullable
    private static List<Vec3> firstValidAxisPath(SurfaceWorldView world,
                                                  SurfaceTraversalBody body,
                                                  SurfaceNodeEvaluator evaluator,
                                                  SurfacePathNode source,
                                                  Vec3 start,
                                                  Vec3 target) {
        List<Direction.Axis> axes = tangentialAxes(source.side().getAxis());
        List<Vec3> first = axisPath(start, target, axes.get(0), axes.get(1));
        if (isValidAxisPath(world, body, evaluator, source, start, first)) {
            return first;
        }
        List<Vec3> second = axisPath(start, target, axes.get(1), axes.get(0));
        return isValidAxisPath(world, body, evaluator, source, start, second) ? second : null;
    }

    private static List<Vec3> axisPath(Vec3 start,
                                       Vec3 target,
                                       Direction.Axis firstAxis,
                                       Direction.Axis secondAxis) {
        ArrayList<Vec3> points = new ArrayList<>(3);
        Vec3 cursor = appendAxisPoint(points, start, target, firstAxis);
        cursor = appendAxisPoint(points, cursor, target, secondAxis);
        if (cursor.distanceToSqr(target) > MOVEMENT_EPSILON * MOVEMENT_EPSILON) {
            points.add(target);
        }
        return List.copyOf(points);
    }

    private static Vec3 appendAxisPoint(List<Vec3> points,
                                        Vec3 cursor,
                                        Vec3 target,
                                        Direction.Axis axis) {
        Vec3 next = cursor.with(axis, target.get(axis));
        if (cursor.distanceToSqr(next) > MOVEMENT_EPSILON * MOVEMENT_EPSILON) {
            points.add(next);
            return next;
        }
        return cursor;
    }

    private static boolean isValidAxisPath(SurfaceWorldView world,
                                           SurfaceTraversalBody body,
                                           SurfaceNodeEvaluator evaluator,
                                           SurfacePathNode source,
                                           Vec3 start,
                                           List<Vec3> points) {
        Vec3 cursor = start;
        for (Vec3 point : points) {
            if (!evaluator.occupies(source, point)) {
                return false;
            }
            if (!world.canMove(body.aabbAt(cursor), point.subtract(cursor))) {
                return false;
            }
            cursor = point;
        }
        return true;
    }

    private static List<Direction.Axis> tangentialAxes(Direction.Axis normal) {
        return switch (normal) {
            case X -> List.of(Direction.Axis.Y, Direction.Axis.Z);
            case Y -> List.of(Direction.Axis.X, Direction.Axis.Z);
            case Z -> List.of(Direction.Axis.X, Direction.Axis.Y);
        };
    }

    private static List<LocalWaypoint> compact(List<LocalWaypoint> candidates) {
        ArrayList<LocalWaypoint> result = new ArrayList<>(candidates.size());
        for (LocalWaypoint candidate : candidates) {
            if (!result.isEmpty()) {
                LocalWaypoint previous = result.get(result.size() - 1);
                if (previous.target().distanceToSqr(candidate.target()) <= 1.0E-12D
                        && previous.travelSides().equals(candidate.travelSides())
                        && previous.arrivalSides().equals(candidate.arrivalSides())) {
                    if (candidate.role() == WaypointRole.TARGET) {
                        result.set(result.size() - 1, candidate);
                    }
                    continue;
                }
            }
            result.add(candidate);
        }
        return List.copyOf(result);
    }
}
