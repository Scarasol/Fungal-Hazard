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

        LocalTransitionPlan ceilingTransferPlan = resolveCeilingUnderpassTransferPlan(
                world,
                body,
                fromNode,
                toNode,
                startPoint,
                targetPoint
        );
        if (ceilingTransferPlan != null) {
            return ceilingTransferPlan;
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

    public String explainResolveFailure(SurfaceWorldView world,
                                        SurfaceTraversalBody body,
                                        SurfacePathNode fromNode,
                                        SurfacePathNode toNode) {
        Vec3 startPoint = targetPointResolver.resolveAnchorPoint(world, fromNode, body);
        Vec3 targetPoint = targetPointResolver.resolveAnchorPoint(world, toNode, body);

        if (fromNode.side() == toNode.side()) {
            return explainDirectPlanFailure(world, body, fromNode, toNode, startPoint, targetPoint);
        }

        if (fromNode.pos().equals(toNode.pos())) {
            Vec3 pivot = targetPointResolver.resolveSameCellPivot(world, body, fromNode, toNode);
            return pivot == null ? "same-cell-pivot-null" : "same-cell-switch-unresolved";
        }

        String ceilingTransferFailure = explainCeilingUnderpassTransferFailure(world, body, fromNode, toNode, startPoint, targetPoint);
        if (ceilingTransferFailure != null) {
            return ceilingTransferFailure;
        }

        BlockPos sharedSupport = fromNode.pos().relative(fromNode.side());
        if (sharedSupport.equals(toNode.pos().relative(toNode.side())) && fromNode.side().getAxis() != toNode.side().getAxis()) {
            return explainSharedSupportCornerFailure(world, body, sharedSupport, fromNode, toNode, startPoint, targetPoint);
        }

        return "unsupported-topology";
    }

    @Nullable
    private LocalTransitionPlan resolveCeilingUnderpassTransferPlan(SurfaceWorldView world,
                                                                    SurfaceTraversalBody body,
                                                                    SurfacePathNode fromNode,
                                                                    SurfacePathNode toNode,
                                                                    Vec3 startPoint,
                                                                    Vec3 targetPoint) {
        LocalTransitionPlan wallTransferPlan = resolveCeilingWallTransferPlan(
                world,
                body,
                fromNode,
                toNode,
                startPoint,
                targetPoint
        );
        if (wallTransferPlan != null) {
            return wallTransferPlan;
        }
        if (fromNode.side() == Direction.DOWN && toNode.side() == Direction.UP) {
            return resolveFloorToCeilingUnderpassEntry(world, body, fromNode, toNode, startPoint, targetPoint);
        }
        if (fromNode.side() == Direction.UP && toNode.side() == Direction.DOWN) {
            LocalTransitionPlan sameSupportExit = resolveCeilingToFloorSameSupportExit(
                    world,
                    body,
                    fromNode,
                    toNode,
                    startPoint,
                    targetPoint
            );
            if (sameSupportExit != null) {
                return sameSupportExit;
            }
            return resolveCeilingToFloorUnderpassExit(world, body, fromNode, toNode, startPoint, targetPoint);
        }
        return null;
    }

    @Nullable
    private String explainCeilingUnderpassTransferFailure(SurfaceWorldView world,
                                                          SurfaceTraversalBody body,
                                                          SurfacePathNode fromNode,
                                                          SurfacePathNode toNode,
                                                          Vec3 startPoint,
                                                          Vec3 targetPoint) {
        if (fromNode.side() == Direction.UP && toNode.side().getAxis() != Direction.Axis.Y) {
            BlockPos sharedSupport = fromNode.pos().relative(fromNode.side());
            if (!sharedSupport.equals(toNode.pos().relative(toNode.side()))) {
                return "ceiling-to-wall-different-support";
            }
            return "ceiling-to-wall-no-candidate";
        }
        if (toNode.side() == Direction.UP && fromNode.side().getAxis() != Direction.Axis.Y) {
            return "wall-to-ceiling-no-candidate";
        }
        if (fromNode.side() == Direction.DOWN && toNode.side() == Direction.UP) {
            return "floor-to-underpass-entry-no-candidate";
        }
        if (fromNode.side() == Direction.UP && toNode.side() == Direction.DOWN) {
            LocalTransitionPlan sameSupportExit = resolveCeilingToFloorSameSupportExit(
                    world,
                    body,
                    fromNode,
                    toNode,
                    startPoint,
                    targetPoint
            );
            if (sameSupportExit != null) {
                return "underpass-exit-unresolved";
            }
            return "underpass-exit-no-candidate";
        }
        return null;
    }

    @Nullable
    private LocalTransitionPlan resolveCeilingWallTransferPlan(SurfaceWorldView world,
                                                               SurfaceTraversalBody body,
                                                               SurfacePathNode fromNode,
                                                               SurfacePathNode toNode,
                                                               Vec3 startPoint,
                                                               Vec3 targetPoint) {
        if (fromNode.side() == Direction.UP && toNode.side().getAxis() != Direction.Axis.Y) {
            return resolveCeilingToWallExit(world, body, fromNode, toNode, startPoint, targetPoint);
        }
        if (toNode.side() == Direction.UP && fromNode.side().getAxis() != Direction.Axis.Y) {
            return resolveWallToCeilingEntry(world, body, fromNode, toNode, startPoint, targetPoint);
        }
        return null;
    }

    @Nullable
    private LocalTransitionPlan resolveCeilingToWallExit(SurfaceWorldView world,
                                                         SurfaceTraversalBody body,
                                                         SurfacePathNode fromNode,
                                                         SurfacePathNode toNode,
                                                         Vec3 startPoint,
                                                         Vec3 targetPoint) {
        BlockPos sharedSupport = fromNode.pos().relative(fromNode.side());
        if (!sharedSupport.equals(toNode.pos().relative(toNode.side()))) {
            return null;
        }

        LocalTransitionPlan sameSupportExit = resolveCeilingToWallSameSupportExit(
                world,
                body,
                sharedSupport,
                fromNode,
                toNode,
                startPoint,
                targetPoint
        );
        if (sameSupportExit != null) {
            return sameSupportExit;
        }

        Direction.Axis moveAxis = toNode.side().getAxis();
        Direction.Axis lateralAxis = moveAxis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        EnumSet<Direction> ceilingOnly = EnumSet.of(Direction.UP);
        EnumSet<Direction> transitionSides = EnumSet.of(Direction.UP, toNode.side());
        EnumSet<Direction> wallOnly = EnumSet.of(toNode.side());
        double moveDelta = axisValue(targetPoint, moveAxis) - axisValue(startPoint, moveAxis);
        int moveSign = moveDelta >= 0.0D ? 1 : -1;
        double[] handoffFractions = {0.35D, 0.5D, 0.65D, 0.8D, 1.0D};
        double[] overshoots = cornerOvershoots(body);
        double[] lateralOffsets = cornerSweepOffsets(body);
        double[] wallHeightFractions = {0.35D, 0.5D, 0.7D, 1.0D};

        for (double overshoot : overshoots) {
            for (double lateralOffset : lateralOffsets) {
                for (double wallHeightFraction : wallHeightFractions) {
                    double wallTargetY = lerp(startPoint.y, targetPoint.y, wallHeightFraction);
                    Vec3 wallContact = withAxis(targetPoint, Direction.Axis.Y, wallTargetY);
                    for (double handoffFraction : handoffFractions) {
                        double handoffAxis = lerp(axisValue(startPoint, moveAxis), axisValue(wallContact, moveAxis), handoffFraction)
                                + moveSign * overshoot;
                        Vec3 traverse = withAxis(
                                startPoint,
                                moveAxis,
                                handoffAxis
                        );
                        Vec3 sweep = withAxis(
                                traverse,
                                lateralAxis,
                                axisValue(wallContact, lateralAxis) + lateralOffset
                        );
                        Vec3 descend = withAxis(sweep, Direction.Axis.Y, wallContact.y);
                        Vec3 settle = withAxis(descend, moveAxis, axisValue(wallContact, moveAxis));
                        Vec3 align = withAxis(settle, lateralAxis, axisValue(wallContact, lateralAxis));

                        LocalTransitionPlan candidate = new LocalTransitionPlan(
                                TransitionKind.DIRECT_STEPPED,
                                fromNode,
                                toNode,
                                startPoint,
                                compactWaypoints(
                                        new LocalWaypoint(traverse, WaypointRole.PIVOT, ceilingOnly),
                                        new LocalWaypoint(sweep, WaypointRole.PIVOT, ceilingOnly),
                                        new LocalWaypoint(descend, WaypointRole.PIVOT, transitionSides),
                                        new LocalWaypoint(settle, WaypointRole.PIVOT, transitionSides),
                                        new LocalWaypoint(align, WaypointRole.PIVOT, transitionSides),
                                        new LocalWaypoint(wallContact, WaypointRole.TARGET, wallOnly)
                                )
                        );
                        if (edgeValidator.validate(world, body, candidate).valid()) {
                            return candidate;
                        }

                        Vec3 wallSettleFirst = withAxis(sweep, moveAxis, axisValue(wallContact, moveAxis));
                        Vec3 wallRise = withAxis(wallSettleFirst, Direction.Axis.Y, wallContact.y);
                        Vec3 wallAlign = withAxis(wallRise, lateralAxis, axisValue(wallContact, lateralAxis));
                        candidate = new LocalTransitionPlan(
                                TransitionKind.DIRECT_STEPPED,
                                fromNode,
                                toNode,
                                startPoint,
                                compactWaypoints(
                                        new LocalWaypoint(traverse, WaypointRole.PIVOT, ceilingOnly),
                                        new LocalWaypoint(sweep, WaypointRole.PIVOT, ceilingOnly),
                                        new LocalWaypoint(wallSettleFirst, WaypointRole.PIVOT, transitionSides),
                                        new LocalWaypoint(wallRise, WaypointRole.PIVOT, transitionSides),
                                        new LocalWaypoint(wallAlign, WaypointRole.PIVOT, transitionSides),
                                        new LocalWaypoint(wallContact, WaypointRole.TARGET, wallOnly)
                                )
                        );
                        if (edgeValidator.validate(world, body, candidate).valid()) {
                            return candidate;
                        }
                    }

                    for (double handoffFraction : handoffFractions) {
                        Vec3 sweepFirst = withAxis(
                                startPoint,
                                lateralAxis,
                                axisValue(wallContact, lateralAxis) + lateralOffset
                        );
                        double handoffAxis = lerp(axisValue(sweepFirst, moveAxis), axisValue(wallContact, moveAxis), handoffFraction)
                                + moveSign * overshoot;
                        Vec3 traverse = withAxis(sweepFirst, moveAxis, handoffAxis);
                        Vec3 rise = withAxis(traverse, Direction.Axis.Y, wallContact.y);
                        Vec3 settle = withAxis(rise, moveAxis, axisValue(wallContact, moveAxis));
                        Vec3 align = withAxis(settle, lateralAxis, axisValue(wallContact, lateralAxis));

                        LocalTransitionPlan candidate = new LocalTransitionPlan(
                                TransitionKind.DIRECT_STEPPED,
                                fromNode,
                                toNode,
                                startPoint,
                                compactWaypoints(
                                        new LocalWaypoint(sweepFirst, WaypointRole.PIVOT, ceilingOnly),
                                        new LocalWaypoint(traverse, WaypointRole.PIVOT, ceilingOnly),
                                        new LocalWaypoint(rise, WaypointRole.PIVOT, transitionSides),
                                        new LocalWaypoint(settle, WaypointRole.PIVOT, transitionSides),
                                        new LocalWaypoint(align, WaypointRole.PIVOT, transitionSides),
                                        new LocalWaypoint(wallContact, WaypointRole.TARGET, wallOnly)
                                )
                        );
                        if (edgeValidator.validate(world, body, candidate).valid()) {
                            return candidate;
                        }

                        Vec3 sweepSettleFirst = withAxis(sweepFirst, moveAxis, axisValue(wallContact, moveAxis));
                        Vec3 sweepAlignBeforeRise = withAxis(sweepSettleFirst, lateralAxis, axisValue(wallContact, lateralAxis));
                        Vec3 sweepRise = withAxis(sweepAlignBeforeRise, Direction.Axis.Y, wallContact.y);
                        candidate = new LocalTransitionPlan(
                                TransitionKind.DIRECT_STEPPED,
                                fromNode,
                                toNode,
                                startPoint,
                                compactWaypoints(
                                        new LocalWaypoint(sweepFirst, WaypointRole.PIVOT, ceilingOnly),
                                        new LocalWaypoint(sweepSettleFirst, WaypointRole.PIVOT, transitionSides),
                                        new LocalWaypoint(sweepAlignBeforeRise, WaypointRole.PIVOT, transitionSides),
                                        new LocalWaypoint(sweepRise, WaypointRole.PIVOT, transitionSides),
                                        new LocalWaypoint(wallContact, WaypointRole.TARGET, wallOnly)
                                )
                        );
                        if (edgeValidator.validate(world, body, candidate).valid()) {
                            return candidate;
                        }
                    }

                    double boundaryAxis = axisValue(targetPoint, moveAxis);
                    Vec3 boundaryContact = withAxis(startPoint, moveAxis, boundaryAxis);
                    Vec3 boundarySweep = withAxis(
                            boundaryContact,
                            lateralAxis,
                            axisValue(wallContact, lateralAxis) + lateralOffset
                    );
                    Vec3 boundaryRise = withAxis(boundarySweep, Direction.Axis.Y, wallContact.y);
                    Vec3 boundaryAlign = withAxis(boundaryRise, lateralAxis, axisValue(wallContact, lateralAxis));

                    LocalTransitionPlan candidate = new LocalTransitionPlan(
                            TransitionKind.DIRECT_STEPPED,
                            fromNode,
                            toNode,
                            startPoint,
                            compactWaypoints(
                                    new LocalWaypoint(boundaryContact, WaypointRole.PIVOT, transitionSides),
                                    new LocalWaypoint(boundarySweep, WaypointRole.PIVOT, transitionSides),
                                    new LocalWaypoint(boundaryRise, WaypointRole.PIVOT, transitionSides),
                                    new LocalWaypoint(boundaryAlign, WaypointRole.PIVOT, transitionSides),
                                    new LocalWaypoint(wallContact, WaypointRole.TARGET, wallOnly)
                            )
                    );
                    if (edgeValidator.validate(world, body, candidate).valid()) {
                        return candidate;
                    }

                    Vec3 boundaryRiseFirst = withAxis(boundaryContact, Direction.Axis.Y, wallContact.y);
                    Vec3 boundaryTraverseAfterRise = withAxis(
                            boundaryRiseFirst,
                            lateralAxis,
                            axisValue(wallContact, lateralAxis) + lateralOffset
                    );
                    Vec3 boundarySettle = withAxis(boundaryTraverseAfterRise, lateralAxis, axisValue(wallContact, lateralAxis));
                    candidate = new LocalTransitionPlan(
                            TransitionKind.DIRECT_STEPPED,
                            fromNode,
                            toNode,
                            startPoint,
                            compactWaypoints(
                                    new LocalWaypoint(boundaryContact, WaypointRole.PIVOT, transitionSides),
                                    new LocalWaypoint(boundaryRiseFirst, WaypointRole.PIVOT, transitionSides),
                                    new LocalWaypoint(boundaryTraverseAfterRise, WaypointRole.PIVOT, transitionSides),
                                    new LocalWaypoint(boundarySettle, WaypointRole.PIVOT, transitionSides),
                                    new LocalWaypoint(wallContact, WaypointRole.TARGET, wallOnly)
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
    private LocalTransitionPlan resolveCeilingToWallSameSupportExit(SurfaceWorldView world,
                                                                    SurfaceTraversalBody body,
                                                                    BlockPos sharedSupport,
                                                                    SurfacePathNode fromNode,
                                                                    SurfacePathNode toNode,
                                                                    Vec3 startPoint,
                                                                    Vec3 targetPoint) {
        if (fromNode.side() != Direction.UP || toNode.side().getAxis() == Direction.Axis.Y) {
            return null;
        }

        List<AABB> supportBoxes = SurfaceShapeGeometry.translatedBoxes(world, sharedSupport);
        if (supportBoxes.isEmpty()) {
            return null;
        }

        Direction.Axis exitAxis = toNode.side().getAxis();
        Direction.Axis freeAxis = exitAxis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        double targetExit = axisValue(targetPoint, exitAxis);
        double targetFree = axisValue(targetPoint, freeAxis);
        double startFree = axisValue(startPoint, freeAxis);
        double minFree = minCoordinate(supportBoxes, freeAxis) - body.halfWidth() - 0.05D;
        double maxFree = maxCoordinate(supportBoxes, freeAxis) + body.halfWidth() + 0.05D;
        double outsideExit = supportExteriorCoordinate(supportBoxes, toNode.side(), body);

        EnumSet<Direction> transitionSides = EnumSet.of(Direction.UP, toNode.side());
        EnumSet<Direction> wallOnly = EnumSet.of(toNode.side());
        double clampedStartFree = Math.max(minFree, Math.min(maxFree, startFree));
        double boundaryTarget = targetFree <= clampedStartFree ? minFree : maxFree;
        double[] freeTargets = distinctOffsets(
                targetFree,
                clampedStartFree,
                minFree,
                maxFree,
                boundaryTarget,
                (clampedStartFree + targetFree) * 0.5D
        );

        for (double freeTarget : freeTargets) {
            Vec3 outsideStep = withAxis(startPoint, exitAxis, outsideExit);
            Vec3 outsideSweep = withAxis(outsideStep, freeAxis, freeTarget);
            Vec3 outsideRise = withAxis(outsideSweep, Direction.Axis.Y, targetPoint.y);
            Vec3 outsideSettleExit = withAxis(outsideRise, exitAxis, targetExit);
            Vec3 outsideAlign = withAxis(outsideSettleExit, freeAxis, targetFree);

            LocalTransitionPlan candidate = new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(outsideStep, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(outsideSweep, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(outsideRise, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(outsideSettleExit, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(outsideAlign, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, wallOnly)
                    )
            );
            if (edgeValidator.validate(world, body, candidate).valid()) {
                return candidate;
            }

            Vec3 outsideRiseFirst = withAxis(outsideStep, Direction.Axis.Y, targetPoint.y);
            Vec3 outsideSweepAfterRise = withAxis(outsideRiseFirst, freeAxis, freeTarget);
            Vec3 outsideExitAfterSweep = withAxis(outsideSweepAfterRise, exitAxis, targetExit);
            Vec3 outsideFreeSettle = withAxis(outsideExitAfterSweep, freeAxis, targetFree);
            candidate = new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(outsideStep, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(outsideRiseFirst, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(outsideSweepAfterRise, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(outsideExitAfterSweep, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(outsideFreeSettle, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, wallOnly)
                    )
            );
            if (edgeValidator.validate(world, body, candidate).valid()) {
                return candidate;
            }

            Vec3 stepOut = withAxis(startPoint, exitAxis, targetExit);
            Vec3 sweep = withAxis(stepOut, freeAxis, freeTarget);
            Vec3 rise = withAxis(sweep, Direction.Axis.Y, targetPoint.y);
            Vec3 align = withAxis(rise, freeAxis, targetFree);

            candidate = new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(stepOut, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(sweep, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(rise, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(align, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, wallOnly)
                    )
            );
            if (edgeValidator.validate(world, body, candidate).valid()) {
                return candidate;
            }

            Vec3 riseFirst = withAxis(stepOut, Direction.Axis.Y, targetPoint.y);
            Vec3 sweepAfterRise = withAxis(riseFirst, freeAxis, freeTarget);
            Vec3 settle = withAxis(sweepAfterRise, freeAxis, targetFree);
            candidate = new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(stepOut, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(riseFirst, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(sweepAfterRise, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(settle, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, wallOnly)
                    )
            );
            if (edgeValidator.validate(world, body, candidate).valid()) {
                return candidate;
            }

            if (Math.abs(freeTarget - clampedStartFree) > AXIS_EPSILON) {
                Vec3 sweepFirst = withAxis(startPoint, freeAxis, freeTarget);
                Vec3 stepAfterSweep = withAxis(sweepFirst, exitAxis, targetExit);
                Vec3 riseAfterSweep = withAxis(stepAfterSweep, Direction.Axis.Y, targetPoint.y);
                Vec3 alignAfterSweep = withAxis(riseAfterSweep, freeAxis, targetFree);
                candidate = new LocalTransitionPlan(
                        TransitionKind.DIRECT_STEPPED,
                        fromNode,
                        toNode,
                        startPoint,
                        compactWaypoints(
                                new LocalWaypoint(sweepFirst, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(stepAfterSweep, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(riseAfterSweep, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(alignAfterSweep, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(targetPoint, WaypointRole.TARGET, wallOnly)
                        )
                );
                if (edgeValidator.validate(world, body, candidate).valid()) {
                    return candidate;
                }
            }
        }

        return null;
    }

    @Nullable
    private LocalTransitionPlan resolveWallToCeilingEntry(SurfaceWorldView world,
                                                          SurfaceTraversalBody body,
                                                          SurfacePathNode fromNode,
                                                          SurfacePathNode toNode,
                                                          Vec3 startPoint,
                                                          Vec3 targetPoint) {
        BlockPos sharedSupport = toNode.pos().relative(toNode.side());
        if (!sharedSupport.equals(fromNode.pos().relative(fromNode.side()))) {
            return null;
        }

        Direction.Axis moveAxis = fromNode.side().getAxis();
        Direction.Axis lateralAxis = moveAxis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        EnumSet<Direction> wallOnly = EnumSet.of(fromNode.side());
        EnumSet<Direction> transitionSides = EnumSet.of(fromNode.side(), Direction.UP);
        EnumSet<Direction> ceilingOnly = EnumSet.of(Direction.UP);
        List<AABB> supportBoxes = SurfaceShapeGeometry.translatedBoxes(world, sharedSupport);
        if (supportBoxes.isEmpty()) {
            return null;
        }
        double startLateral = axisValue(startPoint, lateralAxis);
        double targetLateral = axisValue(targetPoint, lateralAxis);
        double minLateral = minCoordinate(supportBoxes, lateralAxis) - body.halfWidth() - 0.05D;
        double maxLateral = maxCoordinate(supportBoxes, lateralAxis) + body.halfWidth() + 0.05D;
        double outsideMove = supportExteriorCoordinate(supportBoxes, fromNode.side(), body);
        double[] lateralTargets = distinctOffsets(
                targetLateral,
                startLateral,
                minLateral,
                maxLateral,
                (startLateral + targetLateral) * 0.5D
        );
        double targetMove = axisValue(targetPoint, moveAxis);

        for (double lateralTarget : lateralTargets) {
            Vec3 outsideFirst = withAxis(startPoint, moveAxis, outsideMove);
            Vec3 outsideRise = withAxis(outsideFirst, Direction.Axis.Y, targetPoint.y);
            Vec3 outsideSweep = withAxis(outsideRise, lateralAxis, lateralTarget);
            Vec3 outsideSettleMove = withAxis(outsideSweep, moveAxis, targetMove);
            Vec3 outsideAlign = withAxis(outsideSettleMove, lateralAxis, targetLateral);

            LocalTransitionPlan candidate = new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(outsideFirst, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(outsideRise, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(outsideSweep, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(outsideSettleMove, WaypointRole.PIVOT, ceilingOnly),
                            new LocalWaypoint(outsideAlign, WaypointRole.PIVOT, ceilingOnly),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, ceilingOnly)
                    )
            );
            if (edgeValidator.validate(world, body, candidate).valid()) {
                return candidate;
            }

            Vec3 outsideSweepFirst = withAxis(outsideFirst, lateralAxis, lateralTarget);
            Vec3 outsideRiseAfterSweep = withAxis(outsideSweepFirst, Direction.Axis.Y, targetPoint.y);
            Vec3 outsideTraverse = withAxis(outsideRiseAfterSweep, moveAxis, targetMove);
            Vec3 outsideFreeAlign = withAxis(outsideTraverse, lateralAxis, targetLateral);
            candidate = new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(outsideFirst, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(outsideSweepFirst, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(outsideRiseAfterSweep, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(outsideTraverse, WaypointRole.PIVOT, ceilingOnly),
                            new LocalWaypoint(outsideFreeAlign, WaypointRole.PIVOT, ceilingOnly),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, ceilingOnly)
                    )
            );
            if (edgeValidator.validate(world, body, candidate).valid()) {
                return candidate;
            }

            Vec3 sweepFirst = withAxis(startPoint, lateralAxis, lateralTarget);
            Vec3 riseAfterSweep = withAxis(sweepFirst, Direction.Axis.Y, targetPoint.y);
            Vec3 outwardAfterRise = withAxis(riseAfterSweep, moveAxis, targetMove);
            Vec3 alignAfterOutward = withAxis(outwardAfterRise, lateralAxis, targetLateral);

            candidate = new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(sweepFirst, WaypointRole.PIVOT, wallOnly),
                            new LocalWaypoint(riseAfterSweep, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(outwardAfterRise, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(alignAfterOutward, WaypointRole.PIVOT, ceilingOnly),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, ceilingOnly)
                    )
            );
            if (edgeValidator.validate(world, body, candidate).valid()) {
                return candidate;
            }

            Vec3 outwardFirst = withAxis(startPoint, moveAxis, targetMove);
            Vec3 sweepAfterOutward = withAxis(outwardFirst, lateralAxis, lateralTarget);
            Vec3 riseAfterOutward = withAxis(sweepAfterOutward, Direction.Axis.Y, targetPoint.y);
            Vec3 settleAfterRise = withAxis(riseAfterOutward, lateralAxis, targetLateral);
            candidate = new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(outwardFirst, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(sweepAfterOutward, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(riseAfterOutward, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(settleAfterRise, WaypointRole.PIVOT, ceilingOnly),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, ceilingOnly)
                    )
            );
            if (edgeValidator.validate(world, body, candidate).valid()) {
                return candidate;
            }
        }

        double[] handoffFractions = {0.35D, 0.5D, 0.65D, 0.8D, 1.0D};
        double[] lateralOffsets = cornerSweepOffsets(body);

        for (double lateralOffset : lateralOffsets) {
            for (double handoffFraction : handoffFractions) {
                double handoffY = lerp(startPoint.y, targetPoint.y, handoffFraction);
                Vec3 rise = withAxis(startPoint, Direction.Axis.Y, handoffY);
                Vec3 outward = withAxis(rise, moveAxis, lerp(axisValue(startPoint, moveAxis), axisValue(targetPoint, moveAxis), handoffFraction));
                Vec3 sweep = withAxis(outward, lateralAxis, axisValue(targetPoint, lateralAxis) + lateralOffset);
                Vec3 traverse = withAxis(sweep, moveAxis, axisValue(targetPoint, moveAxis));
                Vec3 align = withAxis(traverse, lateralAxis, axisValue(targetPoint, lateralAxis));

                LocalTransitionPlan candidate = new LocalTransitionPlan(
                        TransitionKind.DIRECT_STEPPED,
                        fromNode,
                        toNode,
                        startPoint,
                        compactWaypoints(
                                new LocalWaypoint(rise, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(outward, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(sweep, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(traverse, WaypointRole.PIVOT, ceilingOnly),
                                new LocalWaypoint(align, WaypointRole.PIVOT, ceilingOnly),
                                new LocalWaypoint(targetPoint, WaypointRole.TARGET, ceilingOnly)
                        )
                );
                if (edgeValidator.validate(world, body, candidate).valid()) {
                    return candidate;
                }

                Vec3 outwardFirst = withAxis(startPoint, moveAxis, axisValue(targetPoint, moveAxis));
                Vec3 sweepAfterOutward = withAxis(outwardFirst, lateralAxis, axisValue(targetPoint, lateralAxis) + lateralOffset);
                Vec3 riseAfterOutward = withAxis(sweepAfterOutward, Direction.Axis.Y, handoffY);
                Vec3 alignAfterOutward = withAxis(riseAfterOutward, lateralAxis, axisValue(targetPoint, lateralAxis));
                candidate = new LocalTransitionPlan(
                        TransitionKind.DIRECT_STEPPED,
                        fromNode,
                        toNode,
                        startPoint,
                        compactWaypoints(
                                new LocalWaypoint(outwardFirst, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(sweepAfterOutward, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(riseAfterOutward, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(alignAfterOutward, WaypointRole.PIVOT, ceilingOnly),
                                new LocalWaypoint(targetPoint, WaypointRole.TARGET, ceilingOnly)
                        )
                );
                if (edgeValidator.validate(world, body, candidate).valid()) {
                    return candidate;
                }

                Vec3 sweepFirst = withAxis(startPoint, lateralAxis, axisValue(targetPoint, lateralAxis) + lateralOffset);
                Vec3 sweepRise = withAxis(sweepFirst, Direction.Axis.Y, handoffY);
                Vec3 sweepOutward = withAxis(
                        sweepRise,
                        moveAxis,
                        lerp(axisValue(sweepRise, moveAxis), axisValue(targetPoint, moveAxis), handoffFraction)
                );
                Vec3 sweepTraverse = withAxis(sweepOutward, moveAxis, axisValue(targetPoint, moveAxis));
                Vec3 sweepAlign = withAxis(sweepTraverse, lateralAxis, axisValue(targetPoint, lateralAxis));

                candidate = new LocalTransitionPlan(
                        TransitionKind.DIRECT_STEPPED,
                        fromNode,
                        toNode,
                        startPoint,
                        compactWaypoints(
                                new LocalWaypoint(sweepFirst, WaypointRole.PIVOT, wallOnly),
                                new LocalWaypoint(sweepRise, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(sweepOutward, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(sweepTraverse, WaypointRole.PIVOT, ceilingOnly),
                                new LocalWaypoint(sweepAlign, WaypointRole.PIVOT, ceilingOnly),
                                new LocalWaypoint(targetPoint, WaypointRole.TARGET, ceilingOnly)
                        )
                );
                if (edgeValidator.validate(world, body, candidate).valid()) {
                    return candidate;
                }

                Vec3 sweepOutwardFirst = withAxis(sweepFirst, moveAxis, axisValue(targetPoint, moveAxis));
                Vec3 sweepRiseAfterOutward = withAxis(sweepOutwardFirst, Direction.Axis.Y, handoffY);
                Vec3 sweepAlignAfterOutward = withAxis(sweepRiseAfterOutward, lateralAxis, axisValue(targetPoint, lateralAxis));
                candidate = new LocalTransitionPlan(
                        TransitionKind.DIRECT_STEPPED,
                        fromNode,
                        toNode,
                        startPoint,
                        compactWaypoints(
                                new LocalWaypoint(sweepFirst, WaypointRole.PIVOT, wallOnly),
                                new LocalWaypoint(sweepOutwardFirst, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(sweepRiseAfterOutward, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(sweepAlignAfterOutward, WaypointRole.PIVOT, ceilingOnly),
                                new LocalWaypoint(targetPoint, WaypointRole.TARGET, ceilingOnly)
                        )
                );
                if (edgeValidator.validate(world, body, candidate).valid()) {
                    return candidate;
                }
            }
        }

        return null;
    }

    @Nullable
    private LocalTransitionPlan resolveFloorToCeilingUnderpassEntry(SurfaceWorldView world,
                                                                    SurfaceTraversalBody body,
                                                                    SurfacePathNode fromNode,
                                                                    SurfacePathNode toNode,
                                                                    Vec3 startPoint,
                                                                    Vec3 targetPoint) {
        int dx = toNode.pos().getX() - fromNode.pos().getX();
        int dz = toNode.pos().getZ() - fromNode.pos().getZ();
        int dy = toNode.pos().getY() - fromNode.pos().getY();
        if ((Math.abs(dx) + Math.abs(dz) > 1) || (dy != -2 && dy != -1 && dy != 0)) {
            return null;
        }

        if (dx == 0 && dz == 0 && dy == -2) {
            LocalTransitionPlan sameSupportEntry = resolveFloorToCeilingSameSupportEntry(
                    world,
                    body,
                    fromNode,
                    toNode,
                    startPoint,
                    targetPoint
            );
            if (sameSupportEntry != null) {
                return sameSupportEntry;
            }
        }

        if (dy == -2) {
            LocalTransitionPlan underBridgeEntry = resolveFloorToUnderBridgeCeilingEntry(
                    world,
                    body,
                    fromNode,
                    toNode,
                    startPoint,
                    targetPoint,
                    dx,
                    dz
            );
            if (underBridgeEntry != null) {
                return underBridgeEntry;
            }
        }

        Direction.Axis moveAxis = dx != 0 ? Direction.Axis.X : Direction.Axis.Z;
        Direction.Axis lateralAxis = moveAxis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        EnumSet<Direction> transitionSides = EnumSet.of(Direction.DOWN, Direction.UP);
        double[] handoffFractions = {0.35D, 0.65D, 1.0D};

        for (double handoffFraction : handoffFractions) {
            Vec3 boundaryEnter = withAxis(startPoint, moveAxis, lerp(axisValue(startPoint, moveAxis), axisValue(targetPoint, moveAxis), handoffFraction));
            Vec3 descend = withAxis(boundaryEnter, Direction.Axis.Y, targetPoint.y);
            Vec3 traverse = withAxis(descend, moveAxis, axisValue(targetPoint, moveAxis));
            LocalTransitionPlan candidate = new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(boundaryEnter, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(descend, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(traverse, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, transitionSides)
                    )
            );
            if (edgeValidator.validate(world, body, candidate).valid()) {
                return candidate;
            }

            if (Math.abs(axisValue(startPoint, lateralAxis) - axisValue(targetPoint, lateralAxis)) > AXIS_EPSILON) {
                Vec3 sweep = withAxis(boundaryEnter, lateralAxis, axisValue(targetPoint, lateralAxis));
                Vec3 sweepDescend = withAxis(sweep, Direction.Axis.Y, targetPoint.y);
                Vec3 sweepTraverse = withAxis(sweepDescend, moveAxis, axisValue(targetPoint, moveAxis));
                candidate = new LocalTransitionPlan(
                        TransitionKind.DIRECT_STEPPED,
                        fromNode,
                        toNode,
                        startPoint,
                        compactWaypoints(
                                new LocalWaypoint(boundaryEnter, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(sweep, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(sweepDescend, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(sweepTraverse, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(targetPoint, WaypointRole.TARGET, transitionSides)
                        )
                );
                if (edgeValidator.validate(world, body, candidate).valid()) {
                    return candidate;
                }

                Vec3 sweepFirst = withAxis(startPoint, lateralAxis, axisValue(targetPoint, lateralAxis));
                Vec3 sweepBoundary = withAxis(sweepFirst, moveAxis, axisValue(boundaryEnter, moveAxis));
                Vec3 sweepFirstDescend = withAxis(sweepBoundary, Direction.Axis.Y, targetPoint.y);
                Vec3 sweepFirstTraverse = withAxis(sweepFirstDescend, moveAxis, axisValue(targetPoint, moveAxis));
                candidate = new LocalTransitionPlan(
                        TransitionKind.DIRECT_STEPPED,
                        fromNode,
                        toNode,
                        startPoint,
                        compactWaypoints(
                                new LocalWaypoint(sweepFirst, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(sweepBoundary, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(sweepFirstDescend, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(sweepFirstTraverse, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(targetPoint, WaypointRole.TARGET, transitionSides)
                        )
                );
                if (edgeValidator.validate(world, body, candidate).valid()) {
                    return candidate;
                }
            }
        }

        return null;
    }

    @Nullable
    private LocalTransitionPlan resolveFloorToCeilingSameSupportEntry(SurfaceWorldView world,
                                                                      SurfaceTraversalBody body,
                                                                      SurfacePathNode fromNode,
                                                                      SurfacePathNode toNode,
                                                                      Vec3 startPoint,
                                                                      Vec3 targetPoint) {
        if (!fromNode.pos().below().below().equals(toNode.pos())) {
            return null;
        }

        BlockPos sharedSupport = fromNode.pos().below();
        if (!sharedSupport.equals(toNode.pos().relative(Direction.UP))) {
            return null;
        }

        EnumSet<Direction> transitionSides = EnumSet.of(Direction.DOWN, Direction.UP);
        List<AABB> supportBoxes = SurfaceShapeGeometry.translatedBoxes(world, sharedSupport);
        if (supportBoxes.isEmpty()) {
            return null;
        }

        for (Direction direction : Direction.Plane.HORIZONTAL) {
            Direction.Axis exitAxis = direction.getAxis();
            Direction.Axis lateralAxis = exitAxis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
            double outside = supportExteriorCoordinate(supportBoxes, direction, body);
            EnumSet<Direction> floorAndWall = EnumSet.of(Direction.DOWN, direction);
            EnumSet<Direction> wallAndCeiling = EnumSet.of(Direction.DOWN, Direction.UP, direction);
            EnumSet<Direction> ceilingOnly = EnumSet.of(Direction.UP);

            Vec3 stepOut = withAxis(startPoint, exitAxis, outside);
            Vec3 descend = withAxis(stepOut, Direction.Axis.Y, targetPoint.y);
            Vec3 align = withAxis(descend, lateralAxis, axisValue(targetPoint, lateralAxis));

            LocalTransitionPlan candidate = new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(stepOut, WaypointRole.PIVOT, floorAndWall),
                            new LocalWaypoint(descend, WaypointRole.PIVOT, wallAndCeiling),
                            new LocalWaypoint(align, WaypointRole.PIVOT, ceilingOnly),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, ceilingOnly)
                    )
            );
            if (edgeValidator.validate(world, body, candidate).valid()) {
                return candidate;
            }

            Vec3 descendFirst = withAxis(startPoint, Direction.Axis.Y, targetPoint.y);
            Vec3 sweepAfterDescend = withAxis(descendFirst, exitAxis, outside);
            Vec3 settleAfterSweep = withAxis(sweepAfterDescend, lateralAxis, axisValue(targetPoint, lateralAxis));
            candidate = new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(descendFirst, WaypointRole.PIVOT, wallAndCeiling),
                            new LocalWaypoint(sweepAfterDescend, WaypointRole.PIVOT, wallAndCeiling),
                            new LocalWaypoint(settleAfterSweep, WaypointRole.PIVOT, ceilingOnly),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, ceilingOnly)
                    )
            );
            if (edgeValidator.validate(world, body, candidate).valid()) {
                return candidate;
            }
        }

        return null;
    }

    @Nullable
    private LocalTransitionPlan resolveFloorToUnderBridgeCeilingEntry(SurfaceWorldView world,
                                                                      SurfaceTraversalBody body,
                                                                      SurfacePathNode fromNode,
                                                                      SurfacePathNode toNode,
                                                                      Vec3 startPoint,
                                                                      Vec3 targetPoint,
                                                                      int dx,
                                                                      int dz) {
        Direction.Axis moveAxis = dx != 0 ? Direction.Axis.X : Direction.Axis.Z;
        int moveSign = moveAxis == Direction.Axis.X ? Integer.signum(dx) : Integer.signum(dz);
        Direction.Axis lateralAxis = moveAxis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        BlockPos supportPos = toNode.pos().relative(Direction.UP);
        List<AABB> supportBoxes = SurfaceShapeGeometry.translatedBoxes(world, supportPos);
        if (supportBoxes.isEmpty()) {
            return null;
        }

        Direction approachSide = sideForAxis(moveAxis, -moveSign);
        double outsideApproach = supportExteriorCoordinate(supportBoxes, approachSide, body);
        double targetMove = axisValue(targetPoint, moveAxis);
        double targetFree = axisValue(targetPoint, lateralAxis);
        double startFree = axisValue(startPoint, lateralAxis);
        double minFree = minCoordinate(supportBoxes, lateralAxis) - body.halfWidth() - 0.05D;
        double maxFree = maxCoordinate(supportBoxes, lateralAxis) + body.halfWidth() + 0.05D;
        double clampedStartFree = Math.max(minFree, Math.min(maxFree, startFree));
        double boundaryTarget = targetFree <= clampedStartFree ? minFree : maxFree;
        double[] freeTargets = distinctOffsets(
                targetFree,
                clampedStartFree,
                minFree,
                maxFree,
                boundaryTarget,
                (clampedStartFree + targetFree) * 0.5D
        );
        EnumSet<Direction> floorAndWall = EnumSet.of(Direction.DOWN, approachSide);
        EnumSet<Direction> wallAndCeiling = EnumSet.of(Direction.DOWN, Direction.UP, approachSide);
        EnumSet<Direction> ceilingOnly = EnumSet.of(Direction.UP);

        for (double freeTarget : freeTargets) {
            Vec3 retreat = withAxis(startPoint, moveAxis, outsideApproach);
            Vec3 sweep = withAxis(retreat, lateralAxis, freeTarget);
            Vec3 descend = withAxis(sweep, Direction.Axis.Y, targetPoint.y);
            Vec3 advance = withAxis(descend, moveAxis, targetMove);
            Vec3 align = withAxis(advance, lateralAxis, targetFree);

            LocalTransitionPlan candidate = new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(retreat, WaypointRole.PIVOT, floorAndWall),
                            new LocalWaypoint(sweep, WaypointRole.PIVOT, floorAndWall),
                            new LocalWaypoint(descend, WaypointRole.PIVOT, wallAndCeiling),
                            new LocalWaypoint(advance, WaypointRole.PIVOT, ceilingOnly),
                            new LocalWaypoint(align, WaypointRole.PIVOT, ceilingOnly),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, ceilingOnly)
                    )
            );
            if (edgeValidator.validate(world, body, candidate).valid()) {
                return candidate;
            }

            Vec3 sweepFirst = withAxis(startPoint, lateralAxis, freeTarget);
            Vec3 retreatAfterSweep = withAxis(sweepFirst, moveAxis, outsideApproach);
            Vec3 descendAfterSweep = withAxis(retreatAfterSweep, Direction.Axis.Y, targetPoint.y);
            Vec3 advanceAfterDescend = withAxis(descendAfterSweep, moveAxis, targetMove);
            Vec3 alignAfterAdvance = withAxis(advanceAfterDescend, lateralAxis, targetFree);
            candidate = new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(sweepFirst, WaypointRole.PIVOT, floorAndWall),
                            new LocalWaypoint(retreatAfterSweep, WaypointRole.PIVOT, floorAndWall),
                            new LocalWaypoint(descendAfterSweep, WaypointRole.PIVOT, wallAndCeiling),
                            new LocalWaypoint(advanceAfterDescend, WaypointRole.PIVOT, ceilingOnly),
                            new LocalWaypoint(alignAfterAdvance, WaypointRole.PIVOT, ceilingOnly),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, ceilingOnly)
                    )
            );
            if (edgeValidator.validate(world, body, candidate).valid()) {
                return candidate;
            }

            Vec3 retreatDescend = withAxis(retreat, Direction.Axis.Y, targetPoint.y);
            Vec3 retreatAdvance = withAxis(retreatDescend, moveAxis, targetMove);
            Vec3 retreatAlign = withAxis(retreatAdvance, lateralAxis, targetFree);
            candidate = new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(retreat, WaypointRole.PIVOT, floorAndWall),
                            new LocalWaypoint(retreatDescend, WaypointRole.PIVOT, wallAndCeiling),
                            new LocalWaypoint(retreatAdvance, WaypointRole.PIVOT, ceilingOnly),
                            new LocalWaypoint(retreatAlign, WaypointRole.PIVOT, ceilingOnly),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, ceilingOnly)
                    )
            );
            if (edgeValidator.validate(world, body, candidate).valid()) {
                return candidate;
            }
        }

        return null;
    }

    @Nullable
    private LocalTransitionPlan resolveCeilingToFloorUnderpassExit(SurfaceWorldView world,
                                                                   SurfaceTraversalBody body,
                                                                   SurfacePathNode fromNode,
                                                                   SurfacePathNode toNode,
                                                                   Vec3 startPoint,
                                                                   Vec3 targetPoint) {
        int dx = toNode.pos().getX() - fromNode.pos().getX();
        int dz = toNode.pos().getZ() - fromNode.pos().getZ();
        int dy = toNode.pos().getY() - fromNode.pos().getY();
        if (Math.abs(dx) + Math.abs(dz) != 1 || (dy != 2 && dy != 0)) {
            return null;
        }

        Direction.Axis moveAxis = dx != 0 ? Direction.Axis.X : Direction.Axis.Z;
        Direction.Axis lateralAxis = moveAxis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        EnumSet<Direction> transitionSides = EnumSet.of(Direction.DOWN, Direction.UP);
        if (dy == 2) {
            BlockPos supportPos = fromNode.pos().above();
            List<AABB> supportBoxes = SurfaceShapeGeometry.translatedBoxes(world, supportPos);
            if (!supportBoxes.isEmpty()) {
                Direction exitDirection = moveAxis == Direction.Axis.X
                        ? (dx > 0 ? Direction.EAST : Direction.WEST)
                        : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
                EnumSet<Direction> ceilingAndWall = EnumSet.of(Direction.UP, exitDirection);
                EnumSet<Direction> ceilingWallFloor = EnumSet.of(Direction.UP, Direction.DOWN, exitDirection);
                EnumSet<Direction> floorOnly = EnumSet.of(Direction.DOWN);
                double outside = supportExteriorCoordinate(supportBoxes, exitDirection, body);
                double targetMove = axisValue(targetPoint, moveAxis);
                double targetLateral = axisValue(targetPoint, lateralAxis);

                Vec3 outsideStep = withAxis(startPoint, moveAxis, outside);
                Vec3 outsideRise = withAxis(outsideStep, Direction.Axis.Y, targetPoint.y);
                Vec3 outsideAlign = withAxis(outsideRise, lateralAxis, targetLateral);
                Vec3 outsideSettle = withAxis(outsideAlign, moveAxis, targetMove);

                LocalTransitionPlan candidate = new LocalTransitionPlan(
                        TransitionKind.DIRECT_STEPPED,
                        fromNode,
                        toNode,
                        startPoint,
                        compactWaypoints(
                                new LocalWaypoint(outsideStep, WaypointRole.PIVOT, ceilingAndWall),
                                new LocalWaypoint(outsideRise, WaypointRole.PIVOT, ceilingWallFloor),
                                new LocalWaypoint(outsideAlign, WaypointRole.PIVOT, floorOnly),
                                new LocalWaypoint(outsideSettle, WaypointRole.PIVOT, floorOnly),
                                new LocalWaypoint(targetPoint, WaypointRole.TARGET, floorOnly)
                        )
                );
                if (edgeValidator.validate(world, body, candidate).valid()) {
                    return candidate;
                }

                Vec3 outsideSweepFirst = withAxis(startPoint, lateralAxis, targetLateral);
                Vec3 outsideStepAfterSweep = withAxis(outsideSweepFirst, moveAxis, outside);
                Vec3 outsideRiseAfterSweep = withAxis(outsideStepAfterSweep, Direction.Axis.Y, targetPoint.y);
                Vec3 outsideSettleAfterRise = withAxis(outsideRiseAfterSweep, moveAxis, targetMove);
                candidate = new LocalTransitionPlan(
                        TransitionKind.DIRECT_STEPPED,
                        fromNode,
                        toNode,
                        startPoint,
                        compactWaypoints(
                                new LocalWaypoint(outsideSweepFirst, WaypointRole.PIVOT, ceilingAndWall),
                                new LocalWaypoint(outsideStepAfterSweep, WaypointRole.PIVOT, ceilingAndWall),
                                new LocalWaypoint(outsideRiseAfterSweep, WaypointRole.PIVOT, ceilingWallFloor),
                                new LocalWaypoint(outsideSettleAfterRise, WaypointRole.PIVOT, floorOnly),
                                new LocalWaypoint(targetPoint, WaypointRole.TARGET, floorOnly)
                        )
                );
                if (edgeValidator.validate(world, body, candidate).valid()) {
                    return candidate;
                }

                Vec3 outsideStepFirst = withAxis(startPoint, moveAxis, outside);
                Vec3 outsideTraverse = withAxis(outsideStepFirst, moveAxis, targetMove);
                Vec3 outsideRiseAfterTraverse = withAxis(outsideTraverse, Direction.Axis.Y, targetPoint.y);
                Vec3 outsideLateralSettle = withAxis(outsideRiseAfterTraverse, lateralAxis, targetLateral);
                candidate = new LocalTransitionPlan(
                        TransitionKind.DIRECT_STEPPED,
                        fromNode,
                        toNode,
                        startPoint,
                        compactWaypoints(
                                new LocalWaypoint(outsideStepFirst, WaypointRole.PIVOT, ceilingAndWall),
                                new LocalWaypoint(outsideTraverse, WaypointRole.PIVOT, ceilingAndWall),
                                new LocalWaypoint(outsideRiseAfterTraverse, WaypointRole.PIVOT, ceilingWallFloor),
                                new LocalWaypoint(outsideLateralSettle, WaypointRole.PIVOT, floorOnly),
                                new LocalWaypoint(targetPoint, WaypointRole.TARGET, floorOnly)
                        )
                );
                if (edgeValidator.validate(world, body, candidate).valid()) {
                    return candidate;
                }
            }
        }

        double[] handoffFractions = {1.0D, 0.65D, 0.35D};

        for (double handoffFraction : handoffFractions) {
            Vec3 traverse = withAxis(startPoint, moveAxis, lerp(axisValue(startPoint, moveAxis), axisValue(targetPoint, moveAxis), handoffFraction));
            Vec3 rise = withAxis(traverse, Direction.Axis.Y, targetPoint.y);
            Vec3 settle = withAxis(rise, moveAxis, axisValue(targetPoint, moveAxis));
            LocalTransitionPlan candidate = new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(traverse, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(rise, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(settle, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, transitionSides)
                    )
            );
            if (edgeValidator.validate(world, body, candidate).valid()) {
                return candidate;
            }

            if (Math.abs(axisValue(startPoint, lateralAxis) - axisValue(targetPoint, lateralAxis)) > AXIS_EPSILON) {
                Vec3 sweep = withAxis(traverse, lateralAxis, axisValue(targetPoint, lateralAxis));
                Vec3 sweepRise = withAxis(sweep, Direction.Axis.Y, targetPoint.y);
                Vec3 sweepSettle = withAxis(sweepRise, moveAxis, axisValue(targetPoint, moveAxis));
                candidate = new LocalTransitionPlan(
                        TransitionKind.DIRECT_STEPPED,
                        fromNode,
                        toNode,
                        startPoint,
                        compactWaypoints(
                                new LocalWaypoint(traverse, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(sweep, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(sweepRise, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(sweepSettle, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(targetPoint, WaypointRole.TARGET, transitionSides)
                        )
                );
                if (edgeValidator.validate(world, body, candidate).valid()) {
                    return candidate;
                }

                Vec3 sweepFirst = withAxis(startPoint, lateralAxis, axisValue(targetPoint, lateralAxis));
                Vec3 sweepTraverse = withAxis(sweepFirst, moveAxis, axisValue(traverse, moveAxis));
                Vec3 sweepFirstRise = withAxis(sweepTraverse, Direction.Axis.Y, targetPoint.y);
                Vec3 sweepFirstSettle = withAxis(sweepFirstRise, moveAxis, axisValue(targetPoint, moveAxis));
                candidate = new LocalTransitionPlan(
                        TransitionKind.DIRECT_STEPPED,
                        fromNode,
                        toNode,
                        startPoint,
                        compactWaypoints(
                                new LocalWaypoint(sweepFirst, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(sweepTraverse, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(sweepFirstRise, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(sweepFirstSettle, WaypointRole.PIVOT, transitionSides),
                                new LocalWaypoint(targetPoint, WaypointRole.TARGET, transitionSides)
                        )
                );
                if (edgeValidator.validate(world, body, candidate).valid()) {
                    return candidate;
                }
            }
        }

        return null;
    }

    @Nullable
    private LocalTransitionPlan resolveCeilingToFloorSameSupportExit(SurfaceWorldView world,
                                                                     SurfaceTraversalBody body,
                                                                     SurfacePathNode fromNode,
                                                                     SurfacePathNode toNode,
                                                                     Vec3 startPoint,
                                                                     Vec3 targetPoint) {
        if (!fromNode.pos().above().above().equals(toNode.pos())) {
            return null;
        }

        BlockPos sharedSupport = fromNode.pos().relative(Direction.UP);
        if (!sharedSupport.equals(toNode.pos().below())) {
            return null;
        }

        EnumSet<Direction> transitionSides = EnumSet.of(Direction.UP, Direction.DOWN);
        List<AABB> supportBoxes = SurfaceShapeGeometry.translatedBoxes(world, sharedSupport);
        if (supportBoxes.isEmpty()) {
            return null;
        }

        for (Direction direction : Direction.Plane.HORIZONTAL) {
            Direction.Axis exitAxis = direction.getAxis();
            int exitSign = exitAxis == Direction.Axis.X ? direction.getStepX() : direction.getStepZ();
            Direction.Axis lateralAxis = exitAxis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
            double outside = exitSign > 0
                    ? maxCoordinate(supportBoxes, exitAxis) + body.halfWidth() + 1.0E-3D
                    : minCoordinate(supportBoxes, exitAxis) - body.halfWidth() - 1.0E-3D;

            Vec3 stepOut = withAxis(startPoint, exitAxis, outside);
            Vec3 climb = withAxis(stepOut, Direction.Axis.Y, targetPoint.y);
            Vec3 align = withAxis(climb, lateralAxis, axisValue(targetPoint, lateralAxis));

            LocalTransitionPlan candidate = new LocalTransitionPlan(
                    TransitionKind.DIRECT_STEPPED,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(stepOut, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(climb, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(align, WaypointRole.PIVOT, transitionSides),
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
    private LocalTransitionPlan resolveCeilingUnderpassBypassPlan(SurfaceWorldView world,
                                                                  SurfaceTraversalBody body,
                                                                  SurfacePathNode fromNode,
                                                                  SurfacePathNode toNode,
                                                                  Vec3 startPoint,
                                                                  Vec3 targetPoint) {
        if (fromNode.side() != Direction.DOWN || toNode.side() != Direction.DOWN) {
            return null;
        }
        if (fromNode.pos().getY() != toNode.pos().getY()) {
            return null;
        }

        int dx = toNode.pos().getX() - fromNode.pos().getX();
        int dz = toNode.pos().getZ() - fromNode.pos().getZ();
        if ((dx == 0 && dz == 0) || (dx != 0 && dz != 0)) {
            return null;
        }

        Direction direction = dx != 0
                ? (dx > 0 ? Direction.EAST : Direction.WEST)
                : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
        Direction.Axis moveAxis = direction.getAxis();
        Direction.Axis lateralAxis = moveAxis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        BlockPos firstBlockedFloor = fromNode.pos().relative(direction);
        List<BlockPos> blockedFloorPositions = new ArrayList<>();
        UnderpassCorridor corridor = null;
        BlockPos cursor = firstBlockedFloor;
        while (!cursor.equals(toNode.pos())) {
            if (cursor.getY() != fromNode.pos().getY()) {
                return null;
            }

            if (!isBlockedFloorNode(world, body, cursor)) {
                return null;
            }
            UnderpassCorridor row = resolveUnderpassCorridor(world, body, cursor, moveAxis);
            if (row == null) {
                return null;
            }
            corridor = corridor == null ? row : corridor.intersect(row);
            if (corridor == null) {
                return null;
            }

            blockedFloorPositions.add(cursor);
            cursor = cursor.relative(direction);
        }

        if (blockedFloorPositions.isEmpty()) {
            return null;
        }
        if (isBlockedFloorNode(world, body, toNode.pos())) {
            return null;
        }

        UnderpassCorridor firstRow = resolveUnderpassCorridor(world, body, blockedFloorPositions.get(0), moveAxis);
        if (firstRow == null) {
            return null;
        }

        List<AABB> targetSupportBoxes = SurfaceShapeGeometry.translatedBoxes(world, toNode.pos().below());
        if (targetSupportBoxes.isEmpty()) {
            return null;
        }
        double chosenLateral = clamp(
                axisValue(midpoint(startPoint, targetPoint), lateralAxis),
                corridor.minInside(),
                corridor.maxInside()
        );

        int moveSign = direction == Direction.EAST || direction == Direction.SOUTH ? 1 : -1;
        double entryBoundary = moveSign > 0
                ? baseCoordinate(firstBlockedFloor, moveAxis)
                : baseCoordinate(firstBlockedFloor, moveAxis) + 1.0D;
        double entryMove = entryBoundary - moveSign * 1.0E-3D;
        double targetMove = axisValue(targetPoint, moveAxis);
        double targetLateral = axisValue(targetPoint, lateralAxis);
        double underY = corridor.surfaceY() - body.halfHeight();

        EnumSet<Direction> floorOnly = EnumSet.of(Direction.DOWN);
        EnumSet<Direction> ceilingOnly = EnumSet.of(Direction.UP);
        EnumSet<Direction> verticalTransitionSides = EnumSet.of(Direction.DOWN, Direction.UP);

        Vec3 floorAlign = withAxis(startPoint, lateralAxis, chosenLateral);
        Vec3 floorAdvance = withAxis(floorAlign, moveAxis, entryMove);
        Vec3 floorAdvanceFirst = withAxis(startPoint, moveAxis, entryMove);
        Vec3 floorAlignAfterAdvance = withAxis(floorAdvanceFirst, lateralAxis, chosenLateral);
        Vec3 descend = withAxis(floorAdvance, Direction.Axis.Y, underY);
        Vec3 descendAfterAdvance = withAxis(floorAlignAfterAdvance, Direction.Axis.Y, underY);
        Vec3 underTraverse = withAxis(descend, moveAxis, targetMove);
        Vec3 underTraverseAfterAdvance = withAxis(descendAfterAdvance, moveAxis, targetMove);
        Vec3 rise = withAxis(underTraverse, Direction.Axis.Y, targetPoint.y);
        Vec3 riseAfterAdvance = withAxis(underTraverseAfterAdvance, Direction.Axis.Y, targetPoint.y);
        Vec3 settle = withAxis(rise, lateralAxis, targetLateral);
        Vec3 settleAfterAdvance = withAxis(riseAfterAdvance, lateralAxis, targetLateral);

        LocalTransitionPlan candidate = new LocalTransitionPlan(
                TransitionKind.DIRECT_STEPPED,
                fromNode,
                toNode,
                startPoint,
                compactWaypoints(
                        new LocalWaypoint(floorAlign, WaypointRole.PIVOT, floorOnly),
                        new LocalWaypoint(floorAdvance, WaypointRole.PIVOT, floorOnly),
                        new LocalWaypoint(descend, WaypointRole.PIVOT, verticalTransitionSides),
                        new LocalWaypoint(underTraverse, WaypointRole.PIVOT, ceilingOnly),
                        new LocalWaypoint(rise, WaypointRole.PIVOT, verticalTransitionSides),
                        new LocalWaypoint(settle, WaypointRole.PIVOT, floorOnly),
                        new LocalWaypoint(targetPoint, WaypointRole.TARGET, floorOnly)
                )
        );
        if (edgeValidator.validate(world, body, candidate).valid()) {
            return candidate;
        }

        candidate = new LocalTransitionPlan(
                TransitionKind.DIRECT_STEPPED,
                fromNode,
                toNode,
                startPoint,
                compactWaypoints(
                        new LocalWaypoint(floorAdvanceFirst, WaypointRole.PIVOT, floorOnly),
                        new LocalWaypoint(floorAlignAfterAdvance, WaypointRole.PIVOT, floorOnly),
                        new LocalWaypoint(descendAfterAdvance, WaypointRole.PIVOT, verticalTransitionSides),
                        new LocalWaypoint(underTraverseAfterAdvance, WaypointRole.PIVOT, ceilingOnly),
                        new LocalWaypoint(riseAfterAdvance, WaypointRole.PIVOT, verticalTransitionSides),
                        new LocalWaypoint(settleAfterAdvance, WaypointRole.PIVOT, floorOnly),
                        new LocalWaypoint(targetPoint, WaypointRole.TARGET, floorOnly)
                )
        );
        if (edgeValidator.validate(world, body, candidate).valid()) {
            return candidate;
        }

        double westOutside = firstRow.supportMin() - body.halfWidth() - 1.0E-3D;
        double eastOutside = firstRow.supportMax() + body.halfWidth() + 1.0E-3D;
        double startLateral = axisValue(startPoint, lateralAxis);
        double westScore = Math.abs(startLateral - westOutside) + Math.abs(targetLateral - westOutside);
        double eastScore = Math.abs(startLateral - eastOutside) + Math.abs(targetLateral - eastOutside);
        int outsideSign = westScore <= eastScore ? -1 : 1;

        double targetSupportMin = minCoordinate(targetSupportBoxes, lateralAxis);
        double targetSupportMax = maxCoordinate(targetSupportBoxes, lateralAxis);
        double exitOutside = outsideSign < 0
                ? targetSupportMin - body.halfWidth() - 1.0E-3D
                : targetSupportMax + body.halfWidth() + 1.0E-3D;
        double entryOutside = outsideSign < 0 ? westOutside : eastOutside;
        double firstBlockedMove = axisValue(blockCenter(blockedFloorPositions.get(0)), moveAxis);
        Direction outsideDirection = sideForAxis(lateralAxis, outsideSign);
        EnumSet<Direction> floorAndOutside = EnumSet.of(Direction.DOWN, outsideDirection);
        EnumSet<Direction> ceilingAndOutside = EnumSet.of(Direction.UP, outsideDirection);
        EnumSet<Direction> transitionSides = EnumSet.of(Direction.DOWN, Direction.UP, outsideDirection);

        Vec3 sweepOut = withAxis(startPoint, lateralAxis, entryOutside);
        Vec3 advanceOutside = withAxis(sweepOut, moveAxis, firstBlockedMove);
        Vec3 descendOutside = withAxis(advanceOutside, Direction.Axis.Y, underY);
        Vec3 underAlign = withAxis(descendOutside, lateralAxis, chosenLateral);
        Vec3 underTraverseOutside = withAxis(underAlign, moveAxis, targetMove);
        Vec3 exitSweep = withAxis(underTraverseOutside, lateralAxis, exitOutside);
        Vec3 riseOutside = withAxis(exitSweep, Direction.Axis.Y, targetPoint.y);
        Vec3 settleOutside = withAxis(riseOutside, lateralAxis, targetLateral);

        candidate = new LocalTransitionPlan(
                TransitionKind.DIRECT_STEPPED,
                fromNode,
                toNode,
                startPoint,
                compactWaypoints(
                        new LocalWaypoint(sweepOut, WaypointRole.PIVOT, floorAndOutside),
                        new LocalWaypoint(advanceOutside, WaypointRole.PIVOT, floorAndOutside),
                        new LocalWaypoint(descendOutside, WaypointRole.PIVOT, transitionSides),
                        new LocalWaypoint(underAlign, WaypointRole.PIVOT, ceilingOnly),
                        new LocalWaypoint(underTraverseOutside, WaypointRole.PIVOT, ceilingOnly),
                        new LocalWaypoint(exitSweep, WaypointRole.PIVOT, ceilingAndOutside),
                        new LocalWaypoint(riseOutside, WaypointRole.PIVOT, transitionSides),
                        new LocalWaypoint(settleOutside, WaypointRole.PIVOT, floorOnly),
                        new LocalWaypoint(targetPoint, WaypointRole.TARGET, floorOnly)
                )
        );
        if (edgeValidator.validate(world, body, candidate).valid()) {
            return candidate;
        }

        Vec3 advanceFirst = withAxis(startPoint, moveAxis, firstBlockedMove);
        Vec3 sweepOutAfterAdvance = withAxis(advanceFirst, lateralAxis, entryOutside);
        Vec3 descendOutsideAfterAdvance = withAxis(sweepOutAfterAdvance, Direction.Axis.Y, underY);
        Vec3 underAlignAfterAdvance = withAxis(descendOutsideAfterAdvance, lateralAxis, chosenLateral);
        Vec3 underTraverseOutsideAfterAdvance = withAxis(underAlignAfterAdvance, moveAxis, targetMove);
        Vec3 exitSweepAfterTraverse = withAxis(underTraverseOutsideAfterAdvance, lateralAxis, exitOutside);
        Vec3 riseAfterTraverse = withAxis(exitSweepAfterTraverse, Direction.Axis.Y, targetPoint.y);
        Vec3 settleAfterRise = withAxis(riseAfterTraverse, lateralAxis, targetLateral);

        candidate = new LocalTransitionPlan(
                TransitionKind.DIRECT_STEPPED,
                fromNode,
                toNode,
                startPoint,
                compactWaypoints(
                        new LocalWaypoint(advanceFirst, WaypointRole.PIVOT, floorOnly),
                        new LocalWaypoint(sweepOutAfterAdvance, WaypointRole.PIVOT, floorAndOutside),
                        new LocalWaypoint(descendOutsideAfterAdvance, WaypointRole.PIVOT, transitionSides),
                        new LocalWaypoint(underAlignAfterAdvance, WaypointRole.PIVOT, ceilingOnly),
                        new LocalWaypoint(underTraverseOutsideAfterAdvance, WaypointRole.PIVOT, ceilingOnly),
                        new LocalWaypoint(exitSweepAfterTraverse, WaypointRole.PIVOT, ceilingAndOutside),
                        new LocalWaypoint(riseAfterTraverse, WaypointRole.PIVOT, transitionSides),
                        new LocalWaypoint(settleAfterRise, WaypointRole.PIVOT, floorOnly),
                        new LocalWaypoint(targetPoint, WaypointRole.TARGET, floorOnly)
                )
        );
        return edgeValidator.validate(world, body, candidate).valid() ? candidate : null;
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

        LocalTransitionPlan ceilingUnderpassBypassPlan = resolveCeilingUnderpassBypassPlan(
                world,
                body,
                fromNode,
                toNode,
                adjustedStartPoint,
                adjustedTargetPoint
        );
        if (ceilingUnderpassBypassPlan != null) {
            return ceilingUnderpassBypassPlan;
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
            return null;
        }

        for (List<Direction.Axis> order : orderedAxisPermutations(varyingAxes)) {
            LocalTransitionPlan candidate = buildBufferedDirectPlan(fromNode, toNode, adjustedStartPoint, adjustedTargetPoint, allowedSides, order);
            if (edgeValidator.validate(world, body, candidate).valid()) {
                return candidate;
            }
        }

        return null;
    }

    private String explainDirectPlanFailure(SurfaceWorldView world,
                                            SurfaceTraversalBody body,
                                            SurfacePathNode fromNode,
                                            SurfacePathNode toNode,
                                            Vec3 startPoint,
                                            Vec3 targetPoint) {
        EnumSet<Direction> allowedSides = EnumSet.of(fromNode.side());
        List<LocalTransitionPlan> candidates = new ArrayList<>();
        candidates.add(new LocalTransitionPlan(
                TransitionKind.DIRECT,
                fromNode,
                toNode,
                startPoint,
                List.of(new LocalWaypoint(targetPoint, WaypointRole.DIRECT, allowedSides))
        ));

        List<Direction.Axis> varyingAxes = orderedVaryingAxes(startPoint, targetPoint);
        if (varyingAxes.size() >= 2) {
            for (List<Direction.Axis> order : orderedAxisPermutations(varyingAxes)) {
                candidates.add(buildBufferedDirectPlan(fromNode, toNode, startPoint, targetPoint, allowedSides, order));
            }
        }

        List<String> failures = new ArrayList<>();
        for (int i = 0; i < candidates.size(); i++) {
            LocalTransitionPlan candidate = candidates.get(i);
            SurfaceEdgeValidator.ValidationResult result = edgeValidator.validate(world, body, candidate);
            if (result.valid()) {
                return "direct-plan-has-valid-candidate";
            }
            if (failures.size() < 8) {
                failures.add("#" + i + ":" + candidate.kind() + ":" + result.failureKind() + ":" + result.message());
            }
        }

        return "direct-plan-no-candidate candidates=" + candidates.size() + " failures=[" + String.join(" | ", failures) + "]";
    }

    @Nullable
    private LocalTransitionPlan resolveSharedSupportCornerPlan(SurfaceWorldView world,
                                                               SurfaceTraversalBody body,
                                                               BlockPos sharedSupport,
                                                               SurfacePathNode fromNode,
                                                               SurfacePathNode toNode,
                                                               Vec3 startPoint,
                                                               Vec3 targetPoint) {
        for (LocalTransitionPlan candidate : sharedSupportCornerCandidates(world, body, sharedSupport, fromNode, toNode, startPoint, targetPoint)) {
            if (edgeValidator.validate(world, body, candidate).valid()) {
                return candidate;
            }
        }
        return null;
    }

    private String explainSharedSupportCornerFailure(SurfaceWorldView world,
                                                     SurfaceTraversalBody body,
                                                     BlockPos sharedSupport,
                                                     SurfacePathNode fromNode,
                                                     SurfacePathNode toNode,
                                                     Vec3 startPoint,
                                                     Vec3 targetPoint) {
        List<LocalTransitionPlan> candidates = sharedSupportCornerCandidates(world, body, sharedSupport, fromNode, toNode, startPoint, targetPoint);
        if (candidates.isEmpty()) {
            return "shared-support-corner-no-candidates-generated";
        }

        List<String> failures = new ArrayList<>();
        for (int i = 0; i < candidates.size(); i++) {
            SurfaceEdgeValidator.ValidationResult result = edgeValidator.validate(world, body, candidates.get(i));
            if (result.valid()) {
                return "shared-support-corner-has-valid-candidate";
            }
            if (failures.size() < 6) {
                failures.add("#" + i + ":" + result.failureKind() + ":" + result.message());
            }
        }

        return "shared-support-corner-no-candidate candidates=" + candidates.size() + " failures=[" + String.join(" | ", failures) + "]";
    }

    private List<LocalTransitionPlan> sharedSupportCornerCandidates(SurfaceWorldView world,
                                                                    SurfaceTraversalBody body,
                                                                    BlockPos sharedSupport,
                                                                    SurfacePathNode fromNode,
                                                                    SurfacePathNode toNode,
                                                                    Vec3 startPoint,
                                                                    Vec3 targetPoint) {
        List<LocalTransitionPlan> candidates = new ArrayList<>();
        EnumSet<Direction> transitionSides = EnumSet.of(fromNode.side(), toNode.side());
        List<Vec3> pivotCandidates = sharedSupportPivotCandidates(world, body, sharedSupport, fromNode, toNode, startPoint, targetPoint);
        for (Vec3 pivot : pivotCandidates) {
            candidates.add(new LocalTransitionPlan(
                    TransitionKind.SHARED_SUPPORT_CORNER,
                    fromNode,
                    toNode,
                    startPoint,
                    compactWaypoints(
                            new LocalWaypoint(pivot, WaypointRole.PIVOT, transitionSides),
                            new LocalWaypoint(targetPoint, WaypointRole.TARGET, transitionSides)
                    )
            ));
        }

        List<Direction.Axis> varyingAxes = orderedVaryingAxes(startPoint, targetPoint);
        if (varyingAxes.size() >= 2) {
            for (List<Direction.Axis> order : orderedAxisPermutations(varyingAxes)) {
                candidates.add(buildBufferedSharedSupportCornerPlan(
                        fromNode,
                        toNode,
                        startPoint,
                        targetPoint,
                        transitionSides,
                        order
                ));
            }
        }

        if (isCeilingWallSharedSupportCorner(fromNode, toNode)) {
            Direction.Axis freeAxis = freeAxis(fromNode.side(), toNode.side());
            if (freeAxis != null) {
                double startFree = axisValue(startPoint, freeAxis);
                double targetFree = axisValue(targetPoint, freeAxis);
                List<Direction.Axis> nonFreeAxes = new ArrayList<>();
                for (Direction.Axis axis : orderedVaryingAxes(startPoint, targetPoint)) {
                    if (axis != freeAxis) {
                        nonFreeAxes.add(axis);
                    }
                }
                for (double offset : cornerSweepOffsets(body)) {
                    if (Math.abs(offset) <= AXIS_EPSILON) {
                        continue;
                    }
                    Vec3 sweepOut = withAxis(startPoint, freeAxis, startFree + offset);
                    if (samePoint(sweepOut, startPoint)) {
                        continue;
                    }
                    for (List<Direction.Axis> order : orderedAxisPermutations(nonFreeAxes)) {
                        List<LocalWaypoint> waypoints = new ArrayList<>();
                        waypoints.add(new LocalWaypoint(sweepOut, WaypointRole.PIVOT, transitionSides));
                        Vec3 current = sweepOut;
                        for (Direction.Axis axis : order) {
                            Vec3 next = withAxis(current, axis, axisValue(targetPoint, axis));
                            if (!samePoint(current, next)) {
                                waypoints.add(new LocalWaypoint(next, WaypointRole.PIVOT, transitionSides));
                                current = next;
                            }
                        }
                        Vec3 sweepBack = withAxis(current, freeAxis, targetFree);
                        if (!samePoint(current, sweepBack)) {
                            waypoints.add(new LocalWaypoint(sweepBack, WaypointRole.PIVOT, transitionSides));
                            current = sweepBack;
                        }
                        if (!samePoint(current, targetPoint)) {
                            waypoints.add(new LocalWaypoint(targetPoint, WaypointRole.TARGET, transitionSides));
                        } else if (!waypoints.isEmpty()) {
                            LocalWaypoint last = waypoints.remove(waypoints.size() - 1);
                            waypoints.add(new LocalWaypoint(last.target(), WaypointRole.TARGET, transitionSides));
                        }
                        LocalTransitionPlan candidate = new LocalTransitionPlan(
                                TransitionKind.SHARED_SUPPORT_CORNER,
                                fromNode,
                                toNode,
                                startPoint,
                                List.copyOf(waypoints)
                        );
                        candidates.add(candidate);
                    }
                }
            }
        }
        return List.copyOf(candidates);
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

        if (isCeilingWallSharedSupportCorner(fromNode, toNode)) {
            for (double offset : cornerSweepOffsets(body)) {
                if (Math.abs(offset) <= AXIS_EPSILON) {
                    continue;
                }
                addPivotCandidate(candidates, withAxis(base, freeAxis, midpointFree + offset));
            }
        }

        return List.copyOf(candidates);
    }

    private static boolean isCeilingWallSharedSupportCorner(SurfacePathNode fromNode, SurfacePathNode toNode) {
        return (fromNode.side() == Direction.UP && toNode.side().getAxis() != Direction.Axis.Y)
                || (toNode.side() == Direction.UP && fromNode.side().getAxis() != Direction.Axis.Y);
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

    private static LocalTransitionPlan buildBufferedSharedSupportCornerPlan(SurfacePathNode fromNode,
                                                                            SurfacePathNode toNode,
                                                                            Vec3 startPoint,
                                                                            Vec3 targetPoint,
                                                                            EnumSet<Direction> transitionSides,
                                                                            List<Direction.Axis> order) {
        List<LocalWaypoint> waypoints = new ArrayList<>();
        Vec3 current = startPoint;
        for (Direction.Axis axis : order) {
            Vec3 next = withAxis(current, axis, axisValue(targetPoint, axis));
            if (!samePoint(current, next)) {
                waypoints.add(new LocalWaypoint(next, WaypointRole.PIVOT, transitionSides));
                current = next;
            }
        }
        if (!samePoint(current, targetPoint)) {
            waypoints.add(new LocalWaypoint(targetPoint, WaypointRole.TARGET, transitionSides));
        } else if (!waypoints.isEmpty()) {
            LocalWaypoint last = waypoints.remove(waypoints.size() - 1);
            waypoints.add(new LocalWaypoint(last.target(), WaypointRole.TARGET, transitionSides));
        } else {
            waypoints.add(new LocalWaypoint(targetPoint, WaypointRole.TARGET, transitionSides));
        }

        return new LocalTransitionPlan(
                TransitionKind.SHARED_SUPPORT_CORNER,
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

    private static double supportExteriorCoordinate(List<AABB> supportBoxes,
                                                    Direction wallSide,
                                                    SurfaceTraversalBody body) {
        Direction.Axis axis = wallSide.getAxis();
        int outwardSign = switch (wallSide) {
            case WEST, NORTH -> 1;
            case EAST, SOUTH -> -1;
            default -> 0;
        };
        double epsilon = 1.0E-3D;
        return outwardSign > 0
                ? maxCoordinate(supportBoxes, axis) + body.halfWidth() + epsilon
                : minCoordinate(supportBoxes, axis) - body.halfWidth() - epsilon;
    }

    private boolean isBlockedFloorNode(SurfaceWorldView world,
                                       SurfaceTraversalBody body,
                                       BlockPos floorPos) {
        if (!SurfaceShapeGeometry.supportsAttachmentFace(world, floorPos.below(), Direction.DOWN)) {
            return true;
        }

        Vec3 anchor = targetPointResolver.resolveAnchorPoint(world, new SurfacePathNode(floorPos, Direction.DOWN), body);
        return SurfaceShapeGeometry.collides(world, body.aabbAt(anchor));
    }

    @Nullable
    private UnderpassCorridor resolveUnderpassCorridor(SurfaceWorldView world,
                                                       SurfaceTraversalBody body,
                                                       BlockPos floorPos,
                                                       Direction.Axis moveAxis) {
        BlockPos supportPos = floorPos.below();
        if (!SurfaceShapeGeometry.hasBroadAttachmentFace(world, supportPos, Direction.UP)) {
            return null;
        }

        Direction.Axis lateralAxis = moveAxis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        double referenceSurface = SurfaceShapeGeometry.attachmentSurfaceCoordinate(world, supportPos, Direction.UP);
        Direction positive = lateralAxis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
        Direction negative = lateralAxis == Direction.Axis.X ? Direction.WEST : Direction.NORTH;

        BlockPos minSupport = supportPos;
        while (SurfaceShapeGeometry.hasBroadAttachmentFace(world, minSupport.relative(negative), Direction.UP)
                && Math.abs(SurfaceShapeGeometry.attachmentSurfaceCoordinate(world, minSupport.relative(negative), Direction.UP) - referenceSurface) <= AXIS_EPSILON) {
            minSupport = minSupport.relative(negative);
        }

        BlockPos maxSupport = supportPos;
        while (SurfaceShapeGeometry.hasBroadAttachmentFace(world, maxSupport.relative(positive), Direction.UP)
                && Math.abs(SurfaceShapeGeometry.attachmentSurfaceCoordinate(world, maxSupport.relative(positive), Direction.UP) - referenceSurface) <= AXIS_EPSILON) {
            maxSupport = maxSupport.relative(positive);
        }

        double supportMin = Double.POSITIVE_INFINITY;
        double supportMax = Double.NEGATIVE_INFINITY;
        for (BlockPos cursor = minSupport;; cursor = cursor.relative(positive)) {
            List<AABB> boxes = SurfaceShapeGeometry.translatedBoxes(world, cursor);
            if (boxes.isEmpty()) {
                return null;
            }
            supportMin = Math.min(supportMin, minCoordinate(boxes, lateralAxis));
            supportMax = Math.max(supportMax, maxCoordinate(boxes, lateralAxis));
            if (cursor.equals(maxSupport)) {
                break;
            }
        }

        double minInside = supportMin + body.halfWidth();
        double maxInside = supportMax - body.halfWidth();
        if (minInside > maxInside + AXIS_EPSILON) {
            return null;
        }

        double chosenLateral = clamp(axisValue(blockCenter(floorPos), lateralAxis), minInside, maxInside);
        double moveCoordinate = axisValue(blockCenter(floorPos), moveAxis);
        double underY = referenceSurface - body.halfHeight();
        Vec3 anchor = switch (moveAxis) {
            case X -> new Vec3(moveCoordinate, underY, chosenLateral);
            case Z -> new Vec3(chosenLateral, underY, moveCoordinate);
            case Y -> throw new IllegalStateException("underpass move axis cannot be vertical");
        };
        if (SurfaceShapeGeometry.collides(world, body.aabbAt(anchor))) {
            return null;
        }

        return new UnderpassCorridor(minInside, maxInside, referenceSurface, supportMin, supportMax);
    }

    private static double axisDelta(Vec3 from, Vec3 to, Direction.Axis axis) {
        return Math.abs(axisValue(from, axis) - axisValue(to, axis));
    }

    private static Vec3 blockCenter(BlockPos pos) {
        return new Vec3(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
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

    private static double[] cornerOvershoots(SurfaceTraversalBody body) {
        double maxOvershoot = Math.min(0.6D, Math.max(0.15D, body.halfWidth() * 0.5D));
        return distinctOffsets(0.0D, 0.05D, 0.1D, maxOvershoot);
    }

    private static double[] cornerSweepOffsets(SurfaceTraversalBody body) {
        double sweep = Math.min(1.2D, Math.max(0.3D, body.halfWidth()));
        double halfSweep = sweep * 0.5D;
        return distinctOffsets(0.0D, 0.15D, -0.15D, halfSweep, -halfSweep, sweep, -sweep);
    }

    private static double[] distinctOffsets(double... values) {
        List<Double> distinct = new ArrayList<>();
        for (double value : values) {
            boolean exists = false;
            for (double existing : distinct) {
                if (Math.abs(existing - value) <= AXIS_EPSILON) {
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                distinct.add(value);
            }
        }

        double[] result = new double[distinct.size()];
        for (int i = 0; i < distinct.size(); i++) {
            result[i] = distinct.get(i);
        }
        return result;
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

    private record UnderpassCorridor(double minInside,
                                     double maxInside,
                                     double surfaceY,
                                     double supportMin,
                                     double supportMax) {

        @Nullable
        private UnderpassCorridor intersect(UnderpassCorridor other) {
            double mergedMinInside = Math.max(minInside, other.minInside);
            double mergedMaxInside = Math.min(maxInside, other.maxInside);
            if (mergedMinInside > mergedMaxInside + AXIS_EPSILON) {
                return null;
            }
            return new UnderpassCorridor(
                    mergedMinInside,
                    mergedMaxInside,
                    surfaceY,
                    Math.min(supportMin, other.supportMin),
                    Math.max(supportMax, other.supportMax)
            );
        }
    }

    private record PanelTransitionContext(double minCoordinate, double maxCoordinate, double topY, boolean sourceCell) {
    }
}
