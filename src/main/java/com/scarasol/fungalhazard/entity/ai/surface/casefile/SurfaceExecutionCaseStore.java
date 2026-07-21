package com.scarasol.fungalhazard.entity.ai.surface.casefile;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.scarasol.fungalhazard.entity.ai.surface.LevelSurfaceWorldView;
import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

public final class SurfaceExecutionCaseStore {

    private static final int CURRENT_VERSION = 1;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_EXTENSION = ".json";
    private static final String BUNDLED_ROOT = "data/fungal_hazard/surface_execution_cases/";
    private static final String BUNDLED_INDEX = BUNDLED_ROOT + "index.txt";
    private static final int UPDATE_FLAGS = Block.UPDATE_ALL;

    private SurfaceExecutionCaseStore() {
    }

    public static Path caseDirectory() {
        return FMLPaths.CONFIGDIR.get().resolve("fh");
    }

    public static Path export(ServerLevel level, BlockPos pos1, BlockPos pos2, String rawName) {
        String name = sanitizeName(rawName);
        if (name.isBlank()) {
            throw new IllegalArgumentException("case name must not be blank");
        }

        BlockPos min = new BlockPos(
                Math.min(pos1.getX(), pos2.getX()),
                Math.min(pos1.getY(), pos2.getY()),
                Math.min(pos1.getZ(), pos2.getZ())
        );
        BlockPos max = new BlockPos(
                Math.max(pos1.getX(), pos2.getX()),
                Math.max(pos1.getY(), pos2.getY()),
                Math.max(pos1.getZ(), pos2.getZ())
        );

        List<SurfaceExecutionCaseDefinition.BlockEntry> blocks = new ArrayList<>();
        List<BlockPos> startMarkers = new ArrayList<>();
        List<BlockPos> goalMarkers = new ArrayList<>();

        for (BlockPos cursor : BlockPos.betweenClosed(min, max)) {
            BlockState state = level.getBlockState(cursor);
            if (state.isAir()) {
                continue;
            }

            BlockPos relative = cursor.subtract(min);
            blocks.add(new SurfaceExecutionCaseDefinition.BlockEntry(
                    relative.getX(),
                    relative.getY(),
                    relative.getZ(),
                    BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(),
                    serializeProperties(state)
            ));

            if (state.is(Blocks.DISPENSER)) {
                startMarkers.add(cursor.immutable());
            } else if (state.is(Blocks.DROPPER)) {
                goalMarkers.add(cursor.immutable());
            }
        }

        if (startMarkers.size() != 1 || goalMarkers.size() != 1) {
            throw new IllegalArgumentException("expected exactly one dispenser start marker and one dropper goal marker");
        }

        LevelSurfaceWorldView world = new LevelSurfaceWorldView(level);
        ResolvedAnchor startAnchor = resolveDirectionalMarkerAnchor(level, world, startMarkers.get(0));
        ResolvedAnchor goalAnchor = resolveDirectionalMarkerAnchor(level, world, goalMarkers.get(0));

        SurfaceExecutionCaseDefinition definition = new SurfaceExecutionCaseDefinition(
                CURRENT_VERSION,
                name,
                toRelativeAnchor(startAnchor, min),
                toRelativeAnchor(goalAnchor, min),
                blocks
        );
        return write(caseDirectory(), definition);
    }

    public static Path write(Path directory, SurfaceExecutionCaseDefinition definition) {
        try {
            Files.createDirectories(directory);
            String name = sanitizeName(definition.name());
            Path target = directory.resolve(name + FILE_EXTENSION);
            Files.writeString(target, GSON.toJson(definition), StandardCharsets.UTF_8);
            return target.toAbsolutePath();
        } catch (IOException exception) {
            throw new IllegalStateException("failed to write case " + definition.name(), exception);
        }
    }

    public static List<LoadedCase> loadAll() {
        return loadMatching(path -> true);
    }

    public static List<LoadedCase> loadBundled() {
        ClassLoader classLoader = SurfaceExecutionCaseStore.class.getClassLoader();
        try {
            List<LoadedCase> loaded = new ArrayList<>();
            for (String caseName : bundledCaseNames()) {
                String fileName = caseName + FILE_EXTENSION;
                String resourceName = BUNDLED_ROOT + fileName;
                InputStream caseStream = classLoader.getResourceAsStream(resourceName);
                try (Reader reader = new InputStreamReader(caseStream, StandardCharsets.UTF_8)) {
                    loaded.add(parse(reader, Path.of("bundled", fileName)));
                }
            }
            return List.copyOf(loaded);
        } catch (IOException exception) {
            throw new IllegalStateException("failed to load bundled surface cases", exception);
        }
    }

    public static List<String> bundledCaseNames() {
        ClassLoader classLoader = SurfaceExecutionCaseStore.class.getClassLoader();
        InputStream indexStream = classLoader.getResourceAsStream(BUNDLED_INDEX);
        if (indexStream == null) {
            throw new IllegalStateException("missing bundled surface case index: " + BUNDLED_INDEX);
        }

        try (BufferedReader index = new BufferedReader(new InputStreamReader(indexStream, StandardCharsets.UTF_8))) {
            List<String> names = new ArrayList<>();
            for (String line : index.lines().toList()) {
                String fileName = line.trim();
                if (fileName.isEmpty() || fileName.startsWith("#")) {
                    continue;
                }
                if (!fileName.endsWith(FILE_EXTENSION)) {
                    throw new IllegalStateException("invalid bundled surface case entry: " + fileName);
                }
                String resourceName = BUNDLED_ROOT + fileName;
                if (classLoader.getResource(resourceName) == null) {
                    throw new IllegalStateException("missing bundled surface case: " + resourceName);
                }
                names.add(fileName.substring(0, fileName.length() - FILE_EXTENSION.length()));
            }
            if (names.isEmpty()) {
                throw new IllegalStateException("bundled surface case index is empty: " + BUNDLED_INDEX);
            }
            return List.copyOf(names);
        } catch (IOException exception) {
            throw new IllegalStateException("failed to read bundled surface case index", exception);
        }
    }

    public static List<LoadedCase> loadMatching(Predicate<Path> filter) {
        Path directory = caseDirectory();
        if (!Files.isDirectory(directory)) {
            return List.of();
        }

        try {
            List<LoadedCase> loaded = new ArrayList<>();
            try (var paths = Files.list(directory)) {
                paths.filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(FILE_EXTENSION))
                        .filter(filter)
                        .sorted()
                        .forEach(path -> loaded.add(load(path)));
            }
            return List.copyOf(loaded);
        } catch (IOException exception) {
            throw new IllegalStateException("failed to load execution cases", exception);
        }
    }

    public static LoadedCase load(Path path) {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return parse(reader, path.toAbsolutePath());
        } catch (IOException exception) {
            throw new IllegalStateException("failed to read case " + path, exception);
        }
    }

    private static LoadedCase parse(Reader reader, Path source) {
        SurfaceExecutionCaseDefinition definition = GSON.fromJson(reader, SurfaceExecutionCaseDefinition.class);
        if (definition == null) {
            throw new JsonParseException("empty case file: " + source);
        }
        if (definition.version() != CURRENT_VERSION) {
            throw new IllegalArgumentException("unsupported case version " + definition.version() + " in " + source);
        }

        List<PlacedBlock> blocks = new ArrayList<>();
        for (SurfaceExecutionCaseDefinition.BlockEntry entry : definition.blocks()) {
            blocks.add(new PlacedBlock(
                    new BlockPos(entry.x(), entry.y(), entry.z()),
                    deserializeBlockState(entry.blockId(), entry.properties())
            ));
        }

        return new LoadedCase(
                source,
                definition.name(),
                blocks,
                new BlockPos(definition.startAnchor().x(), definition.startAnchor().y(), definition.startAnchor().z()),
                definition.startAnchor().side(),
                new BlockPos(definition.goalAnchor().x(), definition.goalAnchor().y(), definition.goalAnchor().z()),
                definition.goalAnchor().side()
        );
    }

    public static LoadedCase loadByName(String rawName) {
        Path path = caseDirectory().resolve(sanitizeName(rawName) + FILE_EXTENSION);
        if (!Files.exists(path)) {
            throw new IllegalArgumentException("case file not found: " + path.toAbsolutePath());
        }
        return load(path);
    }

    public static PlacementResult place(ServerLevel level, LoadedCase loadedCase, BlockPos origin) {
        for (PlacedBlock block : loadedCase.blocks()) {
            level.setBlock(origin.offset(block.relativePos()), block.state(), UPDATE_FLAGS);
        }

        return new PlacementResult(
                origin.offset(loadedCase.startPos()),
                loadedCase.startSide(),
                origin.offset(loadedCase.goalPos()),
                loadedCase.goalSide(),
                loadedCase.blocks().size()
        );
    }

    private static Map<String, String> serializeProperties(BlockState state) {
        Map<String, String> properties = new LinkedHashMap<>();
        for (Property<?> property : state.getProperties()) {
            properties.put(property.getName(), serializePropertyValue(state, property));
        }
        return properties;
    }

    private static <T extends Comparable<T>> String serializePropertyValue(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    private static BlockState deserializeBlockState(String blockId, Map<String, String> properties) {
        Block block = BuiltInRegistries.BLOCK.getOptional(new ResourceLocation(blockId))
                .orElseThrow(() -> new IllegalArgumentException("unknown block id: " + blockId));
        BlockState state = block.defaultBlockState();
        for (Map.Entry<String, String> entry : properties.entrySet()) {
            Property<?> property = block.getStateDefinition().getProperty(entry.getKey());
            if (property == null) {
                throw new IllegalArgumentException("unknown property " + entry.getKey() + " for block " + blockId);
            }
            state = applyProperty(state, property, entry.getValue(), blockId);
        }
        return state;
    }

    private static <T extends Comparable<T>> BlockState applyProperty(BlockState state,
                                                                      Property<T> property,
                                                                      String rawValue,
                                                                      String blockId) {
        Optional<T> parsed = property.getValue(rawValue);
        if (parsed.isEmpty()) {
            throw new IllegalArgumentException("invalid property value " + rawValue + " for " + property.getName() + " on block " + blockId);
        }
        return state.setValue(property, parsed.get());
    }

    private static SurfaceExecutionCaseDefinition.Anchor toRelativeAnchor(ResolvedAnchor anchor, BlockPos min) {
        BlockPos relative = anchor.pos().subtract(min);
        return new SurfaceExecutionCaseDefinition.Anchor(relative.getX(), relative.getY(), relative.getZ(), anchor.side());
    }

    private static ResolvedAnchor resolveDirectionalMarkerAnchor(ServerLevel level, LevelSurfaceWorldView world, BlockPos markerPos) {
        BlockState markerState = level.getBlockState(markerPos);
        if (!markerState.hasProperty(BlockStateProperties.FACING)) {
            throw new IllegalArgumentException("marker at " + markerPos + " does not have a facing property");
        }

        Direction facing = markerState.getValue(BlockStateProperties.FACING);
        BlockPos anchorPos = markerPos.relative(facing);
        Direction side = facing.getOpposite();

        if (!SurfacePathSupport.supportsSide(world, anchorPos, side)) {
            throw new IllegalArgumentException(
                    "marker at " + markerPos + " faces " + facing + " but the implied anchor " + anchorPos + " on side " + side + " is not traversable"
            );
        }

        return new ResolvedAnchor(anchorPos, side);
    }

    private static String sanitizeName(String rawName) {
        return rawName == null ? "" : rawName.trim().replaceAll("[^a-zA-Z0-9._-]+", "_");
    }

    public record LoadedCase(
            Path path,
            String name,
            List<PlacedBlock> blocks,
            BlockPos startPos,
            Direction startSide,
            BlockPos goalPos,
            Direction goalSide
    ) {
        public LoadedCase {
            blocks = List.copyOf(blocks);
        }
    }

    public record PlacedBlock(BlockPos relativePos, BlockState state) {
    }

    public record PlacementResult(
            BlockPos startPos,
            Direction startSide,
            BlockPos goalPos,
            Direction goalSide,
            int blockCount
    ) {
    }

    private record ResolvedAnchor(BlockPos pos, Direction side) {
    }
}
