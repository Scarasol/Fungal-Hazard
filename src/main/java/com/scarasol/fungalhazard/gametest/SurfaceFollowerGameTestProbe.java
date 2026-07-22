package com.scarasol.fungalhazard.gametest;

import com.scarasol.fungalhazard.entity.ai.surface.LevelSurfaceWorldView;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.execution.LocalTransitionPlan;
import com.scarasol.fungalhazard.entity.ai.surface.execution.LocalTransitionResolver;
import com.scarasol.fungalhazard.entity.ai.surface.execution.LocalWaypoint;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerConfig;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerResult;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerSnapshot;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerStatus;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GameTest-only observer. It replays public resolver calls for diagnosis but
 * never supplies data back to the follower under test.
 */
final class SurfaceFollowerGameTestProbe {

    private static final double CONTACT_EPSILON = 1.0E-3D;
    private static final double DELTA_EPSILON = 1.0E-6D;
    private static final double SEGMENT_SAMPLE_STEP = 0.05D;
    private static final int MAX_SEGMENT_SAMPLES = 64;
    private static final int MAX_COLLISION_BOXES = 24;

    private SurfaceFollowerGameTestProbe() {
    }

    static Map<String, Object> observeTick(LevelSurfaceWorldView world,
                                           SurfaceTraversalBody body,
                                           SurfacePathFollowerConfig config,
                                           List<SurfacePathNode> path,
                                           @Nullable SurfacePathFollowerSnapshot before,
                                           @Nullable SurfacePathFollowerResult beforeResult,
                                           SurfacePathFollowerSnapshot after,
                                           SurfacePathFollowerResult afterResult) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("diagnosticScope", "GAME_TEST_OBSERVER");
        payload.put("drivesFollower", false);
        payload.put("before", snapshotPayload(before, beforeResult));
        payload.put("after", snapshotPayload(after, afterResult));
        if (before != null) {
            payload.put("actualDelta", vec(after.currentPosition().subtract(before.currentPosition())));
        }

        List<String> events = events(before, beforeResult, after, afterResult);
        payload.put("events", events);
        if (!requiresTransitionReplay(events)) {
            return payload;
        }

        Set<Integer> edgeIndices = new LinkedHashSet<>();
        if (before != null) {
            edgeIndices.add(before.edgeIndex());
        }
        edgeIndices.add(after.edgeIndex());
        List<Map<String, Object>> replays = new ArrayList<>();
        for (int edgeIndex : edgeIndices) {
            SurfacePathFollowerSnapshot reference = before != null && before.edgeIndex() == edgeIndex
                    ? before
                    : after;
            replays.add(replayEdge(world, body, config, path, edgeIndex, reference));
        }
        payload.put("transitionReplays", replays);
        return payload;
    }

    private static List<String> events(@Nullable SurfacePathFollowerSnapshot before,
                                       @Nullable SurfacePathFollowerResult beforeResult,
                                       SurfacePathFollowerSnapshot after,
                                       SurfacePathFollowerResult afterResult) {
        List<String> events = new ArrayList<>();
        if (before == null) {
            events.add("BEGIN");
        } else {
            if (after.edgeIndex() != before.edgeIndex()) {
                events.add("EDGE_CHANGED");
            }
            if (after.waypointIndex() != before.waypointIndex()) {
                events.add("WAYPOINT_CHANGED");
            }
        }
        if (beforeResult != null && afterResult.recoveryCount() > beforeResult.recoveryCount()) {
            events.add("RECOVERY_COUNT_INCREASED");
        }
        if (beforeResult != null && afterResult.replanCount() > beforeResult.replanCount()) {
            events.add("REPLAN_COUNT_INCREASED");
        }
        if (after.status() == SurfacePathFollowerStatus.FAILED
                && (before == null || before.status() != SurfacePathFollowerStatus.FAILED)) {
            events.add("STATUS_FAILED");
        }
        if (after.status() == SurfacePathFollowerStatus.SUCCEEDED
                && (before == null || before.status() != SurfacePathFollowerStatus.SUCCEEDED)) {
            events.add("STATUS_SUCCEEDED");
        }
        return List.copyOf(events);
    }

    private static boolean requiresTransitionReplay(List<String> events) {
        return events.contains("RECOVERY_COUNT_INCREASED")
                || events.contains("REPLAN_COUNT_INCREASED")
                || events.contains("STATUS_FAILED");
    }

    private static Map<String, Object> replayEdge(LevelSurfaceWorldView world,
                                                  SurfaceTraversalBody body,
                                                  SurfacePathFollowerConfig config,
                                                  List<SurfacePathNode> path,
                                                  int edgeIndex,
                                                  SurfacePathFollowerSnapshot reference) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("replayScope", "fresh-canonical-public-resolver-call");
        payload.put("edgeIndex", edgeIndex);
        payload.put("referencePosition", vec(reference.currentPosition()));
        payload.put("referenceWaypointIndex", reference.waypointIndex());
        payload.put("observedActiveKind", reference.activeKind() == null ? "" : reference.activeKind().name());
        if (edgeIndex < 0 || edgeIndex + 1 >= path.size()) {
            payload.put("available", false);
            payload.put("reason", "edge-index-out-of-range");
            return payload;
        }

        SurfacePathNode from = path.get(edgeIndex);
        SurfacePathNode to = path.get(edgeIndex + 1);
        payload.put("from", nodeSignature(from));
        payload.put("to", nodeSignature(to));
        LocalTransitionResolver resolver = new LocalTransitionResolver();
        LocalTransitionPlan plan = resolver.resolve(world, body, from, to);
        if (plan == null) {
            payload.put("available", false);
            payload.put("reason", resolver.explainResolveFailure(world, body, from, to));
            return payload;
        }

        payload.put("available", true);
        payload.put("planSignature", planSignature(plan));
        payload.put("kind", plan.kind().name());
        payload.put("activeKindMatches", reference.activeKind() == plan.kind());
        payload.put("startPoint", vec(plan.startPoint()));
        payload.put("movementModel", "minecraft-per-step-clipping");
        payload.put("waypoints", plan.waypoints().stream().map(SurfaceFollowerGameTestProbe::waypointPayload).toList());
        payload.put("segments", segmentProbes(world, body, plan));

        int waypointIndex = Math.max(0, Math.min(reference.waypointIndex(), plan.waypoints().size() - 1));
        if (!plan.waypoints().isEmpty()) {
            LocalWaypoint waypoint = plan.waypoints().get(waypointIndex);
            payload.put("stepReplay", stepProbe(
                    world, body, config, reference.currentPosition(), waypoint, waypointIndex
            ));
        }
        return payload;
    }

    private static List<Map<String, Object>> segmentProbes(LevelSurfaceWorldView world,
                                                           SurfaceTraversalBody body,
                                                           LocalTransitionPlan plan) {
        List<Map<String, Object>> probes = new ArrayList<>();
        Vec3 from = plan.startPoint();
        for (int i = 0; i < plan.waypoints().size(); i++) {
            LocalWaypoint waypoint = plan.waypoints().get(i);
            Vec3 requested = waypoint.target().subtract(from);
            Vec3 allowed = allowedDelta(world, body.aabbAt(from), requested);
            Map<String, Object> probe = new LinkedHashMap<>();
            probe.put("segmentIndex", i);
            probe.put("from", vec(from));
            probe.put("to", vec(waypoint.target()));
            probe.put("requestedDelta", vec(requested));
            probe.put("mcAllowedDelta", vec(allowed));
            probe.put("mcRestricted", !sameDelta(requested, allowed));
            probe.put("startAabb", box(body.aabbAt(from)));
            probe.put("targetAabb", box(body.aabbAt(waypoint.target())));
            probe.put("startCollides", world.collides(body.aabbAt(from)));
            probe.put("targetCollides", world.collides(body.aabbAt(waypoint.target())));
            probe.put("sweepCollisions", collisionBoxesPayload(
                    world, body.aabbAt(from).expandTowards(requested).inflate(DELTA_EPSILON)
            ));
            probe.put("axisClip", axisClipPayload(world, body.aabbAt(from), requested));
            probe.put("idealSegmentCollision", idealSegmentCollisionPayload(
                    world, body, from, waypoint.target()
            ));
            probe.put("targetTravelSupport", supportPayload(
                    world, body.aabbAt(waypoint.target()), waypoint.travelSides()
            ));
            probe.put("targetArrivalSupport", supportPayload(
                    world, body.aabbAt(waypoint.target()), waypoint.arrivalSides()
            ));
            probes.add(probe);
            from = waypoint.target();
        }
        return List.copyOf(probes);
    }

    private static Map<String, Object> stepProbe(LevelSurfaceWorldView world,
                                                 SurfaceTraversalBody body,
                                                 SurfacePathFollowerConfig config,
                                                 Vec3 current,
                                                 LocalWaypoint waypoint,
                                                 int waypointIndex) {
        Vec3 toTarget = waypoint.target().subtract(current);
        double distance = toTarget.length();
        Vec3 requestedTarget;
        if (distance <= config.waypointReachDistance() || distance <= DELTA_EPSILON) {
            requestedTarget = waypoint.target();
        } else {
            double moveDistance = Math.min(config.stepDistancePerTick(), distance);
            requestedTarget = current.add(toTarget.scale(moveDistance / distance));
        }

        Vec3 requestedDelta = requestedTarget.subtract(current);
        AABB startBox = body.aabbAt(current);
        Vec3 allowed = allowedDelta(world, startBox, requestedDelta);
        Vec3 actualTarget = current.add(allowed);
        boolean reachesWaypoint = actualTarget.distanceToSqr(waypoint.target())
                <= config.waypointReachDistance() * config.waypointReachDistance();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("waypointIndex", waypointIndex);
        payload.put("waypoint", waypointPayload(waypoint));
        payload.put("current", vec(current));
        payload.put("requestedTarget", vec(requestedTarget));
        payload.put("requestedDelta", vec(requestedDelta));
        payload.put("mcAllowedDelta", vec(allowed));
        payload.put("mcRestricted", !sameDelta(requestedDelta, allowed));
        payload.put("actualTarget", vec(actualTarget));
        payload.put("reachesWaypoint", reachesWaypoint);
        payload.put("startAabb", box(startBox));
        payload.put("requestedTargetAabb", box(body.aabbAt(requestedTarget)));
        payload.put("actualTargetAabb", box(body.aabbAt(actualTarget)));
        payload.put("startCollides", world.collides(startBox));
        payload.put("requestedTargetCollides", world.collides(body.aabbAt(requestedTarget)));
        payload.put("sweepCollisions", collisionBoxesPayload(
                world, startBox.expandTowards(requestedDelta).inflate(DELTA_EPSILON)
        ));
        payload.put("axisClip", axisClipPayload(world, startBox, requestedDelta));
        payload.put("idealStepCollision", idealSegmentCollisionPayload(
                world, body, current, requestedTarget
        ));
        payload.put("actualTravelSupport", supportPayload(world, body.aabbAt(actualTarget), waypoint.travelSides()));
        payload.put("actualArrivalSupport", supportPayload(world, body.aabbAt(actualTarget), waypoint.arrivalSides()));
        return payload;
    }

    private static Map<String, Object> axisClipPayload(LevelSurfaceWorldView world,
                                                        AABB startBox,
                                                        Vec3 requested) {
        List<Direction.Axis> order = new ArrayList<>(3);
        if (Math.abs(requested.y) > 0.0D) {
            order.add(Direction.Axis.Y);
        }
        boolean zFirst = Math.abs(requested.x) < Math.abs(requested.z);
        if (zFirst && Math.abs(requested.z) > 0.0D) {
            order.add(Direction.Axis.Z);
        }
        if (Math.abs(requested.x) > 0.0D) {
            order.add(Direction.Axis.X);
        }
        if (!zFirst && Math.abs(requested.z) > 0.0D) {
            order.add(Direction.Axis.Z);
        }

        AABB currentBox = startBox;
        List<Map<String, Object>> steps = new ArrayList<>(order.size());
        for (Direction.Axis axis : order) {
            Vec3 axisRequested = axisVector(requested, axis);
            Vec3 axisAllowed = allowedDelta(world, currentBox, axisRequested);
            AABB sweep = currentBox.expandTowards(axisRequested).inflate(DELTA_EPSILON);
            Map<String, Object> step = new LinkedHashMap<>();
            step.put("axis", axis.getName());
            step.put("startAabb", box(currentBox));
            step.put("requestedDelta", vec(axisRequested));
            step.put("allowedDelta", vec(axisAllowed));
            step.put("restricted", !sameDelta(axisRequested, axisAllowed));
            step.put("sweepCollisions", collisionBoxesPayload(world, sweep));
            steps.add(step);
            currentBox = currentBox.move(axisAllowed);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("order", order.stream().map(Direction.Axis::getName).toList());
        payload.put("steps", List.copyOf(steps));
        payload.put("finalAabb", box(currentBox));
        return payload;
    }

    private static Map<String, Object> idealSegmentCollisionPayload(LevelSurfaceWorldView world,
                                                                     SurfaceTraversalBody body,
                                                                     Vec3 from,
                                                                     Vec3 to) {
        Vec3 delta = to.subtract(from);
        double length = delta.length();
        int sampleCount = Math.min(
                MAX_SEGMENT_SAMPLES,
                Math.max(1, (int) Math.ceil(length / SEGMENT_SAMPLE_STEP))
        );
        Map<String, Object> firstCollision = null;
        int checked = 0;
        for (int i = 1; i <= sampleCount; i++) {
            double fraction = (double) i / (double) sampleCount;
            Vec3 point = from.add(delta.scale(fraction));
            AABB bodyBox = body.aabbAt(point);
            checked++;
            if (world.collides(bodyBox)) {
                firstCollision = new LinkedHashMap<>();
                firstCollision.put("sampleIndex", i);
                firstCollision.put("fraction", fraction);
                firstCollision.put("point", vec(point));
                firstCollision.put("bodyAabb", box(bodyBox));
                firstCollision.put("collisionBoxes", collisionBoxesPayload(
                        world, bodyBox.inflate(DELTA_EPSILON)
                ));
                break;
            }
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sampleStep", SEGMENT_SAMPLE_STEP);
        payload.put("sampleCount", sampleCount);
        payload.put("checkedSamples", checked);
        payload.put("collisionFound", firstCollision != null);
        payload.put("firstCollision", firstCollision == null ? Map.of() : firstCollision);
        return payload;
    }

    private static Map<String, Object> collisionBoxesPayload(LevelSurfaceWorldView world, AABB bounds) {
        List<AABB> collisions = world.collisionBoxes(bounds);
        int count = Math.min(collisions.size(), MAX_COLLISION_BOXES);
        List<Map<String, Object>> boxes = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            AABB collision = collisions.get(i);
            BlockPos blockPos = BlockPos.containing(
                    (collision.minX + collision.maxX) * 0.5D,
                    (collision.minY + collision.maxY) * 0.5D,
                    (collision.minZ + collision.maxZ) * 0.5D
            );
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("blockPos", blockPos(blockPos));
            payload.put("blockState", world.level().getBlockState(blockPos).toString());
            payload.put("aabb", box(collision));
            boxes.add(payload);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("bounds", box(bounds));
        payload.put("count", collisions.size());
        payload.put("truncated", collisions.size() > count);
        payload.put("boxes", List.copyOf(boxes));
        return payload;
    }

    private static Vec3 axisVector(Vec3 vector, Direction.Axis axis) {
        return switch (axis) {
            case X -> new Vec3(vector.x, 0.0D, 0.0D);
            case Y -> new Vec3(0.0D, vector.y, 0.0D);
            case Z -> new Vec3(0.0D, 0.0D, vector.z);
        };
    }

    private static Map<String, Object> supportPayload(LevelSurfaceWorldView world,
                                                      AABB box,
                                                      EnumSet<Direction> allowedSides) {
        Map<String, Boolean> singleSides = new LinkedHashMap<>();
        boolean supported = false;
        for (Direction side : allowedSides) {
            AABB nudged = box.move(
                    side.getStepX() * CONTACT_EPSILON,
                    side.getStepY() * CONTACT_EPSILON,
                    side.getStepZ() * CONTACT_EPSILON
            );
            boolean touches = world.collides(nudged);
            singleSides.put(side.getName(), touches);
            supported |= touches;
        }

        Map<String, Boolean> sidePairs = new LinkedHashMap<>();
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
                boolean touches = world.collides(nudged);
                sidePairs.put(first.getName() + "+" + second.getName(), touches);
                supported |= touches;
            }
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sides", allowedSides.stream().map(Direction::getName).sorted().toList());
        payload.put("singleSideContacts", singleSides);
        payload.put("pairContacts", sidePairs);
        payload.put("supportedByContactProbe", supported);
        return payload;
    }

    private static Vec3 allowedDelta(LevelSurfaceWorldView world, AABB box, Vec3 requested) {
        if (requested.lengthSqr() == 0.0D) {
            return requested;
        }
        return world.clipMovement(box, requested);
    }

    private static boolean sameDelta(Vec3 requested, Vec3 allowed) {
        return Math.abs(requested.x - allowed.x) <= DELTA_EPSILON
                && Math.abs(requested.y - allowed.y) <= DELTA_EPSILON
                && Math.abs(requested.z - allowed.z) <= DELTA_EPSILON;
    }

    private static Map<String, Object> waypointPayload(LocalWaypoint waypoint) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("target", vec(waypoint.target()));
        payload.put("role", waypoint.role().name());
        payload.put("travelSides", waypoint.travelSides().stream().map(Direction::getName).sorted().toList());
        payload.put("arrivalSides", waypoint.arrivalSides().stream().map(Direction::getName).sorted().toList());
        return payload;
    }

    private static Object snapshotPayload(@Nullable SurfacePathFollowerSnapshot snapshot,
                                          @Nullable SurfacePathFollowerResult result) {
        if (snapshot == null || result == null) {
            return Map.of("available", false);
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("status", snapshot.status().name());
        payload.put("edgeIndex", snapshot.edgeIndex());
        payload.put("waypointIndex", snapshot.waypointIndex());
        payload.put("hasActivePlan", snapshot.hasActivePlan());
        payload.put("position", vec(snapshot.currentPosition()));
        payload.put("activeKind", snapshot.activeKind() == null ? "" : snapshot.activeKind().name());
        payload.put("recoveryCount", result.recoveryCount());
        payload.put("replanCount", result.replanCount());
        payload.put("message", result.message());
        if (snapshot.attachmentState() != null) {
            payload.put("primarySide", snapshot.attachmentState().primarySide().getName());
            payload.put("attachmentAnchor", blockPos(snapshot.attachmentState().lastStableAnchor()));
            payload.put("transitioning", snapshot.attachmentState().transitioning());
        }
        return payload;
    }

    private static String planSignature(LocalTransitionPlan plan) {
        StringBuilder builder = new StringBuilder(plan.kind().name());
        builder.append('|').append(nodeSignature(plan.fromNode()));
        builder.append("->").append(nodeSignature(plan.toNode()));
        builder.append('|').append(formatVec(plan.startPoint()));
        for (LocalWaypoint waypoint : plan.waypoints()) {
            builder.append("->").append(formatVec(waypoint.target()));
            builder.append(':').append(waypoint.role().name());
            builder.append(":travel=").append(waypoint.travelSides().stream().map(Direction::getName).sorted().toList());
            builder.append(":arrival=").append(waypoint.arrivalSides().stream().map(Direction::getName).sorted().toList());
        }
        return builder.toString();
    }

    private static String nodeSignature(SurfacePathNode node) {
        return "(" + node.pos().getX() + "," + node.pos().getY() + "," + node.pos().getZ() + "):"
                + node.side().getName() + "#" + node.region();
    }

    private static String formatVec(Vec3 point) {
        return "(%.6f,%.6f,%.6f)".formatted(point.x, point.y, point.z);
    }

    private static Object blockPos(@Nullable net.minecraft.core.BlockPos pos) {
        return pos == null ? List.of() : List.of(pos.getX(), pos.getY(), pos.getZ());
    }

    private static List<Double> vec(Vec3 point) {
        return List.of(point.x, point.y, point.z);
    }

    private static List<Double> box(AABB box) {
        return List.of(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
    }
}
