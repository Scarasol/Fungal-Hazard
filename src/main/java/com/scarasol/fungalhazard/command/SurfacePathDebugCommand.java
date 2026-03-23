package com.scarasol.fungalhazard.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.scarasol.fungalhazard.entity.ai.surface.LevelSurfaceWorldView;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceAStarPathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathPlanner;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathSupport;
import com.scarasol.fungalhazard.entity.ai.surface.reference.nyf.NyfSurfacePathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.debug.SurfacePathPreviewExecutor;
import com.scarasol.fungalhazard.entity.ai.surface.debug.SurfacePathPreviewStyle;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

import java.util.EnumSet;
import java.util.List;

public final class SurfacePathDebugCommand {

    private static final int PREVIEW_DURATION_TICKS = 120 * 20;

    private SurfacePathDebugCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("fh")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("path_test")
                        .then(Commands.argument("pos1", BlockPosArgument.blockPos())
                                .then(Commands.argument("pos2", BlockPosArgument.blockPos())
                                        .executes(context -> execute(
                                                context.getSource(),
                                                BlockPosArgument.getLoadedBlockPos(context, "pos1"),
                                                BlockPosArgument.getLoadedBlockPos(context, "pos2")
                                        ))))));
    }

    private static int execute(CommandSourceStack source, BlockPos from, BlockPos to) {
        ServerLevel level = source.getLevel();
        LevelSurfaceWorldView world = new LevelSurfaceWorldView(level);

        BlockPos resolvedFrom = SurfacePathPlanner.resolveAnchor(world, from);
        BlockPos resolvedTo = SurfacePathPlanner.resolveAnchor(world, to);

        if (resolvedFrom == null || resolvedTo == null) {
            source.sendFailure(Component.literal(buildResolveFailureMessage(world, from, to, resolvedFrom, resolvedTo)));
            return 0;
        }

        SurfacePathPlanner.PlannedSurfacePath candidate = SurfacePathPlanner.findBestPath(new SurfaceAStarPathFinder(), world, resolvedFrom, resolvedTo);
        SurfacePathPlanner.PlannedSurfacePath reference = SurfacePathPlanner.findBestPath(new NyfSurfacePathFinder(), world, resolvedFrom, resolvedTo);

        if (candidate == null && reference == null) {
            source.sendFailure(Component.literal(buildFailureMessage(world, resolvedFrom, resolvedTo)));
            return 0;
        }

        if (candidate != null) {
            SurfacePathPreviewExecutor.INSTANCE.execute(level, candidate.nodes(), SurfacePathPreviewStyle.RED, PREVIEW_DURATION_TICKS);
        }

        if (reference != null) {
            SurfacePathPreviewExecutor.INSTANCE.execute(level, reference.nodes(), SurfacePathPreviewStyle.BLUE, PREVIEW_DURATION_TICKS);
        }

        source.sendSuccess(() -> Component.literal(buildMessage(from, to, resolvedFrom, resolvedTo, candidate, reference)), false);
        return 1;
    }

    private static String buildResolveFailureMessage(LevelSurfaceWorldView world, BlockPos rawFrom, BlockPos rawTo, BlockPos resolvedFrom, BlockPos resolvedTo) {
        return "Unable to resolve one or both points."
                + " raw=" + rawFrom + " -> " + rawTo
                + " resolved=" + resolvedFrom + " -> " + resolvedTo
                + " supports(rawFrom)=" + SurfacePathSupport.getSupportedSides(world, rawFrom)
                + " supports(rawTo)=" + SurfacePathSupport.getSupportedSides(world, rawTo);
    }

    private static String buildFailureMessage(LevelSurfaceWorldView world, BlockPos from, BlockPos to) {
        return "Both pathfinders failed."
                + " resolved=" + from + " -> " + to
                + " supports(from)=" + SurfacePathSupport.getSupportedSides(world, from)
                + " supports(to)=" + SurfacePathSupport.getSupportedSides(world, to);
    }

    private static String buildMessage(BlockPos rawFrom, BlockPos rawTo, BlockPos from, BlockPos to, SurfacePathPlanner.PlannedSurfacePath candidate, SurfacePathPlanner.PlannedSurfacePath reference) {
        StringBuilder builder = new StringBuilder();
        builder.append("Path preview active for 120s.");
        builder.append(" raw=").append(rawFrom).append(" -> ").append(rawTo);
        builder.append(" resolved=").append(from).append(" -> ").append(to);
        builder.append(" ");
        builder.append(describePath("ours", candidate));
        builder.append(" ");
        builder.append(describePath("nyf", reference));
        return builder.toString();
    }

    private static String describePath(String label, SurfacePathPlanner.PlannedSurfacePath path) {
        if (path == null) {
            return label + "=none";
        }

        return label
                + "{len=" + path.nodes().size()
                + ",sides=" + path.startSide() + "->" + path.goalSide()
                + ",changes=" + countSideChanges(path.nodes())
                + ",nodes=" + summarizeNodes(path.nodes())
                + "}";
    }

    private static int countSideChanges(List<SurfacePathNode> nodes) {
        int changes = 0;
        for (int i = 1; i < nodes.size(); i++) {
            if (nodes.get(i - 1).side() != nodes.get(i).side()) {
                changes++;
            }
        }
        return changes;
    }

    private static String summarizeNodes(List<SurfacePathNode> nodes) {
        StringBuilder builder = new StringBuilder("[");
        for (int i = 0; i < nodes.size(); i++) {
            if (i > 0) {
                builder.append(";");
            }
            SurfacePathNode node = nodes.get(i);
            builder.append(node.pos().getX()).append(",")
                    .append(node.pos().getY()).append(",")
                    .append(node.pos().getZ()).append("@")
                    .append(shortSide(node.side()));
        }
        builder.append("]");
        return builder.toString();
    }

    private static String shortSide(net.minecraft.core.Direction side) {
        return switch (side) {
            case DOWN -> "D";
            case UP -> "U";
            case NORTH -> "N";
            case SOUTH -> "S";
            case WEST -> "W";
            case EAST -> "E";
        };
    }
}
