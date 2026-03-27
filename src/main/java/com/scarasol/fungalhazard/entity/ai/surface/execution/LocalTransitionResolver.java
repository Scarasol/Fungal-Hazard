package com.scarasol.fungalhazard.entity.ai.surface.execution;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceShapeGeometry;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

public class LocalTransitionResolver {

    private static final double AXIS_EPSILON = 1.0E-6D;

    private final TargetPointResolver targetPointResolver;
    private final SurfaceEdgeValidator edgeValidator;

    public LocalTransitionResolver() {
        this(new TargetPointResolver(), new SurfaceEdgeValidator());
    }

    public LocalTransitionResolver(TargetPointResolver targetPointResolver) {
        this(targetPointResolver, new SurfaceEdgeValidator());
    }

    public LocalTransitionResolver(TargetPointResolver targetPointResolver, SurfaceEdgeValidator edgeValidator) {
        this.targetPointResolver = targetPointResolver;
        this.edgeValidator = edgeValidator;
    }

    @Nullable
    public LocalTransitionPlan resolve(SurfaceWorldView world, SurfaceTraversalBody body, SurfacePathNode fromNode, SurfacePathNode toNode) {
        Vec3 startPoint = targetPointResolver.resolveAnchorPoint(world, fromNode, body);
        Vec3 targetPoint = targetPointResolver.resolveAnchorPoint(world, toNode, body);

        if (fromNode.side() == toNode.side()) {
            return resolveDirectPlan(world, body, fromNode, toNode, startPoint, targetPoint);
        }

        if (fromNode.pos().equals(toNode.pos())) {
            Vec3 pivot = targetPointResolver.resolveSameCellPivot(world, body, fromNode, toNode);
            if (pivot == null) {
                return null;
            }

            EnumSet<Direction> transitionSides = EnumSet.of(fromNode.side(), toNode.side());
            return new LocalTransitionPlan(
                    TransitionKind.SAME_CELL_SIDE_SWITCH,
                    fromNode,
                    toNode,
                    startPoint,
                    List.of(
                            new LocalWaypoint(pivot, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, transitionSides)
                    )
            );
        }

        BlockPos sharedSupport = fromNode.pos().relative(fromNode.side());
        if (sharedSupport.equals(toNode.pos().relative(toNode.side())) && fromNode.side().getAxis() != toNode.side().getAxis()) {
            LocalTransitionPlan sharedSupportPlan = resolveSharedSupportCornerPlan(
                    world,
                    body,
                    sharedSupport,
                    fromNode,
                    toNode,
                    startPoint,
                    targetPoint
            );
            if (sharedSupportPlan != null) {
                return sharedSupportPlan;
            }
        }

        return null;
    }

    private LocalTransitionPlan resolveDirectPlan(SurfaceWorldView world,
                                                  SurfaceTraversalBody body,
                                                  SurfacePathNode fromNode,
                                                  SurfacePathNode toNode,
                                                  Vec3 startPoint,
                                                  Vec3 targetPoint) {
        EnumSet<Direction> allowedSides = EnumSet.of(fromNode.side());
        Vec3 adjustedStartPoint = startPoint;
        Vec3 adjustedTargetPoint = targetPoint;

        LocalTransitionPlan thinPanelBypassPlan = resolveThinPanelBypassPlan(
                world,
                body,
                fromNode,
                toNode,
                adjustedStartPoint,
                adjustedTargetPoint,
                allowedSides
        );
        if (thinPanelBypassPlan != null) {
            return thinPanelBypassPlan;
        }

        LocalTransitionPlan surmountPlan = resolveBarrierSurmountPlan(world, body, fromNode, toNode, adjustedStartPoint, adjustedTargetPoint, allowedSides);
        if (surmountPlan != null) {
            return surmountPlan;
        }

        LocalTransitionPlan lowClearanceStepPlan = resolveLowClearanceStepPlan(world, body, fromNode, toNode, adjustedStartPoint, adjustedTargetPoint, allowedSides);
        if (lowClearanceStepPlan != null) {
            return lowClearanceStepPlan;
        }

        LocalTransitionPlan steppedPlan = resolveSteppedDirectPlan(world, body, fromNode, toNode, adjustedStartPoint, adjustedTargetPoint, allowedSides);
        if (steppedPlan != null) {
            return steppedPlan;
        }

        LocalTransitionPlan directPlan = new LocalTransitionPlan(
                TransitionKind.DIRECT,
                fromNode,
                toNode,
                adjustedStartPoint,
                List.of(new LocalWaypoint(adjustedTargetPoint, WaypointRole.DIRECT, allowedSides))
        );
        if (edgeValidator.validate(world, body, directPlan).valid()) {
            return directPlan;
        }

        List<Direction.Axis> varyingAxes = orderedVaryingAxes(adjustedStartPoint, adjustedTargetPoint);
        if (varyingAxes.size() < 2) {
            return directPlan;
        }

        for (List<Direction.Axis> order : orderedAxisPermutations(varyingAxes)) {
            LocalTransitionPlan candidate = buildBufferedDirectPlan(fromNode, toNode, adjustedStartPoint, adjustedTargetPoint, allowedSides, order);
            if (edgeValidator.validate(world, body, candidate).valid()) {
                return candidate;
            }
        }

        return directPlan;
    }

    @Nullable
    private LocalTransitionPlan resolveSharedSupportCornerPlan(SurfaceWorldView world,
                                                               SurfaceTraversalBody body,
                                                               BlockPos sharedSupport,
                                                               SurfacePathNode fromNode,
                                                               SurfacePathNode toNode,
                                                               Vec3 startPoint,
                                                               Vec3 targetPoint) {
        EnumSet<Direction> transitionSides = EnumSet.of(fromNode.side(), toNode.side());
        List<Vec3> pivotCandidates = sharedSupportPivotCandidates(world, body, sharedSupport, fromNode, toNode, startPoint, targetPoint);
        for (Vec3 pivot : pivotCandidates) {
            LocalTransitionPlan candidate = new LocalTransitionPlan(
                    TransitionKind.SHARED_SUPPORT_CORNER,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(pivot, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, transitionSides)
                    )
            );
            if (edgeValidator.validate(world, body, candidate).valid()) {
                return candidate;
            }
        }
        return null;
    }

    @Nullable
    private LocalTransitionPlan resolveThinPanelBypassPlan(SurfaceWorldView world,
                                                           SurfaceTraversalBody body,
                                                           SurfacePathNode fromNode,
                                                           SurfacePathNode toNode,
                                                           Vec3 startPoint,
                                                           Vec3 targetPoint,
                                                           EnumSet<Direction> floorSides) {
        if (fromNode.side() != Direction.DOWN || toNode.side() != Direction.DOWN) {
            return null;
        }

        int dx = toNode.pos().getX() - fromNode.pos().getX();
        int dz = toNode.pos().getZ() - fromNode.pos().getZ();
        int dy = toNode.pos().getY() - fromNode.pos().getY();
        if (dy != 0) {
            return null;
        }
        int moveDistance = Math.abs(dx) + Math.abs(dz);
        if (moveDistance < 2) {
            return null;
        }

        Direction.Axis moveAxis = dx != 0 ? Direction.Axis.X : Direction.Axis.Z;
        int moveSign = moveAxis == Direction.Axis.X ? Integer.signum(dx) : Integer.signum(dz);
        BlockPos intervening = fromNode.pos().relative(sideForAxis(moveAxis, moveSign));
        VoxelShape shape = world.collisionShape(intervening);
        if (shape.isEmpty() || !SurfaceShapeGeometry.isTraversableThinOccupant(shape)) {
            return null;
        }

        PanelTransitionContext panel = panelTransitionContext(world, intervening, moveAxis, false);
        if (panel == null) {
            return null;
        }

        Direction barrierSide = sideForAxis(moveAxis, moveSign);
        EnumSet<Direction> climbSides = EnumSet.of(Direction.DOWN, barrierSide);
        double clearance = body.halfWidth() + 1.0E-3D;
        double entryFace = moveSign > 0 ? panel.minCoordinate() : panel.maxCoordinate();
        double exitFace = moveSign > 0 ? panel.maxCoordinate() : panel.minCoordinate();
        double contactAxis = entryFace - moveSign * clearance;
        double clearAxis = exitFace + moveSign * clearance;
        Vec3 contact = withAxis(startPoint, moveAxis, contactAxis);
        double liftY = panel.topY() + body.halfHeight() + 1.0E-3D;
        Vec3 lift = withAxis(contact, Direction.Axis.Y, liftY);
        Vec3 over = withAxis(lift, moveAxis, clearAxis);
        Vec3 cruise = withAxis(over, moveAxis, axisValue(targetPoint, moveAxis));
        Vec3 settle = withAxis(cruise, Direction.Axis.Y, targetPoint.y);
        Vec3 forwardTarget = forwardClearThinPanelTarget(
                world,
                body,
                withAxis(settle, moveAxis, preferredThinPanelTargetAxis(targetPoint, clearAxis, moveAxis, moveSign)),
                moveAxis,
                moveSign
        );

        LocalTransitionPlan candidate = new LocalTransitionPlan(
                TransitionKind.SURMOUNT_THIN_PANEL,
                fromNode,
                toNode,
                startPoint,
                compactWaypoints(
                        new LocalWaypoint(contact, WaypointRole.DIRECT, floorSides),
                        new LocalWaypoint(lift, WaypointRole.PIVOT, climbSides),
                        new LocalWaypoint(over, WaypointRole.PIVOT, climbSides),
                        new LocalWaypoint(cruise, WaypointRole.PIVOT, climbSides),
                        new LocalWaypoint(settle, WaypointRole.PIVOT, floorSides),
                        new LocalWaypoint(forwardTarget, WaypointRole.TARGET, floorSides)
                )
        );
        return edgeValidator.validate(world, body, candidate).valid() ? candidate : null;
    }

    private static double preferredThinPanelTargetAxis(Vec3 targetPoint,
                                                       double clearAxis,
                                                       Direction.Axis moveAxis,
                                                       int moveSign) {
        double targetAxis = axisValue(targetPoint, moveAxis);
        double clearanceAxis = clearAxis - moveSign * 1.0E-3D;
        return moveSign > 0
                ? Math.max(targetAxis, clearanceAxis)
                : Math.min(targetAxis, clearanceAxis);
    }

    private static Vec3 forwardClearThinPanelTarget(SurfaceWorldView world,
                                                    SurfaceTraversalBody body,
                                                    Vec3 targetPoint,
                                                    Direction.Axis moveAxis,
                                                    int moveSign) {
        Vec3 current = targetPoint;
        for (int step = 0; step < 6; step++) {
            if (!SurfaceShapeGeometry.collides(world, body.aabbAt(current))) {
                return current;
            }
            current = withAxis(current, moveAxis, axisValue(current, moveAxis) + moveSign * 0.1D);
        }
        return current;
    }

    @Nullable
    private LocalTransitionPlan resolveTraversableThinSurmountPlan(SurfaceWorldView world,
                                                                   SurfaceTraversalBody body,
                                                                   SurfacePathNode fromNode,
                                                                   SurfacePathNode toNode,
                                                                   Vec3 startPoint,
                                                                   Vec3 targetPoint,
                                                                   EnumSet<Direction> floorSides,
                                                                   Direction.Axis moveAxis,
                                                                   int moveSign) {
        PanelTransitionContext panel = panelTransitionContext(world, fromNode.pos(), toNode.pos(), moveAxis, moveSign);
        if (panel == null) {
            return null;
        }

        Direction barrierSide = sideForAxis(moveAxis, moveSign);
        EnumSet<Direction> climbSides = EnumSet.of(Direction.DOWN, barrierSide);
        double clearance = body.halfWidth() + 1.0E-3D;
        double entryFace = moveSign > 0 ? panel.minCoordinate() : panel.maxCoordinate();
        double exitFace = moveSign > 0 ? panel.maxCoordinate() : panel.minCoordinate();
        double contactAxis = panel.sourceCell()
                ? axisValue(startPoint, moveAxis)
                : entryFace - moveSign * clearance;
        double clearAxis = exitFace + moveSign * clearance;
        boolean targetIsThinSupport = containsTraversableThinOccupant(world, toNode.pos());
        Vec3 panelTopTarget = targetIsThinSupport
                ? withAxis(targetPoint, moveAxis, clearAxis - moveSign * 1.0E-3D)
                : targetPoint;
        Vec3 contact = withAxis(startPoint, moveAxis, contactAxis);
        double liftY = panel.topY() + body.halfHeight() + 1.0E-3D;
        Vec3 lift = withAxis(contact, Direction.Axis.Y, liftY);
        Vec3 over = withAxis(lift, moveAxis, clearAxis);
        Vec3 settle = withAxis(over, Direction.Axis.Y, panelTopTarget.y);
        Vec3 handoff = withAxis(settle, moveAxis, axisValue(panelTopTarget, moveAxis));

        LocalTransitionPlan candidate = new LocalTransitionPlan(
                TransitionKind.SURMOUNT_THIN_PANEL,
                fromNode,
                toNode,
                startPoint,
                compactWaypoints(
                        new LocalWaypoint(contact, WaypointRole.DIRECT, floorSides),
                        new LocalWaypoint(lift, WaypointRole.PIVOT, climbSides),
                        new LocalWaypoint(over, WaypointRole.PIVOT, climbSides),
                        new LocalWaypoint(settle, WaypointRole.PIVOT, floorSides),
                        new LocalWaypoint(handoff, WaypointRole.DIRECT, floorSides),
                        new LocalWaypoint(panelTopTarget, WaypointRole.TARGET, floorSides)
                )
        );
        return edgeValidator.validate(world, body, candidate).valid() ? candidate : null;
    }

    @Nullable
    private LocalTransitionPlan resolveBarrierSurmountPlan(SurfaceWorldView world,
                                                           SurfaceTraversalBody body,
                                                           SurfacePathNode fromNode,
                                                           SurfacePathNode toNode,
                                                           Vec3 startPoint,
                                                           Vec3 targetPoint,
                                                           EnumSet<Direction> allowedSides) {
        if (fromNode.side() != Direction.DOWN || toNode.side() != Direction.DOWN) {
            return null;
        }

        BlockPos fromSupport = fromNode.pos().relative(Direction.DOWN);
        BlockPos toSupport = toNode.pos().relative(toNode.side());
        if (!SurfaceShapeGeometry.isSurmountableBarrierSupport(world, toSupport, Direction.DOWN)) {
            return null;
        }
        if (SurfaceShapeGeometry.hasBroadAttachmentFace(world, toSupport, Direction.DOWN)) {
            return null;
        }

        int dx = toNode.pos().getX() - fromNode.pos().getX();
        int dz = toNode.pos().getZ() - fromNode.pos().getZ();
        if (Math.abs(dx) + Math.abs(dz) != 1 || toNode.pos().getY() != fromNode.pos().getY()) {
            return null;
        }

        Direction.Axis moveAxis = dx != 0 ? Direction.Axis.X : Direction.Axis.Z;
        Direction.Axis lateralAxis = moveAxis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        int moveSign = moveAxis == Direction.Axis.X ? Integer.signum(dx) : Integer.signum(dz);
        Direction barrierSide = sideForAxis(moveAxis, moveSign);

        double supportPlaneY = startPoint.y - body.halfHeight();
        LocalTransitionPlan faceClimbPlan = resolveBarrierFaceClimbPlan(
                world,
                body,
                fromNode,
                toNode,
                startPoint,
                targetPoint,
                allowedSides,
                moveAxis,
                moveSign,
                barrierSide,
                supportPlaneY
        );
        if (faceClimbPlan != null) {
            return faceClimbPlan;
        }

        double[] lateralTargets = candidateLateralTargets(world, toSupport, lateralAxis, body, supportPlaneY);
        double[] backoffs = {0.35D, 0.25D, 0.15D};
        double[] handoffFractions = {0.55D, 0.35D, 0.15D};

        for (double lateralTarget : lateralTargets) {
            Vec3 shifted = withAxis(startPoint, lateralAxis, lateralTarget);
            for (double backoff : backoffs) {
                Vec3 approach = withAxis(shifted, moveAxis, axisValue(targetPoint, moveAxis) - moveSign * backoff);
                Vec3 lifted = withAxis(approach, Direction.Axis.Y, targetPoint.y);

                for (double handoffFraction : handoffFractions) {
                    double centeredLateral = lerp(lateralTarget, axisValue(targetPoint, lateralAxis), handoffFraction);
                    double handoffMove = axisValue(targetPoint, moveAxis) - moveSign * Math.max(0.02D, backoff * 0.5D * (1.0D - handoffFraction));
                    Vec3 handoff = withAxis(
                            withAxis(lifted, lateralAxis, centeredLateral),
                            moveAxis,
                            handoffMove
                    );

                    LocalTransitionPlan candidate = new LocalTransitionPlan(
                            TransitionKind.SURMOUNT_BARRIER,
                            fromNode,
                            toNode,
                            startPoint,
                            List.of(
                                    new LocalWaypoint(shifted, WaypointRole.DIRECT, allowedSides),
                                    new LocalWaypoint(approach, WaypointRole.DIRECT, allowedSides),
                                    new LocalWaypoint(lifted, WaypointRole.PIVOT, allowedSides),
                                    new LocalWaypoint(handoff, WaypointRole.PIVOT, allowedSides),
                                    new LocalWaypoint(targetPoint, WaypointRole.TARGET, allowedSides)
                            )
                    );
                    if (edgeValidator.validate(world, body, candidate).valid()) {
                        return candidate;
                    }
                }
            }
        }

        return null;
    }

    @Nullable
    private LocalTransitionPlan resolveLowClearanceStepPlan(SurfaceWorldView world,
                                                            SurfaceTraversalBody body,
                                                            SurfacePathNode fromNode,
                                                            SurfacePathNode toNode,
                                                            Vec3 startPoint,
                                                            Vec3 targetPoint,
                                                            EnumSet<Direction> allowedSides) {
        if (fromNode.side() != Direction.DOWN || toNode.side() != Direction.DOWN) {
            return null;
        }

        int dx = toNode.pos().getX() - fromNode.pos().getX();
        int dz = toNode.pos().getZ() - fromNode.pos().getZ();
        int dy = toNode.pos().getY() - fromNode.pos().getY();
        if (Math.abs(dx) + Math.abs(dz) != 1 || dy != 1) {
            return null;
        }

        Direction.Axis moveAxis = dx != 0 ? Direction.Axis.X : Direction.Axis.Z;
        int moveSign = moveAxis == Direction.Axis.X ? Integer.signum(dx) : Integer.signum(dz);
        Direction climbSide = sideForAxis(moveAxis, -moveSign);
        BlockPos toSupport = toNode.pos().relative(Direction.DOWN);
        double supportPlaneY = startPoint.y - body.halfHeight();
        double contactAxis = barrierFaceContactCoordinate(world, toSupport, moveAxis, moveSign, body.halfWidth(), supportPlaneY);
        double targetAxis = axisValue(targetPoint, moveAxis);
        EnumSet<Direction> climbSides = EnumSet.of(Direction.DOWN, climbSide);
        double[] handoffFractions = {0.15D, 0.35D, 0.55D, 0.75D};

        for (double handoffFraction : handoffFractions) {
            Vec3 contact = withAxis(startPoint, moveAxis, contactAxis);
            Vec3 climb = withAxis(contact, Direction.Axis.Y, targetPoint.y);
            Vec3 handoff = withAxis(climb, moveAxis, lerp(contactAxis, targetAxis, handoffFraction));
            List<LocalWaypoint> waypoints = compactWaypoints(
                    new LocalWaypoint(contact, WaypointRole.DIRECT, allowedSides),
                    new LocalWaypoint(climb, WaypointRole.PIVOT, climbSides),
                    new LocalWaypoint(handoff, WaypointRole.PIVOT, climbSides),
                    new LocalWaypoint(targetPoint, WaypointRole.TARGET, allowedSides)
            );
            LocalTransitionPlan candidate = new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    waypoints
            );
            if (edgeValidator.validate(world, body, candidate).valid()) {
                return candidate;
            }
        }

        return null;
    }

    @Nullable
    private LocalTransitionPlan resolveSteppedDirectPlan(SurfaceWorldView world,
                                                         SurfaceTraversalBody body,
                                                         SurfacePathNode fromNode,
                                                         SurfacePathNode toNode,
                                                         Vec3 startPoint,
                                                         Vec3 targetPoint,
                                                         EnumSet<Direction> allowedSides) {
        if (fromNode.side() != toNode.side()) {
            return null;
        }
        if (fromNode.side() != Direction.DOWN && fromNode.side() != Direction.UP) {
            return null;
        }

        int dx = toNode.pos().getX() - fromNode.pos().getX();
        int dz = toNode.pos().getZ() - fromNode.pos().getZ();
        int dy = toNode.pos().getY() - fromNode.pos().getY();
        if (Math.abs(dx) + Math.abs(dz) != 1 || Math.abs(dy) > 1) {
            return null;
        }

        if (Math.abs(startPoint.y - targetPoint.y) <= 1.0E-6D) {
            return null;
        }

        Direction.Axis moveAxis = dx != 0 ? Direction.Axis.X : Direction.Axis.Z;
        int moveSign = moveAxis == Direction.Axis.X ? Integer.signum(dx) : Integer.signum(dz);
        Direction transitionSide = sideForAxis(moveAxis, -moveSign);
        EnumSet<Direction> surfaceSides = EnumSet.of(fromNode.side());
        EnumSet<Direction> transitionSides = EnumSet.of(fromNode.side(), transitionSide);
        double fromAxis = axisValue(startPoint, moveAxis);
        double toAxis = axisValue(targetPoint, moveAxis);
        double boundary = (fromAxis + toAxis) * 0.5D;
        double handoffOffset = Math.min(0.2D, body.halfWidth() * 0.25D + 0.05D);
        BlockPos toSupport = toNode.pos().relative(toNode.side());
        double supportPlaneY = fromNode.side() == Direction.DOWN
                ? startPoint.y - body.halfHeight()
                : startPoint.y + body.halfHeight();
        double sourceSideAxis = targetPoint.y > startPoint.y
                ? barrierFaceContactCoordinate(
                        world,
                        toSupport,
                        moveAxis,
                        moveSign,
                        body.halfWidth(),
                        supportPlaneY
                )
                : boundary - moveSign * handoffOffset;
        double targetSideAxis = boundary + moveSign * handoffOffset;
        boolean steppingUp = targetPoint.y > startPoint.y;

        for (LocalTransitionPlan candidate : steppedCandidates(
                fromNode,
                toNode,
                startPoint,
                targetPoint,
                surfaceSides,
                transitionSides,
                fromNode.side(),
                moveAxis,
                sourceSideAxis,
                targetSideAxis,
                steppingUp
        )) {
            if (edgeValidator.validate(world, body, candidate).valid()) {
                return candidate;
            }
        }

        return null;
    }

    private static List<LocalTransitionPlan> steppedCandidates(SurfacePathNode fromNode,
                                                               SurfacePathNode toNode,
                                                               Vec3 startPoint,
                                                               Vec3 targetPoint,
                                                               EnumSet<Direction> floorSides,
                                                               EnumSet<Direction> transitionSides,
                                                               Direction supportSide,
                                                               Direction.Axis moveAxis,
                                                               double sourceSideAxis,
                                                               double targetSideAxis,
                                                               boolean steppingUp) {
        List<LocalTransitionPlan> candidates = new ArrayList<>();
        boolean ceilingTraversal = supportSide == Direction.UP;

        if (steppingUp && !ceilingTraversal) {
            Vec3 faceContact = withAxis(startPoint, moveAxis, sourceSideAxis);
            Vec3 climb = withAxis(faceContact, Direction.Axis.Y, targetPoint.y);
            Vec3 enter = withAxis(climb, moveAxis, axisValue(targetPoint, moveAxis));
            candidates.add(new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(faceContact, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(climb, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(enter, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, floorSides)
                    )
            ));

            Vec3 earlyEnter = withAxis(startPoint, moveAxis, targetSideAxis);
            Vec3 earlyClimb = withAxis(earlyEnter, Direction.Axis.Y, targetPoint.y);
            candidates.add(new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(earlyEnter, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(earlyClimb, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, floorSides)
                    )
            ));
        } else if (!steppingUp && !ceilingTraversal) {
            Vec3 faceContact = withAxis(startPoint, moveAxis, sourceSideAxis);
            Vec3 overhang = withAxis(faceContact, moveAxis, axisValue(targetPoint, moveAxis));
            Vec3 descend = withAxis(overhang, Direction.Axis.Y, targetPoint.y);
            candidates.add(new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(faceContact, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(overhang, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(descend, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, floorSides)
                    )
            ));

            Vec3 boundaryHandoff = withAxis(startPoint, moveAxis, targetSideAxis);
            Vec3 boundaryTraverse = withAxis(boundaryHandoff, moveAxis, axisValue(targetPoint, moveAxis));
            Vec3 boundaryDescend = withAxis(boundaryTraverse, Direction.Axis.Y, targetPoint.y);
            candidates.add(new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(boundaryHandoff, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(boundaryTraverse, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(boundaryDescend, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, floorSides)
                    )
            ));
        } else if (steppingUp) {
            Vec3 boundaryEnter = withAxis(startPoint, moveAxis, targetSideAxis);
            Vec3 traverse = withAxis(boundaryEnter, moveAxis, axisValue(targetPoint, moveAxis));
            Vec3 lift = withAxis(traverse, Direction.Axis.Y, targetPoint.y);
            candidates.add(new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(boundaryEnter, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(traverse, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(lift, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, floorSides)
                    )
            ));

            Vec3 targetAxisEnter = withAxis(startPoint, moveAxis, axisValue(targetPoint, moveAxis));
            Vec3 targetAxisLift = withAxis(targetAxisEnter, Direction.Axis.Y, targetPoint.y);
            candidates.add(new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(targetAxisEnter, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(targetAxisLift, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, floorSides)
                    )
            ));
        } else {
            Vec3 descend = withAxis(startPoint, Direction.Axis.Y, targetPoint.y);
            Vec3 boundaryExit = withAxis(descend, moveAxis, targetSideAxis);
            Vec3 traverse = withAxis(boundaryExit, moveAxis, axisValue(targetPoint, moveAxis));
            candidates.add(new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(descend, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(boundaryExit, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(traverse, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, floorSides)
                    )
            ));

            Vec3 boundaryDescend = withAxis(startPoint, moveAxis, targetSideAxis);
            Vec3 loweredBoundary = withAxis(boundaryDescend, Direction.Axis.Y, targetPoint.y);
            Vec3 targetEnter = withAxis(loweredBoundary, moveAxis, axisValue(targetPoint, moveAxis));
            candidates.add(new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(boundaryDescend, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(loweredBoundary, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(targetEnter, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, floorSides)
                    )
            ));
        }

        return candidates;
    }

    private static List<LocalWaypoint> compactWaypoints(LocalWaypoint... candidates) {
        List<LocalWaypoint> result = new ArrayList<>(candidates.length);
        Vec3 previous = null;
        for (LocalWaypoint candidate : candidates) {
            if (previous != null && samePoint(previous, candidate.target())) {
                continue;
            }
            result.add(candidate);
            previous = candidate.target();
        }
        return List.copyOf(result);
    }

    private List<Vec3> sharedSupportPivotCandidates(SurfaceWorldView world,
                                                    SurfaceTraversalBody body,
                                                    BlockPos sharedSupport,
                                                    SurfacePathNode fromNode,
                                                    SurfacePathNode toNode,
                                                    Vec3 startPoint,
                                                    Vec3 targetPoint) {
        List<Vec3> candidates = new ArrayList<>();
        addPivotCandidate(candidates, targetPointResolver.resolveSharedSupportPivot(world, body, sharedSupport, fromNode, toNode));

        Direction.Axis freeAxis = freeAxis(fromNode.side(), toNode.side());
        if (freeAxis == null) {
            return candidates;
        }

        Vec3 base = candidates.isEmpty()
                ? midpoint(startPoint, targetPoint)
                : candidates.get(0);
        double fromFree = axisValue(startPoint, freeAxis);
        double toFree = axisValue(targetPoint, freeAxis);
        double midpointFree = (fromFree + toFree) * 0.5D;

        addPivotCandidate(candidates, withAxis(base, freeAxis, fromFree));
        addPivotCandidate(candidates, withAxis(base, freeAxis, toFree));
        addPivotCandidate(candidates, withAxis(base, freeAxis, midpointFree));

        double span = Math.abs(fromFree - toFree);
        if (span > AXIS_EPSILON) {
            double quarter = span * 0.25D;
            double min = Math.min(fromFree, toFree);
            double max = Math.max(fromFree, toFree);
            addPivotCandidate(candidates, withAxis(base, freeAxis, min + quarter));
            addPivotCandidate(candidates, withAxis(base, freeAxis, max - quarter));
        }

        return List.copyOf(candidates);
    }

    private static void addPivotCandidate(List<Vec3> candidates, @Nullable Vec3 candidate) {
        if (candidate == null) {
            return;
        }
        for (Vec3 existing : candidates) {
            if (samePoint(existing, candidate)) {
                return;
            }
        }
        candidates.add(candidate);
    }

    @Nullable
    private LocalTransitionPlan resolveBarrierFaceClimbPlan(SurfaceWorldView world,
                                                            SurfaceTraversalBody body,
                                                            SurfacePathNode fromNode,
                                                            SurfacePathNode toNode,
                                                            Vec3 startPoint,
                                                            Vec3 targetPoint,
                                                            EnumSet<Direction> floorSides,
                                                            Direction.Axis moveAxis,
                                                            int moveSign,
                                                            Direction barrierSide,
                                                            double supportPlaneY) {
        BlockPos barrierSupport = toNode.pos().relative(Direction.DOWN);
        double contactAxis = barrierFaceContactCoordinate(world, barrierSupport, moveAxis, moveSign, body.halfWidth(), supportPlaneY);
        double[] handoffFractions = {0.35D, 0.65D, 1.0D};
        EnumSet<Direction> climbSides = EnumSet.of(Direction.DOWN, barrierSide);

        for (double handoffFraction : handoffFractions) {
            List<LocalWaypoint> waypoints = new ArrayList<>();
            Vec3 contact = withAxis(startPoint, moveAxis, contactAxis);
            if (!samePoint(startPoint, contact)) {
                waypoints.add(new LocalWaypoint(contact, WaypointRole.DIRECT, floorSides));
            }

            Vec3 climb = withAxis(contact, Direction.Axis.Y, targetPoint.y);
            if (!samePoint(contact, climb)) {
                waypoints.add(new LocalWaypoint(climb, WaypointRole.PIVOT, climbSides));
            }

            Vec3 handoff = withAxis(climb, moveAxis, lerp(contactAxis, axisValue(targetPoint, moveAxis), handoffFraction));
            if (!samePoint(climb, handoff) && !samePoint(handoff, targetPoint)) {
                waypoints.add(new LocalWaypoint(handoff, WaypointRole.PIVOT, climbSides));
            }

            waypoints.add(new LocalWaypoint(targetPoint, WaypointRole.TARGET, floorSides));
            LocalTransitionPlan candidate = new LocalTransitionPlan(
                    TransitionKind.SURMOUNT_BARRIER,
                    fromNode,
                    toNode,
                    startPoint,
                    List.copyOf(waypoints)
            );
            if (edgeValidator.validate(world, body, candidate).valid()) {
                return candidate;
            }
        }

        return null;
    }

    private static LocalTransitionPlan buildBufferedDirectPlan(SurfacePathNode fromNode,
                                                               SurfacePathNode toNode,
                                                               Vec3 startPoint,
                                                               Vec3 targetPoint,
                                                               EnumSet<Direction> allowedSides,
                                                               List<Direction.Axis> order) {
        List<LocalWaypoint> waypoints = new ArrayList<>();
        Vec3 current = startPoint;
        for (Direction.Axis axis : order) {
            Vec3 next = withAxis(current, axis, axisValue(targetPoint, axis));
            if (!samePoint(current, next)) {
                waypoints.add(new LocalWaypoint(next, WaypointRole.DIRECT, allowedSides));
                current = next;
            }
        }
        if (!samePoint(current, targetPoint)) {
            waypoints.add(new LocalWaypoint(targetPoint, WaypointRole.DIRECT, allowedSides));
        }

        return new LocalTransitionPlan(
                TransitionKind.DIRECT_BUFFERED,
                fromNode,
                toNode,
                startPoint,
                waypoints
        );
    }

    private static List<Direction.Axis> orderedVaryingAxes(Vec3 from, Vec3 to) {
        List<Direction.Axis> axes = new ArrayList<>(3);
        if (Math.abs(from.x - to.x) > AXIS_EPSILON) {
            axes.add(Direction.Axis.X);
        }
        if (Math.abs(from.y - to.y) > AXIS_EPSILON) {
            axes.add(Direction.Axis.Y);
        }
        if (Math.abs(from.z - to.z) > AXIS_EPSILON) {
            axes.add(Direction.Axis.Z);
        }
        axes.sort((left, right) -> Double.compare(axisDelta(from, to, left), axisDelta(from, to, right)));
        return axes;
    }

    private static List<List<Direction.Axis>> orderedAxisPermutations(List<Direction.Axis> axes) {
        List<Direction.Axis> ascending = new ArrayList<>(axes);
        List<List<Direction.Axis>> permutations = new ArrayList<>();
        permute(ascending, 0, permutations);
        permutations.sort((left, right) -> Integer.compare(priority(left, axes), priority(right, axes)));
        return permutations;
    }

    private static int priority(List<Direction.Axis> order, List<Direction.Axis> original) {
        int score = 0;
        for (int i = 0; i < order.size(); i++) {
            score += original.indexOf(order.get(i)) * (i + 1);
        }
        return score;
    }

    private static void permute(List<Direction.Axis> axes, int index, List<List<Direction.Axis>> output) {
        if (index >= axes.size()) {
            output.add(List.copyOf(axes));
            return;
        }
        for (int i = index; i < axes.size(); i++) {
            swap(axes, index, i);
            permute(axes, index + 1, output);
            swap(axes, index, i);
        }
    }

    private static void swap(List<Direction.Axis> axes, int left, int right) {
        if (left == right) {
            return;
        }
        Direction.Axis value = axes.get(left);
        axes.set(left, axes.get(right));
        axes.set(right, value);
    }

    private static boolean samePoint(Vec3 left, Vec3 right) {
        return left.distanceToSqr(right) <= AXIS_EPSILON * AXIS_EPSILON;
    }

    private static Vec3 withAxis(Vec3 source, Direction.Axis axis, double value) {
        return switch (axis) {
            case X -> new Vec3(value, source.y, source.z);
            case Y -> new Vec3(source.x, value, source.z);
            case Z -> new Vec3(source.x, source.y, value);
        };
    }

    @Nullable
    private static Direction.Axis freeAxis(Direction first, Direction second) {
        for (Direction.Axis axis : Direction.Axis.values()) {
            if (axis != first.getAxis() && axis != second.getAxis()) {
                return axis;
            }
        }
        return null;
    }

    private static Vec3 midpoint(Vec3 left, Vec3 right) {
        return new Vec3(
                (left.x + right.x) * 0.5D,
                (left.y + right.y) * 0.5D,
                (left.z + right.z) * 0.5D
        );
    }

    private static double axisValue(Vec3 point, Direction.Axis axis) {
        return switch (axis) {
            case X -> point.x;
            case Y -> point.y;
            case Z -> point.z;
        };
    }

    private static double axisDelta(Vec3 from, Vec3 to, Direction.Axis axis) {
        return Math.abs(axisValue(from, axis) - axisValue(to, axis));
    }

    private static double[] candidateLateralTargets(SurfaceWorldView world,
                                                    BlockPos supportPos,
                                                    Direction.Axis lateralAxis,
                                                    SurfaceTraversalBody body,
                                                    double supportPlaneY) {
        List<net.minecraft.world.phys.AABB> boxes = com.scarasol.fungalhazard.entity.ai.surface.SurfaceShapeGeometry.translatedBoxes(world, supportPos);
        if (boxes.isEmpty()) {
            return new double[0];
        }

        List<net.minecraft.world.phys.AABB> obstructing = new ArrayList<>();
        for (net.minecraft.world.phys.AABB box : boxes) {
            if (box.maxY > supportPlaneY + 1.0E-6D) {
                obstructing.add(box);
            }
        }
        if (obstructing.isEmpty()) {
            obstructing = boxes;
        }

        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        for (net.minecraft.world.phys.AABB box : obstructing) {
            min = Math.min(min, axisMin(box, lateralAxis));
            max = Math.max(max, axisMax(box, lateralAxis));
        }

        double clearance = body.halfWidth() + 0.05D;
        return new double[]{
                min - clearance,
                max + clearance
        };
    }

    private static double barrierFaceContactCoordinate(SurfaceWorldView world,
                                                       BlockPos supportPos,
                                                       Direction.Axis moveAxis,
                                                       int moveSign,
                                                       double halfWidth,
                                                       double supportPlaneY) {
        List<net.minecraft.world.phys.AABB> boxes = com.scarasol.fungalhazard.entity.ai.surface.SurfaceShapeGeometry.translatedBoxes(world, supportPos);
        if (boxes.isEmpty()) {
            return baseCoordinate(supportPos, moveAxis) + 0.5D;
        }

        List<net.minecraft.world.phys.AABB> obstructing = new ArrayList<>();
        for (net.minecraft.world.phys.AABB box : boxes) {
            if (box.maxY > supportPlaneY + 1.0E-6D) {
                obstructing.add(box);
            }
        }
        if (obstructing.isEmpty()) {
            obstructing = boxes;
        }

        return moveSign > 0
                ? minCoordinate(obstructing, moveAxis) - halfWidth
                : maxCoordinate(obstructing, moveAxis) + halfWidth;
    }

    private static double axisMin(net.minecraft.world.phys.AABB box, Direction.Axis axis) {
        return switch (axis) {
            case X -> box.minX;
            case Y -> box.minY;
            case Z -> box.minZ;
        };
    }

    private static double axisMax(net.minecraft.world.phys.AABB box, Direction.Axis axis) {
        return switch (axis) {
            case X -> box.maxX;
            case Y -> box.maxY;
            case Z -> box.maxZ;
        };
    }

    private static double minCoordinate(List<net.minecraft.world.phys.AABB> boxes, Direction.Axis axis) {
        double min = Double.POSITIVE_INFINITY;
        for (net.minecraft.world.phys.AABB box : boxes) {
            min = Math.min(min, axisMin(box, axis));
        }
        return min;
    }

    private static double maxCoordinate(List<net.minecraft.world.phys.AABB> boxes, Direction.Axis axis) {
        double max = Double.NEGATIVE_INFINITY;
        for (net.minecraft.world.phys.AABB box : boxes) {
            max = Math.max(max, axisMax(box, axis));
        }
        return max;
    }

    private static double baseCoordinate(BlockPos pos, Direction.Axis axis) {
        return switch (axis) {
            case X -> pos.getX();
            case Y -> pos.getY();
            case Z -> pos.getZ();
        };
    }

    private static Direction sideForAxis(Direction.Axis axis, int sign) {
        return switch (axis) {
            case X -> sign >= 0 ? Direction.EAST : Direction.WEST;
            case Y -> throw new IllegalArgumentException("surmount axis cannot be vertical");
            case Z -> sign >= 0 ? Direction.SOUTH : Direction.NORTH;
        };
    }

    private static double lerp(double start, double end, double t) {
        return start + (end - start) * t;
    }

    private static boolean containsTraversableThinOccupant(SurfaceWorldView world, BlockPos pos) {
        VoxelShape shape = world.collisionShape(pos);
        return !shape.isEmpty() && SurfaceShapeGeometry.isTraversableThinOccupant(shape);
    }

    private static Vec3 adjustDirectPointForTraversableThinOccupant(SurfaceWorldView world,
                                                                    SurfaceTraversalBody body,
                                                                    SurfacePathNode node,
                                                                    Vec3 point,
                                                                    Direction.Axis moveAxis,
                                                                    int moveSign) {
        VoxelShape shape = world.collisionShape(node.pos());
        if (shape.isEmpty() || !SurfaceShapeGeometry.isTraversableThinOccupant(shape)) {
            return point;
        }

        Vec3 current = point;
        List<AABB> boxes = shape.toAabbs();
        double moveCoordinate = biasedMoveAxisCoordinate(boxes, node.pos(), moveAxis, moveSign, body.halfWidth());
        if (!Double.isNaN(moveCoordinate)) {
            current = withAxis(current, moveAxis, moveCoordinate);
        }

        Direction.Axis lateralAxis = moveAxis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        double lateralCoordinate = biasedLateralAxisCoordinate(boxes, node.pos(), lateralAxis, body.halfWidth(), axisValue(current, lateralAxis));
        if (!Double.isNaN(lateralCoordinate)) {
            current = withAxis(current, lateralAxis, lateralCoordinate);
        }

        return current;
    }

    private static double biasedMoveAxisCoordinate(List<AABB> boxes,
                                                   BlockPos cellPos,
                                                   Direction.Axis axis,
                                                   int moveSign,
                                                   double halfWidth) {
        Double best = null;
        for (AABB box : boxes) {
            if (!isBoundaryThinPanelOnAxis(box, axis)) {
                continue;
            }
            double candidate = moveSign > 0
                    ? baseCoordinate(cellPos, axis) + axisMax(box, axis) + halfWidth
                    : baseCoordinate(cellPos, axis) + axisMin(box, axis) - halfWidth;
            best = best == null
                    ? candidate
                    : moveSign > 0
                    ? Math.max(best, candidate)
                    : Math.min(best, candidate);
        }
        return best == null ? Double.NaN : best;
    }

    private static double biasedLateralAxisCoordinate(List<AABB> boxes,
                                                      BlockPos cellPos,
                                                      Direction.Axis axis,
                                                      double halfWidth,
                                                      double preferred) {
        double minAllowed = Double.NEGATIVE_INFINITY;
        double maxAllowed = Double.POSITIVE_INFINITY;
        boolean constrained = false;
        for (AABB box : boxes) {
            if (!isBoundaryThinPanelOnAxis(box, axis)) {
                continue;
            }
            constrained = true;
            if (touchesLowBoundary(box, axis)) {
                minAllowed = Math.max(minAllowed, baseCoordinate(cellPos, axis) + axisMax(box, axis) + halfWidth);
            }
            if (touchesHighBoundary(box, axis)) {
                maxAllowed = Math.min(maxAllowed, baseCoordinate(cellPos, axis) + axisMin(box, axis) - halfWidth);
            }
        }

        if (!constrained) {
            return Double.NaN;
        }
        if (minAllowed > maxAllowed) {
            return preferred;
        }
        return Math.max(minAllowed, Math.min(maxAllowed, preferred));
    }

    private static boolean isBoundaryThinPanelOnAxis(AABB box, Direction.Axis axis) {
        double xSpan = box.maxX - box.minX;
        double ySpan = box.maxY - box.minY;
        double zSpan = box.maxZ - box.minZ;
        if (ySpan < 0.75D) {
            return false;
        }
        return switch (axis) {
            case X -> xSpan <= 0.25D && zSpan >= 0.75D && (touchesLowBoundary(box, axis) || touchesHighBoundary(box, axis));
            case Z -> zSpan <= 0.25D && xSpan >= 0.75D && (touchesLowBoundary(box, axis) || touchesHighBoundary(box, axis));
            case Y -> false;
        };
    }

    private static boolean touchesLowBoundary(AABB box, Direction.Axis axis) {
        return Math.abs(axisMin(box, axis)) <= 1.0E-6D;
    }

    private static boolean touchesHighBoundary(AABB box, Direction.Axis axis) {
        return Math.abs(1.0D - axisMax(box, axis)) <= 1.0E-6D;
    }

    @Nullable
    private static PanelTransitionContext panelTransitionContext(SurfaceWorldView world,
                                                                 BlockPos fromPos,
                                                                 BlockPos toPos,
                                                                 Direction.Axis moveAxis,
                                                                 int moveSign) {
        PanelTransitionContext targetCell = panelTransitionContext(world, toPos, moveAxis, true);
        if (targetCell != null) {
            return targetCell;
        }
        return panelTransitionContext(world, fromPos, moveAxis, false);
    }

    @Nullable
    private static PanelTransitionContext panelTransitionContext(SurfaceWorldView world,
                                                                 BlockPos cellPos,
                                                                 Direction.Axis moveAxis,
                                                                 boolean sourceCell) {
        VoxelShape shape = world.collisionShape(cellPos);
        if (shape.isEmpty() || !SurfaceShapeGeometry.isTraversableThinOccupant(shape)) {
            return null;
        }

        Double minCoordinate = null;
        Double maxCoordinate = null;
        Double topY = null;
        for (AABB box : shape.toAabbs()) {
            if (!isBoundaryThinPanelOnAxis(box, moveAxis)) {
                continue;
            }
            double worldMin = baseCoordinate(cellPos, moveAxis) + axisMin(box, moveAxis);
            double worldMax = baseCoordinate(cellPos, moveAxis) + axisMax(box, moveAxis);
            minCoordinate = minCoordinate == null ? worldMin : Math.min(minCoordinate, worldMin);
            maxCoordinate = maxCoordinate == null ? worldMax : Math.max(maxCoordinate, worldMax);
            topY = topY == null ? cellPos.getY() + box.maxY : Math.max(topY, cellPos.getY() + box.maxY);
        }

        if (minCoordinate == null || maxCoordinate == null || topY == null) {
            return null;
        }

        return new PanelTransitionContext(minCoordinate, maxCoordinate, topY, sourceCell);
    }

    private record PanelTransitionContext(double minCoordinate, double maxCoordinate, double topY, boolean sourceCell) {
    }
}
