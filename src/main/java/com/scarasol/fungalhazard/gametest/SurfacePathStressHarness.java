package com.scarasol.fungalhazard.gametest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.scarasol.fungalhazard.entity.ai.surface.LevelSurfaceWorldView;
import com.scarasol.fungalhazard.entity.ai.surface.casefile.SurfaceExecutionCaseStore;
import com.scarasol.fungalhazard.entity.ai.surface.execution.ExecutionAwareSurfacePathPlanner;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionBodyProfiles;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Test-only workload driver. It times complete server ticks without exposing
 * profiling hooks from production planners or followers.
 */
final class SurfacePathStressHarness implements AutoCloseable {

    private static final int WARMUP_TICKS = 60;
    private static final int PHASE_TICKS = 80;
    private static final int MOB_COUNT = 50;
    private static final int SCHEDULED_TICKS_PER_LEVEL = 16;
    private static final int CHUNK_GENERATION_INTERVAL = 20;
    private static final int REGION_TICKET_RADIUS = 2;
    private static final int ARENA_SIZE = 16;
    private static final int BLOCK_UPDATE_FLAGS = Block.UPDATE_ALL;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final List<PhaseSpec> PHASES = List.of(
            new PhaseSpec("baseline_loaded_dimensions", Workload.NONE, false),
            new PhaseSpec("vanilla_staggered", Workload.VANILLA_STAGGERED, false),
            new PhaseSpec("vanilla_burst", Workload.VANILLA_BURST, false),
            new PhaseSpec("background_only", Workload.NONE, true),
            new PhaseSpec("vanilla_staggered_background", Workload.VANILLA_STAGGERED, true),
            new PhaseSpec("vanilla_burst_background", Workload.VANILLA_BURST, true),
            new PhaseSpec("our_v2_single_background", Workload.OUR_V2_SINGLE, true),
            new PhaseSpec("our_v2_burst_background", Workload.OUR_V2_BURST, true)
    );

    private final MinecraftServer server;
    private final ServerLevel primaryLevel;
    private final LevelSurfaceWorldView surfaceWorld;
    private final TopLevelGameTestMaterializer.Placement surfaceCase;
    private final BlockSnapshot arena;
    private final List<Husk> mobs;
    private final BlockPos vanillaGoal;
    private final List<ServerLevel> loadedLevels;
    private final List<RegionTicket> regionTickets;
    private final Map<ServerLevel, List<BlockPos>> scheduledTickPositions;
    private final int generationBase;
    private final List<TickSample> samples = new ArrayList<>();

    private int warmupTick;
    private int phaseIndex;
    private int phaseTick;
    private int mobCursor;
    private int generatedChunkCount;
    private long tickStartedNanos;
    private long currentPathNanos;
    private long currentBackgroundNanos;
    private int currentPathCalls;
    private int currentPathSuccesses;
    private boolean currentHaveTime;
    private boolean recordingTick;
    private boolean finished;
    private boolean closed;
    private Throwable failure;

    private SurfacePathStressHarness(MinecraftServer server,
                                     ServerLevel primaryLevel,
                                     TopLevelGameTestMaterializer.Placement surfaceCase,
                                     BlockSnapshot arena,
                                     List<Husk> mobs,
                                     BlockPos vanillaGoal,
                                     List<ServerLevel> loadedLevels,
                                     List<RegionTicket> regionTickets,
                                     Map<ServerLevel, List<BlockPos>> scheduledTickPositions,
                                     int generationBase) {
        this.server = server;
        this.primaryLevel = primaryLevel;
        this.surfaceWorld = new LevelSurfaceWorldView(primaryLevel);
        this.surfaceCase = surfaceCase;
        this.arena = arena;
        this.mobs = mobs;
        this.vanillaGoal = vanillaGoal;
        this.loadedLevels = loadedLevels;
        this.regionTickets = regionTickets;
        this.scheduledTickPositions = scheduledTickPositions;
        this.generationBase = generationBase;
    }

    static SurfacePathStressHarness create(GameTestHelper helper) {
        ServerLevel primaryLevel = helper.getLevel();
        MinecraftServer server = primaryLevel.getServer();
        BlockSnapshot arena = null;
        TopLevelGameTestMaterializer.Placement surfaceCase = null;
        List<Husk> mobs = new ArrayList<>();
        List<RegionTicket> tickets = new ArrayList<>();
        try {
            BlockPos arenaOrigin = helper.absolutePos(new BlockPos(8, 2, 36));
            arena = createArena(primaryLevel, arenaOrigin);
            BlockPos vanillaGoal = arenaOrigin.offset(ARENA_SIZE - 2, 1, ARENA_SIZE - 2);
            mobs.addAll(spawnMobs(primaryLevel, arenaOrigin));

            SurfaceExecutionCaseStore.LoadedCase caseSix = SurfaceExecutionCaseGameTestSupport.loadCases().stream()
                    .filter(candidate -> candidate.name().equals("case6"))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("bundled case6 is missing"));
            TopLevelGameTestFixture fixture = SurfaceExecutionCaseGameTestSupport
                    .toFixtures(List.of(caseSix))
                    .get(caseSix.name());
            surfaceCase = TopLevelGameTestMaterializer.place(
                    primaryLevel,
                    helper.absolutePos(new BlockPos(40, 2, 8)),
                    fixture
            );

            List<ServerLevel> levels = stressLevels(server);
            Map<ServerLevel, List<BlockPos>> scheduledPositions = new LinkedHashMap<>();
            for (ServerLevel level : levels) {
                ChunkPos center = new ChunkPos(level.getSharedSpawnPos());
                List<BlockPos> positions = new ArrayList<>();
                for (int dx = 0; dx < 2; dx++) {
                    for (int dz = 0; dz < 2; dz++) {
                        ChunkPos chunk = new ChunkPos(center.x + dx, center.z + dz);
                        level.getChunkSource().addRegionTicket(
                                TicketType.FORCED, chunk, REGION_TICKET_RADIUS, chunk
                        );
                        tickets.add(new RegionTicket(level, chunk));
                        level.getChunk(chunk.x, chunk.z);
                        collectScheduledTickPositions(level, chunk, positions);
                    }
                }
                scheduledPositions.put(level, List.copyOf(positions));
            }

            int generationBase = 8_192 + (int) ((System.nanoTime() >>> 10) & 0x3FFF);
            return new SurfacePathStressHarness(
                    server,
                    primaryLevel,
                    surfaceCase,
                    arena,
                    List.copyOf(mobs),
                    vanillaGoal,
                    levels,
                    List.copyOf(tickets),
                    Map.copyOf(scheduledPositions),
                    generationBase
            );
        } catch (RuntimeException exception) {
            for (Husk mob : mobs) {
                mob.discard();
            }
            for (RegionTicket ticket : tickets) {
                ticket.remove();
            }
            if (surfaceCase != null) {
                surfaceCase.close();
            }
            if (arena != null) {
                arena.close();
            }
            throw exception;
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onServerTickStart(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.START || event.getServer() != server || finished) {
            return;
        }
        tickStartedNanos = System.nanoTime();
        currentPathNanos = 0L;
        currentBackgroundNanos = 0L;
        currentPathCalls = 0;
        currentPathSuccesses = 0;
        currentHaveTime = event.haveTime();
        recordingTick = warmupTick >= WARMUP_TICKS;

        try {
            if (!recordingTick) {
                runWarmup();
                return;
            }

            PhaseSpec phase = PHASES.get(phaseIndex);
            if (phase.background()) {
                runBackgroundWork();
            }
            runWorkload(phase.workload());
        } catch (Throwable throwable) {
            failure = throwable;
            finished = true;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onServerTickEnd(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.getServer() != server || tickStartedNanos == 0L) {
            return;
        }
        long totalNanos = System.nanoTime() - tickStartedNanos;
        tickStartedNanos = 0L;
        if (finished && failure != null) {
            return;
        }
        if (!recordingTick) {
            warmupTick++;
            return;
        }

        PhaseSpec phase = PHASES.get(phaseIndex);
        samples.add(new TickSample(
                phase.name(),
                phaseTick,
                totalNanos,
                currentPathNanos,
                currentBackgroundNanos,
                currentPathCalls,
                currentPathSuccesses,
                currentHaveTime
        ));
        phaseTick++;
        if (phaseTick < PHASE_TICKS) {
            return;
        }

        phaseTick = 0;
        phaseIndex++;
        if (phaseIndex >= PHASES.size()) {
            finished = true;
        }
    }

    boolean finished() {
        return finished;
    }

    Throwable failure() {
        return failure;
    }

    java.nio.file.Path writeReport(java.nio.file.Path output) {
        if (!finished || failure != null) {
            throw new IllegalStateException("stress profile is not complete");
        }
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("kind", "surface-path-server-tick-stress");
        report.put("generatedAt", Instant.now().toString());
        report.put("environment", environmentPayload());
        report.put("phases", PHASES.stream().map(this::phasePayload).toList());
        report.put("ticks", samples.stream().map(TickSample::payload).toList());

        try {
            java.nio.file.Path parent = output.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(output, GSON.toJson(report), StandardCharsets.UTF_8);
            return output;
        } catch (IOException exception) {
            throw new IllegalStateException("failed to write stress report " + output, exception);
        }
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        for (Husk mob : mobs) {
            mob.discard();
        }
        for (RegionTicket ticket : regionTickets) {
            ticket.remove();
        }
        surfaceCase.close();
        arena.close();
    }

    private void runWarmup() {
        runVanillaSearches(1);
        if ((warmupTick & 3) == 0) {
            runOurV2Searches(1);
        }
    }

    private void runWorkload(Workload workload) {
        switch (workload) {
            case NONE -> {
            }
            case VANILLA_STAGGERED -> runVanillaSearches((phaseTick & 1) == 0 ? 3 : 2);
            case VANILLA_BURST -> {
                if (phaseTick % 10 == 0) {
                    runVanillaSearches(25);
                }
            }
            case OUR_V2_SINGLE -> runOurV2Searches(1);
            case OUR_V2_BURST -> {
                if (phaseTick % 5 == 0) {
                    runOurV2Searches(4);
                }
            }
        }
    }

    private void runVanillaSearches(int count) {
        long started = System.nanoTime();
        int successes = 0;
        for (int i = 0; i < count; i++) {
            Husk mob = mobs.get(mobCursor++ % mobs.size());
            Path path = mob.getNavigation().createPath(vanillaGoal, 1);
            if (path != null) {
                successes++;
            }
        }
        currentPathNanos += System.nanoTime() - started;
        currentPathCalls += count;
        currentPathSuccesses += successes;
    }

    private void runOurV2Searches(int count) {
        long started = System.nanoTime();
        int successes = 0;
        for (int i = 0; i < count; i++) {
            if (new ExecutionAwareSurfacePathPlanner(surfaceWorld, TopLevelExecutionBodyProfiles.SMALL)
                    .findBestPath(surfaceCase.startPos(), surfaceCase.goalPos()) != null) {
                successes++;
            }
        }
        currentPathNanos += System.nanoTime() - started;
        currentPathCalls += count;
        currentPathSuccesses += successes;
    }

    private void runBackgroundWork() {
        long started = System.nanoTime();
        for (ServerLevel level : loadedLevels) {
            for (BlockPos pos : scheduledTickPositions.getOrDefault(level, List.of())) {
                BlockState state = level.getBlockState(pos);
                if (!state.isAir()) {
                    level.scheduleTick(pos, state.getBlock(), 1);
                }
            }
        }

        if (phaseTick % CHUNK_GENERATION_INTERVAL == 0) {
            ServerLevel level = loadedLevels.get(generatedChunkCount % loadedLevels.size());
            int offset = generatedChunkCount * 7;
            level.getChunk(generationBase + offset, generationBase - offset * 3);
            generatedChunkCount++;
        }
        currentBackgroundNanos += System.nanoTime() - started;
    }

    private Map<String, Object> environmentPayload() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("javaVersion", System.getProperty("java.version"));
        payload.put("availableProcessors", Runtime.getRuntime().availableProcessors());
        payload.put("maxHeapBytes", Runtime.getRuntime().maxMemory());
        payload.put("warmupTicks", WARMUP_TICKS);
        payload.put("phaseTicks", PHASE_TICKS);
        payload.put("mobCount", MOB_COUNT);
        payload.put("dimensionCount", loadedLevels.size());
        payload.put("dimensions", loadedLevels.stream().map(level -> level.dimension().location().toString()).toList());
        payload.put("regionTicketCount", regionTickets.size());
        payload.put("scheduledTickRequestsPerBackgroundTick", loadedLevels.size() * SCHEDULED_TICKS_PER_LEVEL);
        payload.put("chunkGenerationIntervalTicks", CHUNK_GENERATION_INTERVAL);
        payload.put("generatedChunkCalls", generatedChunkCount);
        payload.put("randomTickSpeed", primaryLevel.getGameRules().getInt(GameRules.RULE_RANDOMTICKING));
        payload.put("vanillaStaggeredCallsPerTick", 2.5D);
        payload.put("vanillaBurstCalls", 25);
        payload.put("ourV2Body", "small");
        return payload;
    }

    private Map<String, Object> phasePayload(PhaseSpec phase) {
        List<TickSample> phaseSamples = samples.stream()
                .filter(sample -> sample.phase().equals(phase.name()))
                .toList();
        List<TickSample> activePathSamples = phaseSamples.stream()
                .filter(sample -> sample.pathCalls() > 0)
                .toList();
        long totalNanos = phaseSamples.stream().mapToLong(TickSample::totalNanos).sum();
        long pathNanos = phaseSamples.stream().mapToLong(TickSample::pathNanos).sum();
        int pathCalls = phaseSamples.stream().mapToInt(TickSample::pathCalls).sum();
        int pathSuccesses = phaseSamples.stream().mapToInt(TickSample::pathSuccesses).sum();

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("name", phase.name());
        payload.put("workload", phase.workload().name().toLowerCase(Locale.ROOT));
        payload.put("background", phase.background());
        payload.put("tickCount", phaseSamples.size());
        payload.put("tickMs", timingStats(phaseSamples.stream().map(TickSample::totalNanos).toList()));
        payload.put("pathMs", timingStats(phaseSamples.stream().map(TickSample::pathNanos).toList()));
        payload.put("activePathTickMs", timingStats(activePathSamples.stream().map(TickSample::pathNanos).toList()));
        payload.put("activePathTickSharePercent", percentageStats(activePathSamples));
        payload.put("aggregatePathSharePercent", percentage(pathNanos, totalNanos));
        payload.put("pathCalls", pathCalls);
        payload.put("pathSuccesses", pathSuccesses);
        payload.put("averagePathCallMs", pathCalls == 0 ? 0.0D : nanosToMillis(pathNanos / pathCalls));
        payload.put("ticksOver50Ms", phaseSamples.stream().filter(sample -> sample.totalNanos() > 50_000_000L).count());
        payload.put("ticksWithoutHeadroom", phaseSamples.stream().filter(sample -> !sample.haveTime()).count());
        payload.put("backgroundActionMs", timingStats(
                phaseSamples.stream().map(TickSample::backgroundNanos).toList()
        ));
        return payload;
    }

    private static Map<String, Object> timingStats(List<Long> nanos) {
        List<Long> sorted = nanos.stream().sorted().toList();
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("count", sorted.size());
        stats.put("average", sorted.isEmpty() ? 0.0D : nanosToMillis(
                (long) sorted.stream().mapToLong(Long::longValue).average().orElse(0.0D)
        ));
        stats.put("minimum", sorted.isEmpty() ? 0.0D : nanosToMillis(sorted.get(0)));
        stats.put("p50", nanosToMillis(percentile(sorted, 0.50D)));
        stats.put("p95", nanosToMillis(percentile(sorted, 0.95D)));
        stats.put("p99", nanosToMillis(percentile(sorted, 0.99D)));
        stats.put("maximum", sorted.isEmpty() ? 0.0D : nanosToMillis(sorted.get(sorted.size() - 1)));
        return stats;
    }

    private static Map<String, Object> percentageStats(List<TickSample> samples) {
        List<Double> sorted = samples.stream()
                .map(sample -> percentage(sample.pathNanos(), sample.totalNanos()))
                .sorted()
                .toList();
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("count", sorted.size());
        stats.put("average", sorted.stream().mapToDouble(Double::doubleValue).average().orElse(0.0D));
        stats.put("p50", percentileDouble(sorted, 0.50D));
        stats.put("p95", percentileDouble(sorted, 0.95D));
        stats.put("p99", percentileDouble(sorted, 0.99D));
        stats.put("maximum", sorted.isEmpty() ? 0.0D : sorted.get(sorted.size() - 1));
        return stats;
    }

    private static long percentile(List<Long> sorted, double percentile) {
        if (sorted.isEmpty()) {
            return 0L;
        }
        int index = Math.max(0, (int) Math.ceil(percentile * sorted.size()) - 1);
        return sorted.get(Math.min(index, sorted.size() - 1));
    }

    private static double percentileDouble(List<Double> sorted, double percentile) {
        if (sorted.isEmpty()) {
            return 0.0D;
        }
        int index = Math.max(0, (int) Math.ceil(percentile * sorted.size()) - 1);
        return sorted.get(Math.min(index, sorted.size() - 1));
    }

    private static double percentage(long part, long whole) {
        return whole <= 0L ? 0.0D : part * 100.0D / whole;
    }

    private static double nanosToMillis(long nanos) {
        return nanos / 1_000_000.0D;
    }

    private static BlockSnapshot createArena(ServerLevel level, BlockPos origin) {
        BlockPos min = origin;
        BlockPos max = origin.offset(ARENA_SIZE - 1, 2, ARENA_SIZE - 1);
        BlockSnapshot snapshot = BlockSnapshot.capture(level, min, max);
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), BLOCK_UPDATE_FLAGS);
        }
        for (int x = 0; x < ARENA_SIZE; x++) {
            for (int z = 0; z < ARENA_SIZE; z++) {
                level.setBlock(origin.offset(x, 0, z), Blocks.STONE.defaultBlockState(), BLOCK_UPDATE_FLAGS);
            }
        }
        addWall(level, origin, 5, 13);
        addWall(level, origin, 10, 2);
        return snapshot;
    }

    private static void addWall(ServerLevel level, BlockPos origin, int x, int gapZ) {
        for (int z = 0; z < ARENA_SIZE; z++) {
            if (z == gapZ) {
                continue;
            }
            level.setBlock(origin.offset(x, 1, z), Blocks.STONE.defaultBlockState(), BLOCK_UPDATE_FLAGS);
            level.setBlock(origin.offset(x, 2, z), Blocks.STONE.defaultBlockState(), BLOCK_UPDATE_FLAGS);
        }
    }

    private static List<Husk> spawnMobs(ServerLevel level, BlockPos origin) {
        List<Husk> mobs = new ArrayList<>(MOB_COUNT);
        for (int i = 0; i < MOB_COUNT; i++) {
            Husk mob = Objects.requireNonNull(EntityType.HUSK.create(level), "failed to create stress husk");
            int x = 1 + i % 4;
            int z = 1 + i / 4;
            mob.moveTo(origin.getX() + x + 0.5D, origin.getY() + 1.0D, origin.getZ() + z + 0.5D);
            mob.setNoAi(true);
            mob.setInvulnerable(true);
            mob.setPersistenceRequired();
            mob.setOnGround(true);
            if (mob.getAttribute(Attributes.FOLLOW_RANGE) != null) {
                mob.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(40.0D);
            }
            if (!level.addFreshEntity(mob)) {
                throw new IllegalStateException("failed to add stress husk " + i);
            }
            mobs.add(mob);
        }
        return mobs;
    }

    private static List<ServerLevel> stressLevels(MinecraftServer server) {
        List<ServerLevel> levels = new ArrayList<>();
        addIfPresent(levels, server.getLevel(Level.OVERWORLD));
        addIfPresent(levels, server.getLevel(Level.NETHER));
        addIfPresent(levels, server.getLevel(Level.END));
        for (ServerLevel level : server.getAllLevels()) {
            addIfPresent(levels, level);
            if (levels.size() >= 3) {
                break;
            }
        }
        if (levels.isEmpty()) {
            throw new IllegalStateException("server has no loaded dimensions");
        }
        return List.copyOf(levels.subList(0, Math.min(3, levels.size())));
    }

    private static void addIfPresent(List<ServerLevel> levels, ServerLevel candidate) {
        if (candidate != null && !levels.contains(candidate)) {
            levels.add(candidate);
        }
    }

    private static void collectScheduledTickPositions(ServerLevel level,
                                                      ChunkPos chunk,
                                                      List<BlockPos> output) {
        for (int i = 0; i < 4; i++) {
            int x = chunk.getMinBlockX() + 2 + i * 3;
            int z = chunk.getMinBlockZ() + 2 + (i * 5) % 12;
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
            int y = Math.max(level.getMinBuildHeight(), Math.min(top, level.getMaxBuildHeight() - 1));
            output.add(new BlockPos(x, y, z));
        }
    }

    private enum Workload {
        NONE,
        VANILLA_STAGGERED,
        VANILLA_BURST,
        OUR_V2_SINGLE,
        OUR_V2_BURST
    }

    private record PhaseSpec(String name, Workload workload, boolean background) {
    }

    private record TickSample(String phase,
                              int phaseTick,
                              long totalNanos,
                              long pathNanos,
                              long backgroundNanos,
                              int pathCalls,
                              int pathSuccesses,
                              boolean haveTime) {
        private Map<String, Object> payload() {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("phase", phase);
            payload.put("phaseTick", phaseTick);
            payload.put("tickMs", nanosToMillis(totalNanos));
            payload.put("pathMs", nanosToMillis(pathNanos));
            payload.put("pathSharePercent", percentage(pathNanos, totalNanos));
            payload.put("backgroundActionMs", nanosToMillis(backgroundNanos));
            payload.put("pathCalls", pathCalls);
            payload.put("pathSuccesses", pathSuccesses);
            payload.put("haveTime", haveTime);
            return payload;
        }
    }

    private record RegionTicket(ServerLevel level, ChunkPos chunk) {
        private void remove() {
            level.getChunkSource().removeRegionTicket(
                    TicketType.FORCED, chunk, REGION_TICKET_RADIUS, chunk
            );
        }
    }

    private record BlockSnapshot(ServerLevel level, Map<BlockPos, BlockState> states) implements AutoCloseable {
        private static BlockSnapshot capture(ServerLevel level, BlockPos min, BlockPos max) {
            Map<BlockPos, BlockState> states = new LinkedHashMap<>();
            for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
                states.put(pos.immutable(), level.getBlockState(pos));
            }
            return new BlockSnapshot(level, states);
        }

        @Override
        public void close() {
            for (Map.Entry<BlockPos, BlockState> entry : states.entrySet()) {
                level.setBlock(entry.getKey(), entry.getValue(), BLOCK_UPDATE_FLAGS);
            }
        }
    }
}
