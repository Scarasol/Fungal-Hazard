package com.scarasol.fungalhazard.entity.ai.surface.debug;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class SurfacePathPreviewManager {

    private static final CopyOnWriteArrayList<ActivePreview> ACTIVE_PREVIEWS = new CopyOnWriteArrayList<>();

    private SurfacePathPreviewManager() {
    }

    public static void addPreview(ServerLevel level, List<SurfacePathNode> path, SurfacePathPreviewStyle style, int durationTicks) {
        ACTIVE_PREVIEWS.add(new ActivePreview(level.dimension(), List.copyOf(path), style, level.getGameTime() + durationTicks));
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

            renderPreview(level, preview);
        }
    }

    private static void renderPreview(ServerLevel level, ActivePreview preview) {
        DustParticleOptions options = new DustParticleOptions(preview.style().color(), 1.0f);
        List<SurfacePathNode> nodes = preview.path();

        for (int i = 0; i < nodes.size(); i++) {
            SurfacePathNode currentNode = nodes.get(i);
            Vec3 point = toRenderPoint(currentNode);
            spawn(level, options, point);

            if (i + 1 < nodes.size()) {
                SurfacePathNode nextNode = nodes.get(i + 1);
                renderSegment(level, options, currentNode, point, nextNode, toRenderPoint(nextNode), preview.style().lineStep());
            }
        }
    }

    private static void renderSegment(ServerLevel level, DustParticleOptions options, SurfacePathNode fromNode, Vec3 fromPoint, SurfacePathNode toNode, Vec3 toPoint, double step) {
        Vec3 sharedSupportCorner = sharedSupportCorner(fromNode, toNode);
        if (sharedSupportCorner != null) {
            spawnLine(level, options, fromPoint, sharedSupportCorner, step);
            spawn(level, options, sharedSupportCorner);
            spawnLine(level, options, sharedSupportCorner, toPoint, step);
            return;
        }

        spawnLine(level, options, fromPoint, toPoint, step);
    }

    private static Vec3 toRenderPoint(SurfacePathNode node) {
        Vec3 center = Vec3.atCenterOf(node.pos());
        Vec3 offset = new Vec3(node.side().getStepX(), node.side().getStepY(), node.side().getStepZ()).scale(0.35D);
        return center.add(offset);
    }

    private static Vec3 sharedSupportCorner(SurfacePathNode fromNode, SurfacePathNode toNode) {
        if (fromNode.side() == toNode.side()) {
            return null;
        }

        if (fromNode.side().getAxis() == toNode.side().getAxis()) {
            return null;
        }

        if (!fromNode.pos().relative(fromNode.side()).equals(toNode.pos().relative(toNode.side()))) {
            return null;
        }

        Vec3 supportCenter = Vec3.atCenterOf(fromNode.pos().relative(fromNode.side()));
        Vec3 fromFace = new Vec3(fromNode.side().getOpposite().getStepX(), fromNode.side().getOpposite().getStepY(), fromNode.side().getOpposite().getStepZ()).scale(0.501D);
        Vec3 toFace = new Vec3(toNode.side().getOpposite().getStepX(), toNode.side().getOpposite().getStepY(), toNode.side().getOpposite().getStepZ()).scale(0.501D);
        return supportCenter.add(fromFace).add(toFace);
    }

    private static void spawnLine(ServerLevel level, DustParticleOptions options, Vec3 from, Vec3 to, double step) {
        Vec3 delta = to.subtract(from);
        double distance = delta.length();
        if (distance < 1.0E-4D) {
            return;
        }

        Vec3 direction = delta.normalize();
        int samples = Math.max(1, (int) Math.ceil(distance / step));
        for (int i = 1; i < samples; i++) {
            Vec3 point = from.add(direction.scale(i * distance / samples));
            spawn(level, options, point);
        }
    }

    private static void spawn(ServerLevel level, DustParticleOptions options, Vec3 point) {
        for (ServerPlayer player : level.players()) {
            level.sendParticles(player, options, true, point.x, point.y, point.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    private record ActivePreview(ResourceKey<Level> dimension, List<SurfacePathNode> path, SurfacePathPreviewStyle style, long expireTime) {
    }
}
