package com.scarasol.fungalhazard.entity.ai.surface.execution;

import com.scarasol.fungalhazard.entity.ai.surface.SurfaceAStarSearch.Neighbor;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathSupport;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceShapeGeometry;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceShapeGeometry.AttachmentPatch;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

/**
 * Builds the body-center configuration space for contact faces. A* nodes are
 * connected free regions and graph edges are portals shared by two regions.
 */
final class SurfaceNodeEvaluator {

    private static final double EPSILON = SurfaceShapeGeometry.INTERSECTION_EPSILON;

    private final SurfaceWorldView world;
    private final SurfaceTraversalBody body;
    private final Map<BlockPos, EnumSet<Direction>> supportedSidesCache = new HashMap<>();
    private final Map<SurfacePathNode, Evaluation> faceCache = new HashMap<>();
    private final Map<AABB, Boolean> collisionCache = new HashMap<>();
    private final Map<PortalKey, Optional<Portal>> portalCache = new HashMap<>();
    private long evaluationNanos;
    private long evaluationChecks;

    SurfaceNodeEvaluator(SurfaceWorldView world, SurfaceTraversalBody body) {
        this.world = world;
        this.body = body;
    }

    Evaluation evaluate(SurfacePathNode node) {
        Evaluation face = faceEvaluation(node.pos(), node.side());
        if (node.region() == SurfacePathNode.ANY_REGION || !face.occupiable()) {
            return face;
        }
        if (node.region() < 0 || node.region() >= face.regions().size()) {
            return new Evaluation(false, "unknown-occupancy-region", null, List.of());
        }

        OccupancyRegion region = face.regions().get(node.region());
        Vec3 anchor = firstFreePoint(region, Vec3.atCenterOf(node.pos()));
        return anchor == null
                ? new Evaluation(false, "occupancy-region-collides", null, List.of())
                : new Evaluation(true, "", anchor, List.of(region));
    }

    List<SurfacePathNode> nodesAt(BlockPos pos) {
        List<SurfacePathNode> nodes = new ArrayList<>();
        for (Direction side : Direction.values()) {
            nodes.addAll(nodesFor(pos, side));
        }
        return List.copyOf(nodes);
    }

    List<SurfacePathNode> nodesFor(BlockPos pos, Direction side) {
        Evaluation evaluation = faceEvaluation(pos, side);
        if (!evaluation.occupiable()) {
            return List.of();
        }
        List<SurfacePathNode> nodes = new ArrayList<>(evaluation.regions().size());
        for (int region = 0; region < evaluation.regions().size(); region++) {
            nodes.add(new SurfacePathNode(pos, side, region));
        }
        return List.copyOf(nodes);
    }

    EnumSet<Direction> supportedSides(BlockPos pos) {
        EnumSet<Direction> cached = supportedSidesCache.get(pos);
        if (cached != null) {
            return copyOf(cached);
        }

        EnumSet<Direction> supported = EnumSet.noneOf(Direction.class);
        for (Direction side : Direction.values()) {
            if (faceEvaluation(pos, side).occupiable()) {
                supported.add(side);
            }
        }
        supportedSidesCache.put(pos, copyOf(supported));
        return copyOf(supported);
    }

    @Nullable
    SurfacePathNode resolveNode(SurfacePathNode node, Vec3 reference) {
        if (node.region() != SurfacePathNode.ANY_REGION && evaluate(node).occupiable()) {
            return node;
        }
        SurfacePathNode best = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (SurfacePathNode candidate : nodesFor(node.pos(), node.side())) {
            double distance = anchor(candidate, reference).distanceToSqr(reference);
            if (distance < bestDistance) {
                best = candidate;
                bestDistance = distance;
            }
        }
        return best;
    }

    @Nullable
    SurfacePathNode resolveConnectedNode(SurfacePathNode from, SurfacePathNode target, Vec3 reference) {
        SurfacePathNode resolvedFrom = resolveNode(from, reference);
        if (resolvedFrom == null) {
            return null;
        }

        List<SurfacePathNode> candidates = target.region() == SurfacePathNode.ANY_REGION
                ? nodesFor(target.pos(), target.side())
                : List.of(target);
        SurfacePathNode best = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (SurfacePathNode candidate : candidates) {
            Portal portal = portal(resolvedFrom, candidate);
            if (portal == null) {
                continue;
            }
            double distance = reference.distanceToSqr(portal.point())
                    + portal.point().distanceToSqr(anchor(candidate, portal.point()));
            if (distance < bestDistance) {
                best = candidate;
                bestDistance = distance;
            }
        }
        return best;
    }

    @Nullable
    List<SurfacePathNode> normalizePath(List<SurfacePathNode> path) {
        if (path.isEmpty()) {
            return List.of();
        }
        List<SurfacePathNode> normalized = new ArrayList<>(path.size());
        SurfacePathNode first = resolveNode(path.get(0), Vec3.atCenterOf(path.get(0).pos()));
        if (first == null) {
            return null;
        }
        normalized.add(first);
        Vec3 reference = anchor(first);
        for (int i = 1; i < path.size(); i++) {
            SurfacePathNode next = resolveConnectedNode(normalized.get(i - 1), path.get(i), reference);
            if (next == null) {
                return null;
            }
            normalized.add(next);
            Portal portal = portal(normalized.get(i - 1), next);
            reference = portal == null ? anchor(next) : portal.point();
        }
        return List.copyOf(normalized);
    }

    Vec3 anchor(SurfacePathNode node) {
        return anchor(node, Vec3.atCenterOf(node.pos()));
    }

    Vec3 anchor(SurfacePathNode node, Vec3 reference) {
        Evaluation evaluation = evaluate(node);
        if (!evaluation.occupiable()) {
            return Vec3.atCenterOf(node.pos());
        }
        Vec3 best = evaluation.anchor();
        double bestDistance = best == null ? Double.POSITIVE_INFINITY : best.distanceToSqr(reference);
        for (OccupancyRegion region : evaluation.regions()) {
            Vec3 candidate = firstFreePoint(region, reference);
            if (candidate != null && candidate.distanceToSqr(reference) < bestDistance) {
                best = candidate;
                bestDistance = candidate.distanceToSqr(reference);
            }
        }
        return best == null ? Vec3.atCenterOf(node.pos()) : best;
    }

    boolean occupies(SurfacePathNode node, Vec3 point) {
        if (collides(body.aabbAt(point))) {
            return false;
        }
        if (node.region() == SurfacePathNode.ANY_REGION) {
            return faceEvaluation(node.pos(), node.side()).regions().stream()
                    .anyMatch(region -> region.contains(point));
        }
        OccupancyRegion region = region(node);
        return region != null && region.contains(point);
    }

    @Nullable
    Vec3 insetFromPortal(SurfacePathNode node,
                         Vec3 portalPoint,
                         Direction.Axis axis,
                         double clearance) {
        OccupancyRegion region = region(node);
        if (region == null || axis == region.normalAxis()) {
            return null;
        }
        Vec3 candidate = withAxis(
                portalPoint,
                axis,
                region.interval(axis).clampInterior(axisValue(portalPoint, axis), clearance)
        );
        return region.contains(candidate) && !collides(body.aabbAt(candidate)) ? candidate : null;
    }

    List<Neighbor> collectNeighbors(SurfacePathNode current, @Nullable Observer observer) {
        SurfacePathNode resolved = resolveNode(current, anchor(current));
        if (resolved == null) {
            return List.of();
        }

        List<Neighbor> neighbors = new ArrayList<>();
        for (SurfacePathNode sameFace : nodesFor(resolved.pos(), resolved.side())) {
            if (!sameFace.equals(resolved)) {
                add(neighbors, resolved, sameFace, "same-face-region", observer);
            }
        }
        for (Direction direction : SurfacePathSupport.tangentialDirections(resolved.side())) {
            addFace(neighbors, resolved, resolved.pos().relative(direction), resolved.side(), "same-side", observer);
        }
        for (Direction side : supportedSides(resolved.pos())) {
            if (side != resolved.side() && side.getAxis() != resolved.side().getAxis()) {
                addFace(neighbors, resolved, resolved.pos(), side, "side-switch", observer);
            }
        }

        BlockPos sharedSupport = resolved.pos().relative(resolved.side());
        for (Direction nextSide : Direction.values()) {
            if (nextSide == resolved.side() || nextSide.getAxis() == resolved.side().getAxis()) {
                continue;
            }
            BlockPos nextPos = sharedSupport.relative(nextSide.getOpposite());
            if (!nextPos.equals(resolved.pos())) {
                addFace(neighbors, resolved, nextPos, nextSide, "surface-transition", observer);
            }
        }
        return List.copyOf(neighbors);
    }

    boolean corridorAllows(SurfacePathNode from, SurfacePathNode to) {
        return portal(from, to) != null;
    }

    @Nullable
    Portal portal(SurfacePathNode from, SurfacePathNode to) {
        if (from.region() == SurfacePathNode.ANY_REGION || to.region() == SurfacePathNode.ANY_REGION) {
            Portal best = null;
            double bestDistance = Double.POSITIVE_INFINITY;
            List<SurfacePathNode> fromNodes = from.region() == SurfacePathNode.ANY_REGION
                    ? nodesFor(from.pos(), from.side()) : List.of(from);
            List<SurfacePathNode> toNodes = to.region() == SurfacePathNode.ANY_REGION
                    ? nodesFor(to.pos(), to.side()) : List.of(to);
            for (SurfacePathNode fromNode : fromNodes) {
                for (SurfacePathNode toNode : toNodes) {
                    Portal candidate = portal(fromNode, toNode);
                    if (candidate == null) {
                        continue;
                    }
                    double distance = anchor(fromNode).distanceToSqr(candidate.point())
                            + candidate.point().distanceToSqr(anchor(toNode));
                    if (distance < bestDistance) {
                        best = candidate;
                        bestDistance = distance;
                    }
                }
            }
            return best;
        }

        PortalKey key = PortalKey.of(from, to);
        return portalCache.computeIfAbsent(key, ignored -> Optional.ofNullable(computePortal(from, to)))
                .orElse(null);
    }

    Timing timing() {
        return new Timing(evaluationNanos, evaluationChecks);
    }

    private Evaluation faceEvaluation(BlockPos pos, Direction side) {
        SurfacePathNode key = new SurfacePathNode(pos, side);
        return faceCache.computeIfAbsent(key, this::computeFace);
    }

    private Evaluation computeFace(SurfacePathNode node) {
        long start = System.nanoTime();
        evaluationChecks++;
        try {
            BlockPos supportPos = node.pos().relative(node.side());
            List<AttachmentPatch> patches = SurfaceShapeGeometry.attachmentPatches(world, supportPos, node.side());
            if (patches.isEmpty()) {
                return new Evaluation(false, "missing-attachment-face", null, List.of());
            }

            List<OccupancyRegion> regions = new ArrayList<>();
            for (AttachmentPatch patch : patches) {
                collectPatchRegions(node, patch, regions);
            }
            regions.removeIf(region -> firstFreePoint(region, Vec3.atCenterOf(node.pos())) == null);
            regions.sort(Comparator
                    .comparing((OccupancyRegion region) -> region.normalAxis().ordinal())
                    .thenComparingDouble(OccupancyRegion::normal)
                    .thenComparingDouble(region -> region.first().min())
                    .thenComparingDouble(region -> region.first().max())
                    .thenComparingDouble(region -> region.second().min())
                    .thenComparingDouble(region -> region.second().max()));
            if (regions.isEmpty()) {
                return new Evaluation(false, "no-free-occupancy-region", null, List.of());
            }

            Vec3 nominal = Vec3.atCenterOf(node.pos());
            Vec3 anchor = null;
            double bestDistance = Double.POSITIVE_INFINITY;
            for (OccupancyRegion region : regions) {
                Vec3 candidate = firstFreePoint(region, nominal);
                if (candidate != null && candidate.distanceToSqr(nominal) < bestDistance) {
                    anchor = candidate;
                    bestDistance = candidate.distanceToSqr(nominal);
                }
            }
            return new Evaluation(true, "", anchor, List.copyOf(regions));
        } finally {
            evaluationNanos += System.nanoTime() - start;
        }
    }

    private void collectPatchRegions(SurfacePathNode node,
                                     AttachmentPatch patch,
                                     List<OccupancyRegion> output) {
        Direction.Axis normalAxis = node.side().getAxis();
        List<Direction.Axis> tangential = tangentialAxes(normalAxis);
        Direction.Axis firstAxis = tangential.get(0);
        Direction.Axis secondAxis = tangential.get(1);
        double normal = patch.plane() - step(node.side(), normalAxis) * halfSize(normalAxis);
        Interval firstDomain = contactDomain(patch, firstAxis);
        Interval secondDomain = contactDomain(patch, secondAxis);
        if (firstDomain == null || secondDomain == null) {
            return;
        }

        AABB sweep = sweepBounds(normalAxis, normal, firstAxis, firstDomain, secondAxis, secondDomain);
        List<BlockedRegion> blocked = blockedRegions(
                world.collisionBoxes(sweep), normalAxis, normal, firstAxis, firstDomain, secondAxis, secondDomain
        );
        TreeSet<Double> boundaries = new TreeSet<>();
        boundaries.add(firstDomain.min());
        boundaries.add(firstDomain.max());
        for (BlockedRegion region : blocked) {
            boundaries.add(region.first().min());
            boundaries.add(region.first().max());
        }

        List<Double> ordered = new ArrayList<>(boundaries);
        for (int i = 0; i + 1 < ordered.size(); i++) {
            double left = ordered.get(i);
            double right = ordered.get(i + 1);
            if (right - left <= EPSILON) {
                continue;
            }
            double sample = (left + right) * 0.5D;
            for (Interval free : freeIntervals(secondDomain, blocked, sample)) {
                if (free.length() > EPSILON) {
                    addRegion(output, new OccupancyRegion(
                            normalAxis, normal, firstAxis, new Interval(left, right), secondAxis, free
                    ));
                }
            }
        }
    }

    @Nullable
    private Interval contactDomain(AttachmentPatch patch, Direction.Axis axis) {
        double min = patch.min(axis) - halfSize(axis) + EPSILON;
        double max = patch.max(axis) + halfSize(axis) - EPSILON;
        return max - min <= EPSILON ? null : new Interval(min, max);
    }

    private AABB sweepBounds(Direction.Axis normalAxis,
                             double normal,
                             Direction.Axis firstAxis,
                             Interval first,
                             Direction.Axis secondAxis,
                             Interval second) {
        double[] min = new double[3];
        double[] max = new double[3];
        min[axisIndex(normalAxis)] = normal - halfSize(normalAxis);
        max[axisIndex(normalAxis)] = normal + halfSize(normalAxis);
        min[axisIndex(firstAxis)] = first.min() - halfSize(firstAxis);
        max[axisIndex(firstAxis)] = first.max() + halfSize(firstAxis);
        min[axisIndex(secondAxis)] = second.min() - halfSize(secondAxis);
        max[axisIndex(secondAxis)] = second.max() + halfSize(secondAxis);
        return new AABB(min[0], min[1], min[2], max[0], max[1], max[2]);
    }

    private List<BlockedRegion> blockedRegions(List<AABB> obstacles,
                                               Direction.Axis normalAxis,
                                               double normal,
                                               Direction.Axis firstAxis,
                                               Interval firstDomain,
                                               Direction.Axis secondAxis,
                                               Interval secondDomain) {
        List<BlockedRegion> blocked = new ArrayList<>();
        double bodyMinNormal = normal - halfSize(normalAxis);
        double bodyMaxNormal = normal + halfSize(normalAxis);
        for (AABB obstacle : obstacles) {
            if (SurfaceShapeGeometry.axisMax(obstacle, normalAxis) <= bodyMinNormal + EPSILON
                    || SurfaceShapeGeometry.axisMin(obstacle, normalAxis) >= bodyMaxNormal - EPSILON) {
                continue;
            }
            Interval first = intersect(firstDomain, new Interval(
                    SurfaceShapeGeometry.axisMin(obstacle, firstAxis) - halfSize(firstAxis),
                    SurfaceShapeGeometry.axisMax(obstacle, firstAxis) + halfSize(firstAxis)
            ));
            Interval second = intersect(secondDomain, new Interval(
                    SurfaceShapeGeometry.axisMin(obstacle, secondAxis) - halfSize(secondAxis),
                    SurfaceShapeGeometry.axisMax(obstacle, secondAxis) + halfSize(secondAxis)
            ));
            if (first != null && second != null && first.length() > EPSILON && second.length() > EPSILON) {
                blocked.add(new BlockedRegion(first, second));
            }
        }
        return List.copyOf(blocked);
    }

    private static List<Interval> freeIntervals(Interval domain,
                                                List<BlockedRegion> blocked,
                                                double firstCoordinate) {
        List<Interval> occupied = new ArrayList<>();
        for (BlockedRegion region : blocked) {
            if (region.first().containsInterior(firstCoordinate)) {
                occupied.add(region.second());
            }
        }
        occupied.sort(Comparator.comparingDouble(Interval::min));

        List<Interval> free = new ArrayList<>();
        double cursor = domain.min();
        for (Interval interval : occupied) {
            if (interval.max() <= cursor + EPSILON) {
                continue;
            }
            if (interval.min() > cursor + EPSILON) {
                free.add(new Interval(cursor, Math.min(interval.min(), domain.max())));
            }
            cursor = Math.max(cursor, interval.max());
            if (cursor >= domain.max() - EPSILON) {
                break;
            }
        }
        if (cursor < domain.max() - EPSILON) {
            free.add(new Interval(cursor, domain.max()));
        }
        return List.copyOf(free);
    }

    private static void addRegion(List<OccupancyRegion> regions, OccupancyRegion candidate) {
        for (int i = 0; i < regions.size(); i++) {
            OccupancyRegion existing = regions.get(i);
            if (existing.sameBounds(candidate)) {
                return;
            }
            if (existing.canMerge(candidate)) {
                regions.set(i, existing.merge(candidate));
                return;
            }
        }
        regions.add(candidate);
    }

    private void addFace(List<Neighbor> neighbors,
                         SurfacePathNode current,
                         BlockPos pos,
                         Direction side,
                         String source,
                         @Nullable Observer observer) {
        List<SurfacePathNode> targets = nodesFor(pos, side);
        if (targets.isEmpty()) {
            reject(observer, source, new SurfacePathNode(pos, side), "target-node-unoccupiable");
            return;
        }
        boolean accepted = false;
        for (SurfacePathNode target : targets) {
            accepted |= add(neighbors, current, target, source, observer);
        }
        if (!accepted) {
            reject(observer, source, new SurfacePathNode(pos, side), "configuration-space-portal-closed");
        }
    }

    private boolean add(List<Neighbor> neighbors,
                        SurfacePathNode current,
                        SurfacePathNode target,
                        String source,
                        @Nullable Observer observer) {
        if (portal(current, target) == null) {
            return false;
        }
        for (Neighbor existing : neighbors) {
            if (existing.node().equals(target)) {
                return true;
            }
        }
        float cost = transitionCost(current, target);
        neighbors.add(new Neighbor(target, cost));
        if (observer != null) {
            observer.accepted(source, target, cost);
        }
        return true;
    }

    @Nullable
    private Portal computePortal(SurfacePathNode from, SurfacePathNode to) {
        OccupancyRegion first = region(from);
        OccupancyRegion second = region(to);
        if (first == null || second == null) {
            return null;
        }
        Vec3 point;
        if (first.normalAxis() == second.normalAxis()) {
            if (from.side() != to.side() || Math.abs(first.normal() - second.normal()) > EPSILON) {
                return null;
            }
            Interval firstOverlap = intersect(first.interval(first.firstAxis()), second.interval(first.firstAxis()));
            Interval secondOverlap = intersect(first.interval(first.secondAxis()), second.interval(first.secondAxis()));
            if (firstOverlap == null || secondOverlap == null
                    || (firstOverlap.length() <= EPSILON && secondOverlap.length() <= EPSILON)) {
                return null;
            }
            point = first.point(firstOverlap.midpoint(), secondOverlap.midpoint());
        } else {
            Direction.Axis firstNormal = first.normalAxis();
            Direction.Axis secondNormal = second.normalAxis();
            Direction.Axis freeAxis = freeAxis(firstNormal, secondNormal);
            if (!first.interval(secondNormal).contains(second.normal())
                    || !second.interval(firstNormal).contains(first.normal())) {
                return null;
            }
            Interval overlap = intersect(first.interval(freeAxis), second.interval(freeAxis));
            if (overlap == null || overlap.length() <= EPSILON) {
                return null;
            }
            point = withAxis(Vec3.ZERO, firstNormal, first.normal());
            point = withAxis(point, secondNormal, second.normal());
            point = withAxis(point, freeAxis, overlap.midpoint());
        }

        if (!first.contains(point) || !second.contains(point) || collides(body.aabbAt(point))) {
            return null;
        }
        return new Portal(point, EnumSet.of(from.side(), to.side()));
    }

    @Nullable
    private OccupancyRegion region(SurfacePathNode node) {
        Evaluation face = faceEvaluation(node.pos(), node.side());
        if (!face.occupiable() || node.region() < 0 || node.region() >= face.regions().size()) {
            return null;
        }
        return face.regions().get(node.region());
    }

    @Nullable
    private Vec3 firstFreePoint(OccupancyRegion region, Vec3 reference) {
        for (Vec3 point : region.representativePoints(reference)) {
            if (!collides(body.aabbAt(point))) {
                return point;
            }
        }
        return null;
    }

    private boolean collides(AABB box) {
        return collisionCache.computeIfAbsent(box, world::collides);
    }

    private float transitionCost(SurfacePathNode from, SurfacePathNode to) {
        Portal portal = portal(from, to);
        if (portal == null) {
            return Float.POSITIVE_INFINITY;
        }
        double distance = anchor(from).distanceTo(portal.point())
                + portal.point().distanceTo(anchor(to));
        return (float) Math.max(EPSILON, distance);
    }

    private double halfSize(Direction.Axis axis) {
        return body.sizeOnAxis(axis) * 0.5D;
    }

    @Nullable
    private static Interval intersect(Interval left, Interval right) {
        double min = Math.max(left.min(), right.min());
        double max = Math.min(left.max(), right.max());
        return max + EPSILON < min ? null : new Interval(min, max);
    }

    private static List<Direction.Axis> tangentialAxes(Direction.Axis normalAxis) {
        List<Direction.Axis> axes = new ArrayList<>(2);
        for (Direction.Axis axis : Direction.Axis.values()) {
            if (axis != normalAxis) {
                axes.add(axis);
            }
        }
        return List.copyOf(axes);
    }

    private static Direction.Axis freeAxis(Direction.Axis first, Direction.Axis second) {
        for (Direction.Axis axis : Direction.Axis.values()) {
            if (axis != first && axis != second) {
                return axis;
            }
        }
        throw new IllegalArgumentException("axes must differ");
    }

    private static int axisIndex(Direction.Axis axis) {
        return switch (axis) {
            case X -> 0;
            case Y -> 1;
            case Z -> 2;
        };
    }

    private static double axisValue(Vec3 point, Direction.Axis axis) {
        return switch (axis) {
            case X -> point.x;
            case Y -> point.y;
            case Z -> point.z;
        };
    }

    private static Vec3 withAxis(Vec3 point, Direction.Axis axis, double value) {
        return switch (axis) {
            case X -> new Vec3(value, point.y, point.z);
            case Y -> new Vec3(point.x, value, point.z);
            case Z -> new Vec3(point.x, point.y, value);
        };
    }

    private static int step(Direction direction, Direction.Axis axis) {
        return switch (axis) {
            case X -> direction.getStepX();
            case Y -> direction.getStepY();
            case Z -> direction.getStepZ();
        };
    }

    private static void reject(@Nullable Observer observer,
                               String source,
                               SurfacePathNode target,
                               String reason) {
        if (observer != null) {
            observer.rejected(source, target, reason);
        }
    }

    private static EnumSet<Direction> copyOf(EnumSet<Direction> directions) {
        return directions.isEmpty() ? EnumSet.noneOf(Direction.class) : EnumSet.copyOf(directions);
    }

    record Evaluation(boolean occupiable,
                      String reason,
                      @Nullable Vec3 anchor,
                      List<OccupancyRegion> regions) {
    }

    record Portal(Vec3 point, EnumSet<Direction> allowedSides) {
        Portal {
            allowedSides = copyOf(allowedSides);
        }
    }

    record Timing(long nanos, long checks) {
    }

    interface Observer {
        void accepted(String source, SurfacePathNode target, float cost);

        void rejected(String source, SurfacePathNode target, String reason);
    }

    private record Interval(double min, double max) {
        private double midpoint() {
            return (min + max) * 0.5D;
        }

        private double length() {
            return max - min;
        }

        private boolean contains(double value) {
            return value >= min - EPSILON && value <= max + EPSILON;
        }

        private boolean containsInterior(double value) {
            return value > min + EPSILON && value < max - EPSILON;
        }

        private double clamp(double value) {
            return Math.max(min, Math.min(max, value));
        }

        private double clampInterior(double value, double clearance) {
            if (clearance <= 0.0D || length() <= clearance * 2.0D) {
                return clamp(value);
            }
            return Math.max(min + clearance, Math.min(max - clearance, value));
        }
    }

    private record BlockedRegion(Interval first, Interval second) {
    }

    record OccupancyRegion(Direction.Axis normalAxis,
                           double normal,
                           Direction.Axis firstAxis,
                           Interval first,
                           Direction.Axis secondAxis,
                           Interval second) {

        private Vec3 center() {
            return point(first.midpoint(), second.midpoint());
        }

        private Vec3 closest(Vec3 reference) {
            return point(first.clamp(axisValue(reference, firstAxis)), second.clamp(axisValue(reference, secondAxis)));
        }

        private List<Vec3> representativePoints(Vec3 reference) {
            return List.of(
                    closest(reference),
                    center(),
                    point(first.min(), second.min()),
                    point(first.min(), second.max()),
                    point(first.max(), second.min()),
                    point(first.max(), second.max())
            );
        }

        private Vec3 point(double firstCoordinate, double secondCoordinate) {
            Vec3 point = withAxis(Vec3.ZERO, normalAxis, normal);
            point = withAxis(point, firstAxis, firstCoordinate);
            return withAxis(point, secondAxis, secondCoordinate);
        }

        private Interval interval(Direction.Axis axis) {
            if (axis == firstAxis) {
                return first;
            }
            if (axis == secondAxis) {
                return second;
            }
            return new Interval(normal, normal);
        }

        private boolean contains(Vec3 point) {
            return Math.abs(axisValue(point, normalAxis) - normal) <= EPSILON
                    && first.contains(axisValue(point, firstAxis))
                    && second.contains(axisValue(point, secondAxis));
        }

        private boolean sameBounds(OccupancyRegion other) {
            return normalAxis == other.normalAxis
                    && firstAxis == other.firstAxis
                    && secondAxis == other.secondAxis
                    && Math.abs(normal - other.normal) <= EPSILON
                    && Math.abs(first.min() - other.first.min()) <= EPSILON
                    && Math.abs(first.max() - other.first.max()) <= EPSILON
                    && Math.abs(second.min() - other.second.min()) <= EPSILON
                    && Math.abs(second.max() - other.second.max()) <= EPSILON;
        }

        private boolean canMerge(OccupancyRegion other) {
            return normalAxis == other.normalAxis
                    && firstAxis == other.firstAxis
                    && secondAxis == other.secondAxis
                    && Math.abs(normal - other.normal) <= EPSILON
                    && Math.abs(second.min() - other.second.min()) <= EPSILON
                    && Math.abs(second.max() - other.second.max()) <= EPSILON
                    && (Math.abs(first.max() - other.first.min()) <= EPSILON
                    || Math.abs(other.first.max() - first.min()) <= EPSILON);
        }

        private OccupancyRegion merge(OccupancyRegion other) {
            return new OccupancyRegion(
                    normalAxis,
                    normal,
                    firstAxis,
                    new Interval(Math.min(first.min(), other.first.min()), Math.max(first.max(), other.first.max())),
                    secondAxis,
                    second
            );
        }
    }

    private record PortalKey(SurfacePathNode first, SurfacePathNode second) {
        private static PortalKey of(SurfacePathNode left, SurfacePathNode right) {
            return compareNode(left, right) <= 0 ? new PortalKey(left, right) : new PortalKey(right, left);
        }

        private static int compareNode(SurfacePathNode left, SurfacePathNode right) {
            int compare = Long.compare(left.pos().asLong(), right.pos().asLong());
            if (compare != 0) {
                return compare;
            }
            compare = left.side().compareTo(right.side());
            return compare != 0 ? compare : Integer.compare(left.region(), right.region());
        }
    }
}
