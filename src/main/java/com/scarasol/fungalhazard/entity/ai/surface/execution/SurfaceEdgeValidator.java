package com.scarasol.fungalhazard.entity.ai.surface.execution;

import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceShapeGeometry;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

public class SurfaceEdgeValidator {

    private static final double DEFAULT_SAMPLE_SPACING = 0.1D;
    private static final double CONTACT_EPSILON = 1.0E-3D;
    private final double sampleSpacing;

    public SurfaceEdgeValidator() {
        this(DEFAULT_SAMPLE_SPACING);
    }

    public SurfaceEdgeValidator(double sampleSpacing) {
        this.sampleSpacing = sampleSpacing;
    }

    public ValidationResult validate(SurfaceWorldView world, SurfaceTraversalBody body, LocalTransitionPlan plan) {
        if (plan.kind() == TransitionKind.DIRECT_STEPPED) {
            return validateSteppedPlan(world, body, plan);
        }
        if (plan.kind() == TransitionKind.SURMOUNT_THIN_PANEL) {
            return validateLiftedPlan(world, body, plan);
        }

        Vec3 current = plan.startPoint();
        for (int i = 0; i < plan.waypoints().size(); i++) {
            LocalWaypoint waypoint = plan.waypoints().get(i);
            ValidationResult result = validateSegment(world, body, current, waypoint.target(), waypoint.allowedSides(), i);
            if (!result.valid()) {
                return result;
            }
            current = waypoint.target();
        }
        return ValidationResult.success();
    }

    private ValidationResult validateSteppedPlan(SurfaceWorldView world,
                                                 SurfaceTraversalBody body,
                                                 LocalTransitionPlan plan) {
        Vec3 current = plan.startPoint();
        boolean sampleContinuousCollision = plan.fromNode().side() == Direction.DOWN
                && plan.toNode().side() == Direction.DOWN;
        if (plan.fromNode().side() != plan.toNode().side()) {
            sampleContinuousCollision = true;
        }
        for (int i = 0; i < plan.waypoints().size(); i++) {
            LocalWaypoint waypoint = plan.waypoints().get(i);
            Vec3 target = waypoint.target();
            if (sampleContinuousCollision) {
                ValidationResult result = validateCollisionOnlySegment(world, body, current, target, i);
                if (!result.valid()) {
                    return result;
                }
            } else {
                AABB startBox = body.aabbAt(current);
                if (SurfaceShapeGeometry.collides(world, startBox)) {
                    return new ValidationResult(false, i, FailureKind.COLLISION,
                            "collision at " + current + " while validating segment " + i);
                }
                AABB targetBox = body.aabbAt(target);
                if (SurfaceShapeGeometry.collides(world, targetBox)) {
                    return new ValidationResult(false, i, FailureKind.COLLISION,
                            "collision at " + target + " while validating segment " + i);
                }
            }

            AABB targetBox = body.aabbAt(target);
            if (requiresContinuousSupport(waypoint) && !hasSupport(world, targetBox, waypoint.allowedSides())) {
                return new ValidationResult(false, i, FailureKind.ATTACHMENT_LOSS,
                        "lost support at " + target + " while validating segment " + i);
            }

            current = target;
        }

        return ValidationResult.success();
    }

    private ValidationResult validateCollisionOnlySegment(SurfaceWorldView world,
                                                          SurfaceTraversalBody body,
                                                          Vec3 from,
                                                          Vec3 to,
                                                          int segmentIndex) {
        Vec3 delta = to.subtract(from);
        double distance = delta.length();
        int steps = Math.max(1, (int) Math.ceil(distance / sampleSpacing));

        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            Vec3 point = from.lerp(to, t);
            AABB box = body.aabbAt(point);
            if (SurfaceShapeGeometry.collides(world, box)) {
                return new ValidationResult(false, segmentIndex, FailureKind.COLLISION,
                        "collision at " + point + " while validating segment " + segmentIndex);
            }
        }

        return ValidationResult.success();
    }

    private ValidationResult validateLiftedPlan(SurfaceWorldView world,
                                                SurfaceTraversalBody body,
                                                LocalTransitionPlan plan) {
        Vec3 current = plan.startPoint();
        for (int i = 0; i < plan.waypoints().size(); i++) {
            LocalWaypoint waypoint = plan.waypoints().get(i);
            Vec3 target = waypoint.target();
            Vec3 delta = target.subtract(current);
            double distance = delta.length();
            int steps = Math.max(1, (int) Math.ceil(distance / sampleSpacing));

            for (int step = 0; step <= steps; step++) {
                double t = (double) step / steps;
                Vec3 point = current.lerp(target, t);
                AABB box = body.aabbAt(point);
                if (SurfaceShapeGeometry.collides(world, box)) {
                    return new ValidationResult(false, i, FailureKind.COLLISION,
                            "collision at " + point + " while validating segment " + i);
                }
            }

            if (requiresContinuousSupport(waypoint) && !hasSupport(world, body.aabbAt(target), waypoint.allowedSides())) {
                return new ValidationResult(false, i, FailureKind.ATTACHMENT_LOSS,
                        "lost support at " + target + " while validating segment " + i);
            }
            current = target;
        }

        return ValidationResult.success();
    }

    private ValidationResult validateSegment(SurfaceWorldView world,
                                             SurfaceTraversalBody body,
                                             Vec3 from,
                                             Vec3 to,
                                             EnumSet<Direction> allowedSides,
                                             int segmentIndex) {
        Vec3 delta = to.subtract(from);
        double distance = delta.length();
        int steps = Math.max(1, (int) Math.ceil(distance / sampleSpacing));

        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            Vec3 point = from.lerp(to, t);
            AABB box = body.aabbAt(point);

            if (SurfaceShapeGeometry.collides(world, box)) {
                return new ValidationResult(false, segmentIndex, FailureKind.COLLISION,
                        "collision at " + point + " while validating segment " + segmentIndex);
            }
            if (!hasSupport(world, box, allowedSides)) {
                return new ValidationResult(false, segmentIndex, FailureKind.ATTACHMENT_LOSS,
                        "lost support at " + point + " while validating segment " + segmentIndex);
            }
        }

        return ValidationResult.success();
    }

    private static boolean hasSupport(SurfaceWorldView world, AABB box, EnumSet<Direction> allowedSides) {
        for (Direction side : allowedSides) {
            AABB nudged = box.move(
                    side.getStepX() * CONTACT_EPSILON,
                    side.getStepY() * CONTACT_EPSILON,
                    side.getStepZ() * CONTACT_EPSILON
            );
            if (SurfaceShapeGeometry.collides(world, nudged)) {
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
                if (SurfaceShapeGeometry.collides(world, nudged)) {
                    return true;
                }
            }
        }

        return false;
    }

    private static boolean requiresContinuousSupport(LocalWaypoint waypoint) {
        return switch (waypoint.role()) {
            case TARGET, DIRECT -> true;
            case PIVOT -> false;
        };
    }

    public enum FailureKind {
        COLLISION,
        ATTACHMENT_LOSS
    }

    public record ValidationResult(boolean valid, int segmentIndex, FailureKind failureKind, String message) {
        public static ValidationResult success() {
            return new ValidationResult(true, -1, null, "");
        }
    }
}
