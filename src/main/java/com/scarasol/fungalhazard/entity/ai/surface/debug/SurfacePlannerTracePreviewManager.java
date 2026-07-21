package com.scarasol.fungalhazard.entity.ai.surface.debug;

import com.scarasol.fungalhazard.entity.ai.surface.LevelSurfaceWorldView;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceShapeGeometry;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.execution.ExecutionAwareSurfacePathPlanner;
import com.scarasol.fungalhazard.entity.ai.surface.execution.LocalTransitionPlan;
import com.scarasol.fungalhazard.entity.ai.surface.execution.LocalTransitionResolver;
import com.scarasol.fungalhazard.entity.ai.surface.execution.LocalWaypoint;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

public final class SurfacePlannerTracePreviewManager {

    private static final int RENDER_INTERVAL_TICKS = 5;
    private static final double LINE_STEP = 0.28D;
    private static final double RENDER_FACE_INSET = 0.002D;
    private static final int MAX_RENDERED_ATTEMPTS = 2;

    private static final Vector3f START_COLOR = new Vector3f(0.95f, 0.95f, 0.95f);
    private static final Vector3f GOAL_COLOR = new Vector3f(0.35f, 1.0f, 0.35f);

    private static final Vector3f[] ATTEMPT_COLORS = new Vector3f[]{
            new Vector3f(1.0f, 0.84f, 0.10f),
            new Vector3f(1.0f, 0.68f, 0.18f)
    };

    private static final Vector3f EDGE_COLLISION_COLOR = new Vector3f(1.0f, 0.45f, 0.0f);
    private static final Vector3f LOW_CLEARANCE_COLOR = new Vector3f(1.0f, 0.0f, 0.85f);
    private static final Vector3f NARROW_DETOUR_COLOR = new Vector3f(0.45f, 0.0f, 1.0f);
    private static final Vector3f CAPPED_EXIT_COLOR = new Vector3f(1.0f, 0.08f, 0.08f);
    private static final Vector3f FALSE_CORRIDOR_COLOR = new Vector3f(0.0f, 1.0f, 1.0f);
    private static final Vector3f SEARCH_EXHAUSTED_COLOR = new Vector3f(1.0f, 1.0f, 1.0f);

    private static final CopyOnWriteArrayList<ActivePreview> ACTIVE_PREVIEWS = new CopyOnWriteArrayList<>();

    private SurfacePlannerTracePreviewManager() {
    }

    public static void addPreview(ServerLevel level,
                                  @Nullable UUID requesterId,
                                  ExecutionAwareSurfacePathPlanner.PlannerTraceSelection traceSelection,
                                  SurfaceTraversalBody body,
                                  int durationTicks) {
        LevelSurfaceWorldView world = new LevelSurfaceWorldView(level);
        LocalTransitionResolver transitionResolver = new LocalTransitionResolver();
        List<AttemptPath> attempts = new ArrayList<>();
        for (ExecutionAwareSurfacePathPlanner.TraceAttempt attempt : traceSelection.trace().attempts()) {
            if (attempt.candidatePath() == null || attempt.candidatePath().isEmpty()) {
                continue;
            }
            if (attempts.size() >= MAX_RENDERED_ATTEMPTS) {
                break;
            }
            List<Vec3> trajectory = buildTrajectory(world, transitionResolver, body, attempt.candidatePath());
            attempts.add(new AttemptPath(
                    attempt.attempt(),
                    trajectory.isEmpty() ? fallbackTrajectory(attempt.candidatePath()) : trajectory,
                    attempt.failureCategory(),
                    attempt.failureNodes(),
                    colorForAttempt(attempt.attempt())
            ));
        }

        ACTIVE_PREVIEWS.add(new ActivePreview(
                level.dimension(),
                requesterId,
                new SurfacePathNode(traceSelection.startPos(), traceSelection.startSide()),
                new SurfacePathNode(traceSelection.goalPos(), traceSelection.goalSide()),
                List.copyOf(attempts),
                level.getGameTime() + durationTicks
        ));
    }

    public static void tick(MinecraftServer server) {
        Iterator<ActivePreview> iterator = ACTIVE_PREVIEWS.iterator();
        while (iterator.hasNext()) {
            ActivePreview preview = iterator.next();
            ServerLevel level = server.getLevel(preview.dimension());
            if (level == null) {
                ACTIVE_PREVIEWS.remove(preview);
                continue;
            }

            long gameTime = level.getGameTime();
            if (preview.expireTime() <= gameTime) {
                ACTIVE_PREVIEWS.remove(preview);
                continue;
            }

            if (gameTime % RENDER_INTERVAL_TICKS != 0L) {
                continue;
            }

            renderPreview(level, preview);
        }
    }

    private static void renderPreview(ServerLevel level, ActivePreview preview) {
        LevelSurfaceWorldView world = new LevelSurfaceWorldView(level);
        for (AttemptPath attempt : preview.attempts()) {
            renderPath(level, preview.requesterId(), attempt.path(), attempt.color());
            Vector3f failureColor = colorForFailure(attempt.failureCategory());
            for (SurfacePathNode node : attempt.failureNodes()) {
                spawn(level, preview.requesterId(), failureColor, 2.1f, toRenderPoint(world, node));
            }
        }

        spawn(level, preview.requesterId(), START_COLOR, 1.4f, toRenderPoint(world, preview.startNode()));
        spawn(level, preview.requesterId(), GOAL_COLOR, 1.4f, toRenderPoint(world, preview.goalNode()));
    }

    private static void renderPath(ServerLevel level,
                                   @Nullable UUID requesterId,
                                   List<Vec3> path,
                                   Vector3f color) {
        DustParticleOptions options = new DustParticleOptions(color, 0.85f);
        for (int i = 0; i < path.size(); i++) {
            Vec3 point = path.get(i);
            send(level, requesterId, options, point);

            if (i + 1 < path.size()) {
                spawnLine(level, requesterId, options, point, path.get(i + 1));
            }
        }
    }

    private static List<Vec3> buildTrajectory(LevelSurfaceWorldView world,
                                              LocalTransitionResolver transitionResolver,
                                              SurfaceTraversalBody body,
                                              List<SurfacePathNode> candidatePath) {
        List<Vec3> points = new ArrayList<>();
        if (candidatePath.isEmpty()) {
            return points;
        }

        for (int i = 0; i < candidatePath.size() - 1; i++) {
            SurfacePathNode from = candidatePath.get(i);
            SurfacePathNode to = candidatePath.get(i + 1);
            LocalTransitionPlan plan = transitionResolver.resolve(world, body, from, to);
            if (plan == null) {
                return List.of();
            }
            addProjectedPoint(world, points, plan.startPoint(), EnumSet.of(from.side()));
            for (LocalWaypoint waypoint : plan.waypoints()) {
                addProjectedPoint(world, points, waypoint.target(), waypoint.allowedSides());
            }
        }

        if (points.isEmpty()) {
            return fallbackTrajectory(candidatePath);
        }
        return List.copyOf(points);
    }

    private static List<Vec3> fallbackTrajectory(List<SurfacePathNode> candidatePath) {
        List<Vec3> points = new ArrayList<>(candidatePath.size());
        for (SurfacePathNode node : candidatePath) {
            points.add(Vec3.atCenterOf(node.pos()));
        }
        return List.copyOf(points);
    }

    private static void addProjectedPoint(LevelSurfaceWorldView world,
                                          List<Vec3> points,
                                          Vec3 point,
                                          EnumSet<Direction> allowedSides) {
        Vec3 projected = projectToAttachment(world, point, allowedSides);
        addPoint(points, projected);
    }

    private static void addPoint(List<Vec3> points, Vec3 point) {
        if (!points.isEmpty() && points.get(points.size() - 1).closerThan(point, 1.0E-4D)) {
            return;
        }
        points.add(point);
    }

    private static Vec3 projectToAttachment(LevelSurfaceWorldView world,
                                            Vec3 point,
                                            EnumSet<Direction> allowedSides) {
        if (allowedSides == null || allowedSides.isEmpty()) {
            return point;
        }

        double x = point.x;
        double y = point.y;
        double z = point.z;
        for (Direction side : allowedSides) {
            SupportFace supportFace = findNearestSupportFace(world, point, side);
            if (supportFace == null) {
                continue;
            }
            double surface = insetSurfaceCoordinate(supportFace.surfaceCoordinate(), side);
            switch (side) {
                case DOWN, UP -> y = surface;
                case NORTH, SOUTH -> z = surface;
                case WEST, EAST -> x = surface;
            }
        }
        return new Vec3(x, y, z);
    }

    @Nullable
    private static SupportFace findNearestSupportFace(LevelSurfaceWorldView world,
                                                      Vec3 point,
                                                      Direction side) {
        BlockPos base = BlockPos.containing(point);
        SupportFace best = null;
        double bestScore = Double.POSITIVE_INFINITY;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos supportPos = base.offset(dx, dy, dz);
                    if (!SurfaceShapeGeometry.supportsAttachmentFace(world, supportPos, side)) {
                        continue;
                    }
                    Vec3 surfacePoint = SurfaceShapeGeometry.attachmentSurfacePoint(world, supportPos, side);
                    double score = surfacePoint.distanceToSqr(point);
                    if (score < bestScore) {
                        bestScore = score;
                        best = new SupportFace(
                                supportPos,
                                SurfaceShapeGeometry.attachmentSurfaceCoordinate(world, supportPos, side)
                        );
                    }
                }
            }
        }
        return best;
    }

    private static double insetSurfaceCoordinate(double surfaceCoordinate, Direction side) {
        return switch (side) {
            case DOWN, NORTH, EAST -> surfaceCoordinate - RENDER_FACE_INSET;
            case UP, SOUTH, WEST -> surfaceCoordinate + RENDER_FACE_INSET;
        };
    }

    private static void spawnLine(ServerLevel level,
                                  @Nullable UUID requesterId,
                                  DustParticleOptions options,
                                  Vec3 from,
                                  Vec3 to) {
        Vec3 delta = to.subtract(from);
        double distance = delta.length();
        if (distance < 1.0E-4D) {
            return;
        }

        Vec3 direction = delta.normalize();
        int samples = Math.max(1, (int) Math.ceil(distance / LINE_STEP));
        for (int i = 1; i < samples; i++) {
            Vec3 point = from.add(direction.scale(i * distance / samples));
            send(level, requesterId, options, point);
        }
    }

    private static void spawn(ServerLevel level,
                              @Nullable UUID requesterId,
                              Vector3f color,
                              float scale,
                              Vec3 point) {
        send(level, requesterId, new DustParticleOptions(color, scale), point);
    }

    private static void send(ServerLevel level,
                             @Nullable UUID requesterId,
                             DustParticleOptions options,
                             Vec3 point) {
        if (requesterId != null) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(requesterId);
            if (player != null && player.level() == level) {
                level.sendParticles(player, options, true, point.x, point.y, point.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
                return;
            }
        }

        for (ServerPlayer player : level.players()) {
            level.sendParticles(player, options, true, point.x, point.y, point.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    private static Vec3 toRenderPoint(LevelSurfaceWorldView world, SurfacePathNode node) {
        BlockPos supportPos = node.pos().relative(node.side());
        Vec3 surfacePoint = SurfaceShapeGeometry.attachmentSurfacePoint(world, supportPos, node.side());
        return switch (node.side()) {
            case DOWN -> new Vec3(surfacePoint.x, insetSurfaceCoordinate(surfacePoint.y, Direction.DOWN), surfacePoint.z);
            case UP -> new Vec3(surfacePoint.x, insetSurfaceCoordinate(surfacePoint.y, Direction.UP), surfacePoint.z);
            case NORTH -> new Vec3(surfacePoint.x, surfacePoint.y, insetSurfaceCoordinate(surfacePoint.z, Direction.NORTH));
            case SOUTH -> new Vec3(surfacePoint.x, surfacePoint.y, insetSurfaceCoordinate(surfacePoint.z, Direction.SOUTH));
            case EAST -> new Vec3(insetSurfaceCoordinate(surfacePoint.x, Direction.EAST), surfacePoint.y, surfacePoint.z);
            case WEST -> new Vec3(insetSurfaceCoordinate(surfacePoint.x, Direction.WEST), surfacePoint.y, surfacePoint.z);
        };
    }

    private static Vector3f colorForAttempt(int attempt) {
        return ATTEMPT_COLORS[Math.floorMod(attempt, ATTEMPT_COLORS.length)];
    }

    private static Vector3f colorForFailure(@Nullable ExecutionAwareSurfacePathPlanner.CandidateFailureCategory category) {
        if (category == null) {
            return SEARCH_EXHAUSTED_COLOR;
        }
        return switch (category) {
            case EDGE_COLLISION -> EDGE_COLLISION_COLOR;
            case LOW_CLEARANCE -> LOW_CLEARANCE_COLOR;
            case NARROW_DETOUR -> NARROW_DETOUR_COLOR;
            case CAPPED_EXIT -> CAPPED_EXIT_COLOR;
            case FALSE_CORRIDOR -> FALSE_CORRIDOR_COLOR;
            case SEARCH_EXHAUSTED -> SEARCH_EXHAUSTED_COLOR;
        };
    }

    private record ActivePreview(ResourceKey<Level> dimension,
                                 @Nullable UUID requesterId,
                                 SurfacePathNode startNode,
                                 SurfacePathNode goalNode,
                                 List<AttemptPath> attempts,
                                 long expireTime) {
    }

    private record AttemptPath(int attempt,
                               List<Vec3> path,
                               @Nullable ExecutionAwareSurfacePathPlanner.CandidateFailureCategory failureCategory,
                               List<SurfacePathNode> failureNodes,
                               Vector3f color) {
    }

    private record SupportFace(BlockPos supportPos, double surfaceCoordinate) {
    }
}
