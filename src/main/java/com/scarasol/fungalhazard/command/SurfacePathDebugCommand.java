package com.scarasol.fungalhazard.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.scarasol.fungalhazard.entity.ai.surface.LevelSurfaceWorldView;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceAStarPathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathPlanner;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathSupport;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import com.scarasol.fungalhazard.entity.ai.surface.benchmark.SurfaceBenchmarkRunner;
import com.scarasol.fungalhazard.entity.ai.surface.benchmark.SurfaceBenchmarkReportWriter;
import com.scarasol.fungalhazard.entity.ai.surface.benchmark.SurfaceBenchmarkStats;
import com.scarasol.fungalhazard.entity.ai.surface.benchmark.SurfaceScenarioMaterializer;
import com.scarasol.fungalhazard.entity.ai.surface.benchmark.SurfaceSyntheticScenario;
import com.scarasol.fungalhazard.entity.ai.surface.benchmark.SurfaceSyntheticScenarioFactory;
import com.scarasol.fungalhazard.entity.ai.surface.benchmark.SurfaceTruthOracle;
import com.scarasol.fungalhazard.entity.ai.surface.casefile.SurfaceExecutionCaseStore;
import com.scarasol.fungalhazard.entity.ai.surface.debug.SurfaceExecutionSimulationManager;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionBodyProfiles;
import com.scarasol.fungalhazard.entity.ai.surface.reference.nyf.NyfSurfacePathFinder;
import com.scarasol.fungalhazard.entity.ai.surface.debug.SurfacePathPreviewExecutor;
import com.scarasol.fungalhazard.entity.ai.surface.debug.SurfacePathPreviewStyle;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class SurfacePathDebugCommand {

    private static final int PREVIEW_DURATION_TICKS = 120 * 20;
    private static final long DEFAULT_BENCHMARK_SEED = 20260324L;
    private static final int DEFAULT_BENCHMARK_COUNT = 128;
    private static final int DEFAULT_WARMUP_RUNS = 1;
    private static final int DEFAULT_MEASURED_RUNS = 3;
    private static final BlockPos BENCHMARK_OFFSET = new BlockPos(16, 24, 16);

    private SurfacePathDebugCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("fh")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("path_test")
                                .then(Commands.argument("pos1", BlockPosArgument.blockPos())
                                        .then(Commands.argument("pos2", BlockPosArgument.blockPos())
                                                .executes(context -> execute(
                                                        context.getSource(),
                                                        BlockPosArgument.getLoadedBlockPos(context, "pos1"),
                                                        BlockPosArgument.getLoadedBlockPos(context, "pos2")
                                                )))))
                        .then(Commands.literal("path_benchmark")
                                .executes(context -> runBenchmark(context.getSource(), DEFAULT_BENCHMARK_COUNT, DEFAULT_BENCHMARK_SEED))
                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 512))
                                        .executes(context -> runBenchmark(
                                                context.getSource(),
                                                IntegerArgumentType.getInteger(context, "count"),
                                                DEFAULT_BENCHMARK_SEED
                                        ))
                                        .then(Commands.argument("seed", LongArgumentType.longArg())
                                                .executes(context -> runBenchmark(
                                                        context.getSource(),
                                                        IntegerArgumentType.getInteger(context, "count"),
                                                        LongArgumentType.getLong(context, "seed")
                                                )))))
                        .then(Commands.literal("execute")
                                .then(Commands.argument("pos1", BlockPosArgument.blockPos())
                                        .then(Commands.argument("pos2", BlockPosArgument.blockPos())
                                                .then(Commands.argument("speed", DoubleArgumentType.doubleArg(0.01D, 5.0D))
                                                        .then(Commands.argument("box", StringArgumentType.word())
                                                                .executes(context -> executeSimulation(
                                                                        context.getSource(),
                                                                        BlockPosArgument.getLoadedBlockPos(context, "pos1"),
                                                                        BlockPosArgument.getLoadedBlockPos(context, "pos2"),
                                                                        DoubleArgumentType.getDouble(context, "speed"),
                                                                        StringArgumentType.getString(context, "box")
                                                                )))))))
                        .then(Commands.literal("case")
                                .then(Commands.literal("load")
                                        .then(Commands.argument("name", StringArgumentType.word())
                                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                                        .executes(context -> loadCase(
                                                                context.getSource(),
                                                                StringArgumentType.getString(context, "name"),
                                                                BlockPosArgument.getLoadedBlockPos(context, "pos")
                                                        )))))
                                .then(Commands.argument("pos1", BlockPosArgument.blockPos())
                                        .then(Commands.argument("pos2", BlockPosArgument.blockPos())
                                                .then(Commands.argument("name", StringArgumentType.string())
                                                        .executes(context -> exportCase(
                                                                context.getSource(),
                                                                BlockPosArgument.getLoadedBlockPos(context, "pos1"),
                                                                BlockPosArgument.getLoadedBlockPos(context, "pos2"),
                                                                StringArgumentType.getString(context, "name")
                                                        ))))))
        );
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

    private static int runBenchmark(CommandSourceStack source, int count, long seed) {
        ServerLevel level = source.getLevel();
        source.sendSuccess(() -> Component.literal("Running surface benchmark: scenarios=" + count + ", seed=" + seed + "..."), false);

        List<SurfaceSyntheticScenario> scenarios = SurfaceSyntheticScenarioFactory.generateSuite(seed, count);
        List<SurfaceBenchmarkStats.Observation> oursObservations = new ArrayList<>();
        List<SurfaceBenchmarkStats.Observation> nyfObservations = new ArrayList<>();
        SurfaceWorldView levelWorld = new LevelSurfaceWorldView(level);
        BlockPos benchmarkOrigin = BlockPos.containing(source.getPosition()).offset(BENCHMARK_OFFSET);

        for (int i = 0; i < scenarios.size(); i++) {
            SurfaceSyntheticScenario scenario = scenarios.get(i);
            try (SurfaceScenarioMaterializer.Placement placement = SurfaceScenarioMaterializer.place(level, benchmarkOrigin, scenario)) {
                SurfaceTruthOracle.OracleResult truth = SurfaceTruthOracle.solve(scenario.world(), scenario.startPos(), scenario.goalPos());

                SurfaceBenchmarkRunner.BenchmarkRun oursRun = SurfaceBenchmarkRunner.benchmark(
                        new SurfaceAStarPathFinder(),
                        levelWorld,
                        placement.startPos(),
                        placement.goalPos(),
                        DEFAULT_WARMUP_RUNS,
                        DEFAULT_MEASURED_RUNS
                );
                SurfaceBenchmarkRunner.BenchmarkRun nyfRun = SurfaceBenchmarkRunner.benchmark(
                        new NyfSurfacePathFinder(),
                        levelWorld,
                        placement.startPos(),
                        placement.goalPos(),
                        DEFAULT_WARMUP_RUNS,
                        DEFAULT_MEASURED_RUNS
                );

                oursObservations.add(SurfaceBenchmarkStats.Observation.from(
                        scenario.name(),
                        scenario.category(),
                        SurfaceBenchmarkRunner.summarize("ours", truth, oursRun)
                ));
                nyfObservations.add(SurfaceBenchmarkStats.Observation.from(
                        scenario.name(),
                        scenario.category(),
                        SurfaceBenchmarkRunner.summarize("nyf", truth, nyfRun)
                ));
            }

            if ((i + 1) % 16 == 0 || i + 1 == scenarios.size()) {
                int completed = i + 1;
                source.sendSuccess(() -> Component.literal("Surface benchmark progress: " + completed + "/" + scenarios.size()), false);
            }
        }

        SurfaceBenchmarkStats.Summary oursSummary = SurfaceBenchmarkStats.summarize("ours", oursObservations);
        SurfaceBenchmarkStats.Summary nyfSummary = SurfaceBenchmarkStats.summarize("nyf", nyfObservations);
        Path reportPath = writeBenchmarkReport(seed, scenarios.size(), oursSummary, nyfSummary);

        source.sendSuccess(() -> Component.literal(SurfaceBenchmarkStats.formatSummary(oursSummary)), false);
        source.sendSuccess(() -> Component.literal(SurfaceBenchmarkStats.formatSummary(nyfSummary)), false);
        source.sendSuccess(() -> Component.literal("Detailed report written to " + reportPath), false);
        return 1;
    }

    private static int executeSimulation(CommandSourceStack source,
                                         BlockPos from,
                                         BlockPos to,
                                         double speed,
                                         String boxSpec) {
        try {
            SurfaceTraversalBody body = parseBody(boxSpec);
            SurfaceExecutionSimulationManager.StartResult result = SurfaceExecutionSimulationManager.start(
                    source.getLevel(),
                    source.getEntity() == null ? null : source.getEntity().getUUID(),
                    from,
                    to,
                    speed,
                    body
            );
            if (!result.success()) {
                source.sendFailure(Component.literal(result.message()));
                return 0;
            }
            source.sendSuccess(() -> Component.literal(result.message()), false);
            return 1;
        } catch (IllegalArgumentException exception) {
            source.sendFailure(Component.literal(exception.getMessage()));
            return 0;
        }
    }

    private static int exportCase(CommandSourceStack source, BlockPos pos1, BlockPos pos2, String name) {
        try {
            Path path = SurfaceExecutionCaseStore.export(source.getLevel(), pos1, pos2, name);
            source.sendSuccess(() -> Component.literal("已导出 case 到 " + path), false);
            return 1;
        } catch (RuntimeException exception) {
            source.sendFailure(Component.literal("导出 case 失败: " + exception.getMessage()));
            return 0;
        }
    }

    private static int loadCase(CommandSourceStack source, String name, BlockPos origin) {
        try {
            SurfaceExecutionCaseStore.LoadedCase loadedCase = SurfaceExecutionCaseStore.loadByName(name);
            SurfaceExecutionCaseStore.PlacementResult placement = SurfaceExecutionCaseStore.place(source.getLevel(), loadedCase, origin);
            source.sendSuccess(
                    () -> Component.literal(
                            "已加载 case: "
                                    + loadedCase.name()
                                    + " blocks=" + placement.blockCount()
                                    + " start=" + placement.startPos() + "@" + placement.startSide()
                                    + " goal=" + placement.goalPos() + "@" + placement.goalSide()
                    ),
                    false
            );
            return 1;
        } catch (RuntimeException exception) {
            source.sendFailure(Component.literal("加载 case 失败: " + exception.getMessage()));
            return 0;
        }
    }

    private static SurfaceTraversalBody parseBody(String rawBox) {
        String normalized = rawBox.trim().toLowerCase();
        return switch (normalized) {
            case "small" -> TopLevelExecutionBodyProfiles.SMALL;
            case "default" -> TopLevelExecutionBodyProfiles.DEFAULT;
            case "large" -> TopLevelExecutionBodyProfiles.LARGE;
            default -> parseNumericBody(normalized);
        };
    }

    private static SurfaceTraversalBody parseNumericBody(String rawBox) {
        String normalized = rawBox.replace(',', 'x');
        String[] parts = normalized.split("x");
        if (parts.length != 2) {
            throw new IllegalArgumentException("box 参数格式应为 widthxheight，例如 1.4x0.9，或使用 small/default/large");
        }

        try {
            double width = Double.parseDouble(parts[0]);
            double height = Double.parseDouble(parts[1]);
            return new SurfaceTraversalBody(width, height);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("无法解析 box 参数: " + rawBox, exception);
        }
    }

    private static Path writeBenchmarkReport(long seed, int scenarioCount, SurfaceBenchmarkStats.Summary oursSummary, SurfaceBenchmarkStats.Summary nyfSummary) {
        return SurfaceBenchmarkReportWriter.writeReport(
                Path.of("logs"),
                "surface-path-benchmark",
                seed,
                scenarioCount,
                List.of(oursSummary, nyfSummary)
        );
    }
}
