package com.scarasol.fungalhazard.gametest;

import com.scarasol.fungalhazard.entity.ai.surface.LevelSurfaceWorldView;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceShapeGeometry;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceShapeGeometry.AttachmentPatch;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePlannerDiagnostics;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * GameTest-only observer that explains planner occupancy rejections without
 * changing planner behavior or exposing test hooks from production classes.
 */
final class SurfacePlannerOccupancyGameTestProbe {

    private static final double EPSILON = SurfaceShapeGeometry.INTERSECTION_EPSILON;
    private static final int NODE_DETAIL_LIMIT = 128;
    private static final int CORRIDOR_DETAIL_LIMIT = 64;

    private SurfacePlannerOccupancyGameTestProbe() {
    }

    static Map<String, Object> inspectTrace(LevelSurfaceWorldView world,
                                            SurfaceTraversalBody body,
                                            SurfacePlannerDiagnostics.PlannerTraceSelection selection) {
        Map<SurfacePathNode, RejectedNode> rejectedNodes = new LinkedHashMap<>();
        List<RejectedCorridor> rejectedCorridors = new ArrayList<>();
        Map<String, Integer> reasonCounts = new LinkedHashMap<>();
        Map<String, Integer> sourceCounts = new LinkedHashMap<>();
        int occurrence = 0;

        for (SurfacePlannerDiagnostics.TraceExpansion expansion : selection.trace().expansions()) {
            for (SurfacePlannerDiagnostics.TraceRejectedNeighbor rejected : expansion.rejectedNeighbors()) {
                reasonCounts.merge(rejected.reason(), 1, Integer::sum);
                sourceCounts.merge(rejected.source(), 1, Integer::sum);
                RejectedNode node = rejectedNodes.get(rejected.node());
                if (node == null) {
                    node = new RejectedNode(rejected.node(), occurrence);
                    rejectedNodes.put(rejected.node(), node);
                }
                node.record(expansion.node(), rejected.source(), rejected.reason());
                if (rejected.reason().equals("same-surface-corridor-closed")) {
                    rejectedCorridors.add(new RejectedCorridor(
                            expansion.node(), rejected.node(), rejected.source(), occurrence
                    ));
                }
                occurrence++;
            }
        }

        List<RejectedNode> orderedNodes = new ArrayList<>(rejectedNodes.values());
        orderedNodes.sort(Comparator
                .comparingInt((RejectedNode rejected) -> manhattan(rejected.node().pos(), selection.goalPos()))
                .thenComparingInt(RejectedNode::firstOccurrence));

        Map<SurfacePathNode, NodeProbe> cache = new HashMap<>();
        int nodeCount = Math.min(NODE_DETAIL_LIMIT, orderedNodes.size());
        List<Map<String, Object>> nodeDetails = new ArrayList<>(nodeCount);
        for (int i = 0; i < nodeCount; i++) {
            RejectedNode rejected = orderedNodes.get(i);
            NodeProbe probe = probeNode(world, body, rejected.node(), cache);
            Map<String, Object> detail = new LinkedHashMap<>(probe.payload());
            detail.put("rejectionCount", rejected.count());
            detail.put("rejectionSources", List.copyOf(rejected.sources()));
            detail.put("rejectionReasons", List.copyOf(rejected.reasons()));
            detail.put("expandedFrom", rejected.fromNodes().stream().map(SurfacePlannerOccupancyGameTestProbe::nodeSignature).toList());
            nodeDetails.add(detail);
        }

        rejectedCorridors.sort(Comparator
                .comparingInt((RejectedCorridor rejected) -> manhattan(rejected.to().pos(), selection.goalPos()))
                .thenComparingInt(RejectedCorridor::occurrence));
        int corridorCount = Math.min(CORRIDOR_DETAIL_LIMIT, rejectedCorridors.size());
        List<Map<String, Object>> corridorDetails = new ArrayList<>(corridorCount);
        for (int i = 0; i < corridorCount; i++) {
            RejectedCorridor rejected = rejectedCorridors.get(i);
            corridorDetails.add(probeCorridor(world, body, rejected.from(), rejected.to(), cache));
        }

        Map<String, Object> payload = basePayload(body);
        payload.put("start", probeNode(world, body,
                new SurfacePathNode(selection.startPos(), selection.startSide()), cache).payload());
        payload.put("goal", probeNode(world, body,
                new SurfacePathNode(selection.goalPos(), selection.goalSide()), cache).payload());
        payload.put("rejectionOccurrenceCount", occurrence);
        payload.put("uniqueRejectedNodeCount", orderedNodes.size());
        payload.put("nodeDetailLimit", NODE_DETAIL_LIMIT);
        payload.put("nodeDetailsTruncated", orderedNodes.size() > nodeCount);
        payload.put("reasonCounts", reasonCounts);
        payload.put("sourceCounts", sourceCounts);
        payload.put("nodes", nodeDetails);
        payload.put("corridorRejectionCount", rejectedCorridors.size());
        payload.put("corridorDetailLimit", CORRIDOR_DETAIL_LIMIT);
        payload.put("corridorDetailsTruncated", rejectedCorridors.size() > corridorCount);
        payload.put("corridors", corridorDetails);
        return payload;
    }

    static Map<String, Object> inspectEndpoints(LevelSurfaceWorldView world,
                                                SurfaceTraversalBody body,
                                                BlockPos startPos,
                                                BlockPos goalPos) {
        Map<SurfacePathNode, NodeProbe> cache = new HashMap<>();
        Map<String, Object> payload = basePayload(body);
        payload.put("start", inspectAllSides(world, body, startPos, cache));
        payload.put("goal", inspectAllSides(world, body, goalPos, cache));
        return payload;
    }

    private static Map<String, Object> basePayload(SurfaceTraversalBody body) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("diagnosticScope", "GAME_TEST_OBSERVER");
        payload.put("drivesPlanner", false);
        payload.put("geometrySource", "minecraft-voxel-shapes-and-noCollision");
        payload.put("body", Map.of(
                "width", body.width(),
                "height", body.height(),
                "halfX", body.sizeOnAxis(Direction.Axis.X) * 0.5D,
                "halfY", body.sizeOnAxis(Direction.Axis.Y) * 0.5D,
                "halfZ", body.sizeOnAxis(Direction.Axis.Z) * 0.5D
        ));
        return payload;
    }

    private static List<Map<String, Object>> inspectAllSides(LevelSurfaceWorldView world,
                                                              SurfaceTraversalBody body,
                                                              BlockPos pos,
                                                              Map<SurfacePathNode, NodeProbe> cache) {
        List<Map<String, Object>> sides = new ArrayList<>();
        for (Direction side : Direction.values()) {
            sides.add(probeNode(world, body, new SurfacePathNode(pos, side), cache).payload());
        }
        return List.copyOf(sides);
    }

    private static NodeProbe probeNode(LevelSurfaceWorldView world,
                                       SurfaceTraversalBody body,
                                       SurfacePathNode node,
                                       Map<SurfacePathNode, NodeProbe> cache) {
        NodeProbe cached = cache.get(node);
        if (cached != null) {
            return cached;
        }

        BlockPos supportPos = node.pos().relative(node.side());
        List<AttachmentPatch> patches = SurfaceShapeGeometry.attachmentPatches(world, supportPos, node.side());
        List<Map<String, Object>> patchPayloads = new ArrayList<>();
        List<Region> regions = new ArrayList<>();
        int representativeCount = 0;
        int freeRepresentativeCount = 0;

        for (int patchIndex = 0; patchIndex < patches.size(); patchIndex++) {
            PatchProbe patchProbe = probePatch(world, body, node, patches.get(patchIndex), patchIndex);
            patchPayloads.add(patchProbe.payload());
            regions.addAll(patchProbe.regions());
            representativeCount += patchProbe.representativeCount();
            freeRepresentativeCount += patchProbe.freeRepresentativeCount();
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("node", nodeSignature(node));
        payload.put("nodePos", blockPos(node.pos()));
        payload.put("side", node.side().getName());
        payload.put("supportPos", blockPos(supportPos));
        payload.put("supportState", world.level().getBlockState(supportPos).toString());
        payload.put("patchCount", patches.size());
        payload.put("computedRegionCount", regions.size());
        payload.put("representativeCount", representativeCount);
        payload.put("mcFreeRepresentativeCount", freeRepresentativeCount);
        payload.put("cellCenter", vec(Vec3.atCenterOf(node.pos())));
        payload.put("cellCenterBody", box(body.aabbAt(Vec3.atCenterOf(node.pos()))));
        payload.put("cellCenterCollides", world.collides(body.aabbAt(Vec3.atCenterOf(node.pos()))));
        payload.put("conclusion", nodeConclusion(patches, regions, freeRepresentativeCount));
        payload.put("patches", patchPayloads);

        NodeProbe result = new NodeProbe(payload, List.copyOf(regions));
        cache.put(node, result);
        return result;
    }

    private static PatchProbe probePatch(LevelSurfaceWorldView world,
                                         SurfaceTraversalBody body,
                                         SurfacePathNode node,
                                         AttachmentPatch patch,
                                         int patchIndex) {
        Direction.Axis normalAxis = node.side().getAxis();
        List<Direction.Axis> tangentialAxes = tangentialAxes(normalAxis);
        Direction.Axis firstAxis = tangentialAxes.get(0);
        Direction.Axis secondAxis = tangentialAxes.get(1);
        double normal = patch.plane() - directionStep(node.side(), normalAxis) * halfSize(body, normalAxis);
        Interval firstDomain = contactDomain(body, patch, firstAxis);
        Interval secondDomain = contactDomain(body, patch, secondAxis);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("patchIndex", patchIndex);
        payload.put("plane", patch.plane());
        payload.put("faceBounds", box(patch.faceBounds()));
        payload.put("normalAxis", normalAxis.getName());
        payload.put("normalCenter", normal);
        payload.put("firstAxis", firstAxis.getName());
        payload.put("secondAxis", secondAxis.getName());
        payload.put("firstContactDomain", interval(firstDomain));
        payload.put("secondContactDomain", interval(secondDomain));

        if (firstDomain == null || secondDomain == null) {
            payload.put("conclusion", "empty-contact-domain");
            payload.put("obstacles", List.of());
            payload.put("freeRegions", List.of());
            return new PatchProbe(payload, List.of(), 0, 0);
        }

        AABB sweep = sweepBounds(body, normalAxis, normal, firstAxis, firstDomain, secondAxis, secondDomain);
        List<Obstacle> obstacles = collectObstacles(world, sweep);
        List<BlockedRegion> blocked = new ArrayList<>();
        List<Map<String, Object>> obstaclePayloads = new ArrayList<>();
        double bodyMinNormal = normal - halfSize(body, normalAxis);
        double bodyMaxNormal = normal + halfSize(body, normalAxis);

        for (Obstacle obstacle : obstacles) {
            AABB obstacleBox = obstacle.box();
            boolean overlapsNormalBand = SurfaceShapeGeometry.axisMax(obstacleBox, normalAxis) > bodyMinNormal + EPSILON
                    && SurfaceShapeGeometry.axisMin(obstacleBox, normalAxis) < bodyMaxNormal - EPSILON;
            Interval firstForbidden = null;
            Interval secondForbidden = null;
            if (overlapsNormalBand) {
                firstForbidden = intersect(firstDomain, new Interval(
                        SurfaceShapeGeometry.axisMin(obstacleBox, firstAxis) - halfSize(body, firstAxis),
                        SurfaceShapeGeometry.axisMax(obstacleBox, firstAxis) + halfSize(body, firstAxis)
                ));
                secondForbidden = intersect(secondDomain, new Interval(
                        SurfaceShapeGeometry.axisMin(obstacleBox, secondAxis) - halfSize(body, secondAxis),
                        SurfaceShapeGeometry.axisMax(obstacleBox, secondAxis) + halfSize(body, secondAxis)
                ));
                if (hasInterior(firstForbidden) && hasInterior(secondForbidden)) {
                    blocked.add(new BlockedRegion(firstForbidden, secondForbidden));
                }
            }

            Map<String, Object> obstaclePayload = new LinkedHashMap<>();
            obstaclePayload.put("blockPos", blockPos(obstacle.pos()));
            obstaclePayload.put("blockState", obstacle.state());
            obstaclePayload.put("rawAabb", box(obstacleBox));
            obstaclePayload.put("overlapsBodyNormalBand", overlapsNormalBand);
            obstaclePayload.put("firstForbidden", interval(firstForbidden));
            obstaclePayload.put("secondForbidden", interval(secondForbidden));
            obstaclePayloads.add(obstaclePayload);
        }

        List<Region> regions = deriveRegions(
                patchIndex, normalAxis, normal, firstAxis, firstDomain, secondAxis, secondDomain, blocked
        );
        List<Map<String, Object>> regionPayloads = new ArrayList<>();
        int representativeCount = 0;
        int freeRepresentativeCount = 0;
        Vec3 reference = Vec3.atCenterOf(node.pos());
        for (Region region : regions) {
            List<Vec3> representatives = representativePoints(region, reference);
            List<Map<String, Object>> representativePayloads = new ArrayList<>();
            for (Vec3 point : representatives) {
                AABB bodyBox = body.aabbAt(point);
                boolean collides = world.collides(bodyBox);
                representativeCount++;
                if (!collides) {
                    freeRepresentativeCount++;
                }
                representativePayloads.add(Map.of(
                        "point", vec(point),
                        "bodyAabb", box(bodyBox),
                        "mcCollides", collides
                ));
            }
            Map<String, Object> regionPayload = new LinkedHashMap<>();
            regionPayload.put("first", interval(region.first()));
            regionPayload.put("second", interval(region.second()));
            regionPayload.put("representatives", representativePayloads);
            regionPayloads.add(regionPayload);
        }

        payload.put("sweepAabb", box(sweep));
        payload.put("bodyNormalBand", List.of(bodyMinNormal, bodyMaxNormal));
        payload.put("obstacleCount", obstacles.size());
        payload.put("blockedRegionCount", blocked.size());
        payload.put("obstacles", obstaclePayloads);
        payload.put("freeRegionCount", regions.size());
        payload.put("freeRegions", regionPayloads);
        payload.put("representativeCount", representativeCount);
        payload.put("mcFreeRepresentativeCount", freeRepresentativeCount);
        payload.put("conclusion", regions.isEmpty()
                ? "analytical-free-region-empty"
                : freeRepresentativeCount == 0 ? "all-representatives-collide" : "mc-free-representative-found");
        return new PatchProbe(payload, List.copyOf(regions), representativeCount, freeRepresentativeCount);
    }

    private static Map<String, Object> probeCorridor(LevelSurfaceWorldView world,
                                                     SurfaceTraversalBody body,
                                                     SurfacePathNode from,
                                                     SurfacePathNode to,
                                                     Map<SurfacePathNode, NodeProbe> cache) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("from", nodeSignature(from));
        payload.put("to", nodeSignature(to));
        int dx = to.pos().getX() - from.pos().getX();
        int dy = to.pos().getY() - from.pos().getY();
        int dz = to.pos().getZ() - from.pos().getZ();
        if (from.side() != to.side() || Math.abs(dx) + Math.abs(dy) + Math.abs(dz) != 1) {
            payload.put("conclusion", "portal-check-not-applicable");
            return payload;
        }

        Direction.Axis moveAxis = dx != 0 ? Direction.Axis.X : dy != 0 ? Direction.Axis.Y : Direction.Axis.Z;
        Direction.Axis freeAxis = freeAxis(from.side().getAxis(), moveAxis);
        double boundary = switch (moveAxis) {
            case X -> dx > 0 ? from.pos().getX() + 1.0D : from.pos().getX();
            case Y -> dy > 0 ? from.pos().getY() + 1.0D : from.pos().getY();
            case Z -> dz > 0 ? from.pos().getZ() + 1.0D : from.pos().getZ();
        };
        NodeProbe fromProbe = probeNode(world, body, from, cache);
        NodeProbe toProbe = probeNode(world, body, to, cache);
        boolean comparablePlane = false;
        boolean offsetPlane = false;
        boolean mcPortalFound = false;
        List<Map<String, Object>> comparisons = new ArrayList<>();

        for (Region fromRegion : fromProbe.regions()) {
            for (Region toRegion : toProbe.regions()) {
                Map<String, Object> comparison = new LinkedHashMap<>();
                comparison.put("fromPatch", fromRegion.patchIndex());
                comparison.put("toPatch", toRegion.patchIndex());
                comparison.put("fromNormal", fromRegion.normal());
                comparison.put("toNormal", toRegion.normal());
                if (Math.abs(fromRegion.normal() - toRegion.normal()) > EPSILON) {
                    offsetPlane = true;
                    comparison.put("result", "offset-plane");
                    comparisons.add(comparison);
                    continue;
                }

                comparablePlane = true;
                Interval fromMove = fromRegion.interval(moveAxis);
                Interval toMove = toRegion.interval(moveAxis);
                comparison.put("fromMoveDomain", interval(fromMove));
                comparison.put("toMoveDomain", interval(toMove));
                if (!fromMove.contains(boundary) || !toMove.contains(boundary)) {
                    comparison.put("result", "boundary-not-contained");
                    comparisons.add(comparison);
                    continue;
                }

                Interval shared = intersect(fromRegion.interval(freeAxis), toRegion.interval(freeAxis));
                comparison.put("sharedFreeDomain", interval(shared));
                if (!hasInterior(shared)) {
                    comparison.put("result", "no-shared-free-width");
                    comparisons.add(comparison);
                    continue;
                }

                Vec3 point = fromRegion.center();
                point = withAxis(point, moveAxis, boundary);
                point = withAxis(point, freeAxis, shared.midpoint());
                boolean collides = world.collides(body.aabbAt(point));
                comparison.put("portalPoint", vec(point));
                comparison.put("portalBodyAabb", box(body.aabbAt(point)));
                comparison.put("mcCollides", collides);
                comparison.put("result", collides ? "portal-point-collides" : "mc-free-portal");
                comparisons.add(comparison);
                if (!collides) {
                    mcPortalFound = true;
                }
            }
        }

        payload.put("moveAxis", moveAxis.getName());
        payload.put("freeAxis", freeAxis.getName());
        payload.put("boundary", boundary);
        payload.put("comparablePlane", comparablePlane);
        payload.put("offsetPlane", offsetPlane);
        payload.put("mcPortalFound", mcPortalFound);
        payload.put("plannerFormulaAllows", mcPortalFound || !comparablePlane || offsetPlane);
        payload.put("comparisons", comparisons);
        return payload;
    }

    private static List<Region> deriveRegions(int patchIndex,
                                              Direction.Axis normalAxis,
                                              double normal,
                                              Direction.Axis firstAxis,
                                              Interval firstDomain,
                                              Direction.Axis secondAxis,
                                              Interval secondDomain,
                                              List<BlockedRegion> blocked) {
        TreeSet<Double> boundaries = new TreeSet<>();
        boundaries.add(firstDomain.min());
        boundaries.add(firstDomain.max());
        for (BlockedRegion region : blocked) {
            boundaries.add(region.first().min());
            boundaries.add(region.first().max());
        }

        List<Double> ordered = new ArrayList<>(boundaries);
        List<Region> regions = new ArrayList<>();
        for (int i = 0; i + 1 < ordered.size(); i++) {
            double left = ordered.get(i);
            double right = ordered.get(i + 1);
            if (right - left <= EPSILON) {
                continue;
            }
            double sample = (left + right) * 0.5D;
            for (Interval free : freeIntervals(secondDomain, blocked, sample)) {
                if (hasInterior(free)) {
                    regions.add(new Region(
                            patchIndex, normalAxis, normal, firstAxis, new Interval(left, right), secondAxis, free
                    ));
                }
            }
        }
        return List.copyOf(regions);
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

    private static List<Vec3> representativePoints(Region region, Vec3 reference) {
        List<Vec3> points = new ArrayList<>();
        addDistinct(points, region.point(
                region.first().clamp(axisValue(reference, region.firstAxis())),
                region.second().clamp(axisValue(reference, region.secondAxis()))
        ));
        addDistinct(points, region.center());
        addDistinct(points, region.point(region.first().min(), region.second().min()));
        addDistinct(points, region.point(region.first().min(), region.second().max()));
        addDistinct(points, region.point(region.first().max(), region.second().min()));
        addDistinct(points, region.point(region.first().max(), region.second().max()));
        return List.copyOf(points);
    }

    private static List<Obstacle> collectObstacles(LevelSurfaceWorldView world, AABB sweep) {
        int minX = (int) Math.floor(sweep.minX + EPSILON) - 1;
        int minY = (int) Math.floor(sweep.minY + EPSILON) - 1;
        int minZ = (int) Math.floor(sweep.minZ + EPSILON) - 1;
        int maxX = (int) Math.ceil(sweep.maxX - EPSILON);
        int maxY = (int) Math.ceil(sweep.maxY - EPSILON);
        int maxZ = (int) Math.ceil(sweep.maxZ - EPSILON);
        List<Obstacle> obstacles = new ArrayList<>();

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    String state = world.level().getBlockState(pos).toString();
                    for (AABB local : world.collisionShape(pos).toAabbs()) {
                        AABB translated = local.move(x, y, z);
                        if (intersects(sweep, translated)) {
                            obstacles.add(new Obstacle(pos, state, translated));
                        }
                    }
                }
            }
        }
        return List.copyOf(obstacles);
    }

    private static AABB sweepBounds(SurfaceTraversalBody body,
                                    Direction.Axis normalAxis,
                                    double normal,
                                    Direction.Axis firstAxis,
                                    Interval first,
                                    Direction.Axis secondAxis,
                                    Interval second) {
        double[] min = new double[3];
        double[] max = new double[3];
        min[axisIndex(normalAxis)] = normal - halfSize(body, normalAxis);
        max[axisIndex(normalAxis)] = normal + halfSize(body, normalAxis);
        min[axisIndex(firstAxis)] = first.min() - halfSize(body, firstAxis);
        max[axisIndex(firstAxis)] = first.max() + halfSize(body, firstAxis);
        min[axisIndex(secondAxis)] = second.min() - halfSize(body, secondAxis);
        max[axisIndex(secondAxis)] = second.max() + halfSize(body, secondAxis);
        return new AABB(min[0], min[1], min[2], max[0], max[1], max[2]);
    }

    private static Interval contactDomain(SurfaceTraversalBody body,
                                          AttachmentPatch patch,
                                          Direction.Axis axis) {
        double min = patch.min(axis) - halfSize(body, axis) + EPSILON;
        double max = patch.max(axis) + halfSize(body, axis) - EPSILON;
        return max - min <= EPSILON ? null : new Interval(min, max);
    }

    private static String nodeConclusion(List<AttachmentPatch> patches,
                                         List<Region> regions,
                                         int freeRepresentativeCount) {
        if (patches.isEmpty()) {
            return "missing-attachment-face";
        }
        if (regions.isEmpty()) {
            return "no-analytical-free-region";
        }
        return freeRepresentativeCount == 0 ? "all-representatives-collide" : "mc-free-representative-found";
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

    private static double halfSize(SurfaceTraversalBody body, Direction.Axis axis) {
        return body.sizeOnAxis(axis) * 0.5D;
    }

    private static int directionStep(Direction direction, Direction.Axis axis) {
        return switch (axis) {
            case X -> direction.getStepX();
            case Y -> direction.getStepY();
            case Z -> direction.getStepZ();
        };
    }

    private static int blockCoordinate(BlockPos pos, Direction.Axis axis) {
        return switch (axis) {
            case X -> pos.getX();
            case Y -> pos.getY();
            case Z -> pos.getZ();
        };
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

    private static Interval intersect(Interval left, Interval right) {
        double min = Math.max(left.min(), right.min());
        double max = Math.min(left.max(), right.max());
        return max + EPSILON < min ? null : new Interval(min, max);
    }

    private static boolean hasInterior(Interval interval) {
        return interval != null && interval.max() - interval.min() > EPSILON;
    }

    private static boolean intersects(AABB left, AABB right) {
        return left.maxX > right.minX + EPSILON
                && left.minX < right.maxX - EPSILON
                && left.maxY > right.minY + EPSILON
                && left.minY < right.maxY - EPSILON
                && left.maxZ > right.minZ + EPSILON
                && left.minZ < right.maxZ - EPSILON;
    }

    private static void addDistinct(List<Vec3> points, Vec3 candidate) {
        for (Vec3 existing : points) {
            if (existing.distanceToSqr(candidate) <= EPSILON * EPSILON) {
                return;
            }
        }
        points.add(candidate);
    }

    private static int manhattan(BlockPos left, BlockPos right) {
        return Math.abs(left.getX() - right.getX())
                + Math.abs(left.getY() - right.getY())
                + Math.abs(left.getZ() - right.getZ());
    }

    private static String nodeSignature(SurfacePathNode node) {
        return "(" + node.pos().getX() + "," + node.pos().getY() + "," + node.pos().getZ() + "):"
                + node.side().getName() + "#" + node.region();
    }

    private static List<Integer> blockPos(BlockPos pos) {
        return List.of(pos.getX(), pos.getY(), pos.getZ());
    }

    private static List<Double> vec(Vec3 point) {
        return List.of(point.x, point.y, point.z);
    }

    private static List<Double> box(AABB box) {
        return List.of(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
    }

    private static Object interval(Interval interval) {
        return interval == null ? null : List.of(interval.min(), interval.max());
    }

    private static final class RejectedNode {
        private final SurfacePathNode node;
        private final int firstOccurrence;
        private final Set<String> sources = new LinkedHashSet<>();
        private final Set<String> reasons = new LinkedHashSet<>();
        private final Set<SurfacePathNode> fromNodes = new LinkedHashSet<>();
        private int count;

        private RejectedNode(SurfacePathNode node, int firstOccurrence) {
            this.node = node;
            this.firstOccurrence = firstOccurrence;
        }

        private void record(SurfacePathNode from, String source, String reason) {
            count++;
            sources.add(source);
            reasons.add(reason);
            fromNodes.add(from);
        }

        private SurfacePathNode node() {
            return node;
        }

        private int firstOccurrence() {
            return firstOccurrence;
        }

        private Set<String> sources() {
            return sources;
        }

        private Set<String> reasons() {
            return reasons;
        }

        private Set<SurfacePathNode> fromNodes() {
            return fromNodes;
        }

        private int count() {
            return count;
        }
    }

    private record RejectedCorridor(SurfacePathNode from,
                                    SurfacePathNode to,
                                    String source,
                                    int occurrence) {
    }

    private record NodeProbe(Map<String, Object> payload, List<Region> regions) {
    }

    private record PatchProbe(Map<String, Object> payload,
                              List<Region> regions,
                              int representativeCount,
                              int freeRepresentativeCount) {
    }

    private record Obstacle(BlockPos pos, String state, AABB box) {
    }

    private record BlockedRegion(Interval first, Interval second) {
    }

    private record Interval(double min, double max) {
        private boolean contains(double value) {
            return value >= min - EPSILON && value <= max + EPSILON;
        }

        private boolean containsInterior(double value) {
            return value > min + EPSILON && value < max - EPSILON;
        }

        private double midpoint() {
            return (min + max) * 0.5D;
        }

        private double clamp(double value) {
            return Math.max(min, Math.min(max, value));
        }
    }

    private record Region(int patchIndex,
                          Direction.Axis normalAxis,
                          double normal,
                          Direction.Axis firstAxis,
                          Interval first,
                          Direction.Axis secondAxis,
                          Interval second) {
        private Vec3 center() {
            return point(first.midpoint(), second.midpoint());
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
    }
}
