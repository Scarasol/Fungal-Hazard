package com.scarasol.fungalhazard.entity.ai.surface.reference.nyf;

import com.nyfaria.nyfsspiders.common.entity.movement.AdvancedPathFinder;
import com.nyfaria.nyfsspiders.common.entity.movement.AdvancedWalkNodeProcessor;
import com.nyfaria.nyfsspiders.common.entity.movement.DirectionalPathPoint;
import com.scarasol.fungalhazard.entity.ai.surface.LevelSurfaceWorldView;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathSupport;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class NyfSurfacePathFinder implements SurfacePathFinder {

    private static final int MAX_EXPANSIONS = 4096;
    private static final int REGION_PADDING = 32;

    @Override
    @Nullable
    public List<SurfacePathNode> findPath(SurfaceWorldView world, BlockPos startPos, Direction startSide, BlockPos goalPos, Direction goalSide) {
        if (!(world instanceof LevelSurfaceWorldView levelWorld)) {
            return null;
        }

        if (!SurfacePathSupport.supportsSide(world, startPos, startSide) || !SurfacePathSupport.supportsSide(world, goalPos, goalSide)) {
            return null;
        }

        ServerLevel level = levelWorld.level();
        NyfPathingProbeSpider probe = new NyfPathingProbeSpider(level, startSide);
        probe.setPos(startPos.getX() + 0.5D, startPos.getY(), startPos.getZ() + 0.5D);

        BlockPos min = new BlockPos(
                Math.min(startPos.getX(), goalPos.getX()) - REGION_PADDING,
                Math.min(startPos.getY(), goalPos.getY()) - REGION_PADDING,
                Math.min(startPos.getZ(), goalPos.getZ()) - REGION_PADDING
        );
        BlockPos max = new BlockPos(
                Math.max(startPos.getX(), goalPos.getX()) + REGION_PADDING,
                Math.max(startPos.getY(), goalPos.getY()) + REGION_PADDING,
                Math.max(startPos.getZ(), goalPos.getZ()) + REGION_PADDING
        );

        PathNavigationRegion region = new PathNavigationRegion(level, min, max);
        AdvancedWalkNodeProcessor processor = new AdvancedWalkNodeProcessor();
        processor.setCanPassDoors(true);
        processor.setCheckObstructions(true);
        processor.setStartPathOnGround(false);
        processor.setCanPathWalls(true);
        processor.setCanPathCeiling(true);

        AdvancedPathFinder pathFinder = new AdvancedPathFinder(processor, MAX_EXPANSIONS);
        float maxDistance = manhattan(startPos, goalPos) + 64.0F;
        Path path = pathFinder.findPath(region, probe, Set.of(goalPos), maxDistance, 0, 1.0F);
        if (path == null || path.getNodeCount() == 0) {
            return null;
        }

        List<SurfacePathNode> nodes = convert(path);
        if (nodes.isEmpty()) {
            return null;
        }

        SurfacePathNode first = nodes.get(0);
        SurfacePathNode last = nodes.get(nodes.size() - 1);
        if (!first.equals(new SurfacePathNode(startPos, startSide)) || !last.equals(new SurfacePathNode(goalPos, goalSide))) {
            return null;
        }

        return nodes;
    }

    private static float manhattan(BlockPos startPos, BlockPos goalPos) {
        return Math.abs(startPos.getX() - goalPos.getX())
                + Math.abs(startPos.getY() - goalPos.getY())
                + Math.abs(startPos.getZ() - goalPos.getZ());
    }

    private static List<SurfacePathNode> convert(Path path) {
        List<SurfacePathNode> nodes = new ArrayList<>(path.getNodeCount());
        for (int i = 0; i < path.getNodeCount(); i++) {
            Node node = path.getNode(i);
            Direction side = Direction.DOWN;
            if (node instanceof DirectionalPathPoint directional && directional.getPathSide() != null) {
                side = directional.getPathSide();
            }
            nodes.add(new SurfacePathNode(node.asBlockPos(), side));
        }
        return nodes;
    }

    private static final class NyfPathingProbeSpider extends Spider implements com.nyfaria.nyfsspiders.common.entity.movement.IAdvancedPathFindingEntity {
        private Direction groundSide;

        private NyfPathingProbeSpider(ServerLevel level, Direction groundSide) {
            super(EntityType.SPIDER, level);
            this.groundSide = groundSide;
        }

        @Override
        public Direction getGroundSide() {
            return groundSide;
        }

        @Override
        public void onPathingObstructed(Direction facing) {
        }
    }
}
