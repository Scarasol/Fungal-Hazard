package com.scarasol.fungalhazard.entity.ai.surface.debug;

import com.scarasol.fungalhazard.entity.ai.surface.LevelSurfaceWorldView;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceAStarPathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathPlanner;
import com.scarasol.fungalhazard.entity.ai.surface.execution.ExecutionAwareSurfacePathPlanner;
import com.scarasol.fungalhazard.entity.ai.surface.execution.LocalTransitionResolver;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceEdgeValidator;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollower;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerConfig;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerResult;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerSnapshot;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathFollowerStatus;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class SurfaceExecutionSimulationManager {

    private static final int PREVIEW_DURATION_TICKS = 60 * 20;
    private static final int TRACE_PREVIEW_DURATION_TICKS = 15 * 20;
    private static final List<RunningSimulation> SIMULATIONS = new ArrayList<>();

    private SurfaceExecutionSimulationManager() {
    }

    public static StartResult start(ServerLevel level,
                                    @Nullable UUID requesterId,
                                    BlockPos rawStart,
                                    BlockPos rawGoal,
                                    double stepDistancePerTick,
                                    SurfaceTraversalBody body) {
        LevelSurfaceWorldView world = new LevelSurfaceWorldView(level);
        BlockPos resolvedStart = SurfacePathPlanner.resolveAnchor(world, rawStart);
        BlockPos resolvedGoal = SurfacePathPlanner.resolveAnchor(world, rawGoal);
        if (resolvedStart == null || resolvedGoal == null) {
            return StartResult.failure("无法解析起点或终点锚点: " + rawStart + " -> " + rawGoal);
        }

        ExecutionAwareSurfacePathPlanner executionAwarePlanner = new ExecutionAwareSurfacePathPlanner(
                world,
                body,
                new LocalTransitionResolver(),
                new SurfaceEdgeValidator()
        );
        List<SurfacePathNode> plannedNodes = executionAwarePlanner.findBetweenAnchors(resolvedStart, resolvedGoal);
        if (plannedNodes == null || plannedNodes.isEmpty()) {
            SurfacePathPlanner.PlannedSurfacePath planned = SurfacePathPlanner.findBestPath(
                    new SurfaceAStarPathFinder(),
                    world,
                    resolvedStart,
                    resolvedGoal
            );
            plannedNodes = planned != null
                    && (body.width() <= 2.0D || executionAwarePlanner.acceptsCandidatePath(planned.nodes()))
                    ? planned.nodes()
                    : null;
        }

        if (plannedNodes == null || plannedNodes.isEmpty()) {
            ExecutionAwareSurfacePathPlanner.PlannerTraceSelection traceSelection =
                    executionAwarePlanner.traceBestBetweenAnchors(resolvedStart, resolvedGoal);
            if (traceSelection != null && !traceSelection.trace().expansions().isEmpty()) {
                SurfacePlannerTracePreviewManager.addPreview(level, requesterId, traceSelection, body, TRACE_PREVIEW_DURATION_TICKS);
                return StartResult.failure(
                        "未找到可执行路径，已绘制 planner trace: "
                                + traceSelection.startSide() + " -> " + traceSelection.goalSide()
                                + " expansions=" + traceSelection.expansionCount()
                                + " closest=" + String.format(Locale.ROOT, "%.2f", traceSelection.closestDistanceToGoal())
                                + " colors=path(gold/orange), fail=magenta(low-clearance), violet(narrow detour), red(capped exit), cyan(false corridor)"
                );
            }
            return StartResult.failure("当前几何下未找到可执行路径: " + resolvedStart + " -> " + resolvedGoal);
        }

        SurfacePathFollower follower = new SurfacePathFollower(
                SurfacePathFollowerConfig.v2Default().withStepDistancePerTick(stepDistancePerTick)
        );
        follower.begin(world, body, plannedNodes);
        SurfacePathFollowerSnapshot snapshot = follower.snapshot();

        ArmorStand marker = EntityType.ARMOR_STAND.create(level);
        if (marker == null) {
            return StartResult.failure("无法创建调试模拟实体");
        }

        configureMarker(marker, snapshot.currentPosition(), body);
        level.addFreshEntity(marker);

        SurfacePathPreviewExecutor.INSTANCE.execute(level, plannedNodes, SurfacePathPreviewStyle.RED, PREVIEW_DURATION_TICKS);
        SIMULATIONS.add(new RunningSimulation(level.dimension(), marker.getUUID(), requesterId, follower));

        return StartResult.success(
                rawStart,
                rawGoal,
                resolvedStart,
                resolvedGoal,
                plannedNodes,
                stepDistancePerTick,
                body
        );
    }

    public static void tick(MinecraftServer server) {
        Iterator<RunningSimulation> iterator = SIMULATIONS.iterator();
        while (iterator.hasNext()) {
            RunningSimulation simulation = iterator.next();
            ServerLevel level = server.getLevel(simulation.dimension());
            if (level == null) {
                iterator.remove();
                continue;
            }

            Entity entity = level.getEntity(simulation.entityId());
            if (!(entity instanceof ArmorStand marker) || !marker.isAlive()) {
                iterator.remove();
                continue;
            }

            simulation.follower().tick();
            SurfacePathFollowerSnapshot snapshot = simulation.follower().snapshot();
            moveMarker(marker, snapshot.currentPosition());
            marker.setCustomName(buildMarkerName(snapshot, simulation.follower().result()));

            SurfacePathFollowerResult result = simulation.follower().result();
            if (result.status() == SurfacePathFollowerStatus.SUCCEEDED || result.status() == SurfacePathFollowerStatus.FAILED) {
                notifyRequester(server, simulation.requesterId(), snapshot, result);
                marker.discard();
                iterator.remove();
            }
        }
    }

    private static void configureMarker(ArmorStand marker, Vec3 position, SurfaceTraversalBody body) {
        moveMarker(marker, position);
        marker.setNoGravity(true);
        marker.setInvulnerable(true);
        marker.setSilent(true);
        marker.setNoBasePlate(true);
        marker.setShowArms(false);
        marker.setGlowingTag(true);
        marker.setCustomNameVisible(true);
        marker.setCustomName(Component.literal("FH Execute [运行中]").withStyle(ChatFormatting.GOLD));
        marker.setItemSlot(
                EquipmentSlot.HEAD,
                new ItemStack(body.width() <= 0.8D ? Blocks.LIGHT_BLUE_CONCRETE : Blocks.REDSTONE_BLOCK)
        );
    }

    private static void moveMarker(ArmorStand marker, Vec3 position) {
        marker.moveTo(position.x, position.y, position.z, marker.getYRot(), marker.getXRot());
    }

    private static Component buildMarkerName(SurfacePathFollowerSnapshot snapshot, SurfacePathFollowerResult result) {
        return switch (result.status()) {
            case RUNNING -> Component.literal(
                    "FH Execute [运行中 e=" + snapshot.edgeIndex() + " wp=" + snapshot.waypointIndex() + "]"
            ).withStyle(ChatFormatting.GOLD);
            case SUCCEEDED -> Component.literal("FH Execute [完成]").withStyle(ChatFormatting.GREEN);
            case FAILED -> Component.literal("FH Execute [失败]").withStyle(ChatFormatting.RED);
            case IDLE -> Component.literal("FH Execute [空闲]").withStyle(ChatFormatting.GRAY);
        };
    }

    private static void notifyRequester(MinecraftServer server,
                                        @Nullable UUID requesterId,
                                        SurfacePathFollowerSnapshot snapshot,
                                        SurfacePathFollowerResult result) {
        Component message = switch (result.status()) {
            case SUCCEEDED -> Component.literal(
                    "执行模拟完成: ticks=" + result.tickCount()
                            + " steps=" + result.stepCount()
                            + " avgStep=" + String.format(Locale.ROOT, "%.3f", result.averageStepLength())
                            + " final=" + formatVec(result.finalPosition())
            ).withStyle(ChatFormatting.GREEN);
            case FAILED -> Component.literal(
                    "执行模拟失败: edge=" + snapshot.edgeIndex()
                            + " waypoint=" + snapshot.waypointIndex()
                            + " final=" + formatVec(result.finalPosition())
                            + " reason=" + (result.message().isBlank() ? "unknown" : result.message())
            ).withStyle(ChatFormatting.RED);
            default -> null;
        };
        if (message == null) {
            return;
        }

        if (requesterId != null) {
            ServerPlayer player = server.getPlayerList().getPlayer(requesterId);
            if (player != null) {
                player.sendSystemMessage(message);
                return;
            }
        }
        server.getPlayerList().broadcastSystemMessage(message, false);
    }

    private static String formatVec(Vec3 position) {
        return String.format(Locale.ROOT, "(%.2f, %.2f, %.2f)", position.x, position.y, position.z);
    }

    public record StartResult(boolean success, String message) {
        public static StartResult failure(String message) {
            return new StartResult(false, message);
        }

        public static StartResult success(BlockPos rawStart,
                                          BlockPos rawGoal,
                                          BlockPos resolvedStart,
                                          BlockPos resolvedGoal,
                                          List<SurfacePathNode> path,
                                          double speed,
                                          SurfaceTraversalBody body) {
            return new StartResult(
                    true,
                    "已启动执行模拟: raw=" + rawStart + " -> " + rawGoal
                            + " resolved=" + resolvedStart + " -> " + resolvedGoal
                            + " nodes=" + path.size()
                            + " speed=" + speed
                            + " box=" + body.width() + "x" + body.height()
            );
        }
    }

    private record RunningSimulation(ResourceKey<Level> dimension,
                                     UUID entityId,
                                     @Nullable UUID requesterId,
                                     SurfacePathFollower follower) {
    }
}
