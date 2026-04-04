package com.scarasol.fungalhazard.gametest;

import com.scarasol.fungalhazard.entity.ai.surface.casefile.SurfaceExecutionCaseDefinition;
import com.scarasol.fungalhazard.entity.ai.surface.casefile.SurfaceExecutionCaseStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TopLevelInspectionCaseExporter {

    private static final List<String> FIXTURE_NAMES = List.of(
            "top_complex_stair_trapdoor_full_u_turn",
            "top_complex_slab_stair_full_corner",
            "top_floor_to_wall_balanced",
            "top_floor_to_wall_short_wide",
            "top_floor_to_wall_tall_balanced",
            "top_floor_to_wall_wide",
            "top_floor_to_wall_maximal",
            "top_low_clearance_step_up_lane_z",
            "top_low_clearance_step_up_lane_x",
            "top_low_clearance_step_up_extended",
            "top_negative_trapdoor_wall_false_corridor",
            "top_negative_stair_capped_ramp",
            "top_negative_slab_stair_full_choke",
            "top_negative_all_partials_overconstrained_atrium",
            "top_negative_fence_surmount_capped"
    );

    private TopLevelInspectionCaseExporter() {
    }

    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Path directory = args.length > 0
                ? Path.of(args[0])
                : Path.of("run", "config", "fh");
        List<Path> exported = exportDefaultInspectionCases(directory);
        for (Path path : exported) {
            System.out.println(path.toAbsolutePath());
        }
    }

    public static List<Path> exportDefaultInspectionCases(Path directory) {
        Map<String, TopLevelGameTestFixture> fixtures = new LinkedHashMap<>(TopLevelGameTestFixtureCatalog.createV2Fixtures());
        List<Path> exported = new ArrayList<>();
        for (String name : FIXTURE_NAMES) {
            TopLevelGameTestFixture fixture = fixtures.get(name);
            if (fixture == null) {
                throw new IllegalArgumentException("missing fixture: " + name);
            }
            exported.add(SurfaceExecutionCaseStore.write(directory, toDefinition(name, fixture)));
        }
        return List.copyOf(exported);
    }

    private static SurfaceExecutionCaseDefinition toDefinition(String name, TopLevelGameTestFixture fixture) {
        BlockPos startSupport = fixture.startPos().relative(fixture.startSide());
        BlockPos goalSupport = fixture.goalPos().relative(fixture.goalSide());
        BlockPos min = minPos(fixture, startSupport, goalSupport);

        Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        for (TopLevelGameTestFixture.Placement placement : fixture.placements()) {
            blocks.put(placement.pos(), placement.state());
        }

        blocks.put(startSupport, Blocks.DISPENSER.defaultBlockState()
                .setValue(BlockStateProperties.FACING, fixture.startSide().getOpposite()));
        blocks.put(goalSupport, Blocks.DROPPER.defaultBlockState()
                .setValue(BlockStateProperties.FACING, fixture.goalSide().getOpposite()));

        List<SurfaceExecutionCaseDefinition.BlockEntry> entries = new ArrayList<>();
        blocks.entrySet().stream()
                .sorted(Map.Entry.<BlockPos, BlockState>comparingByKey((left, right) -> {
                    int compareY = Integer.compare(left.getY(), right.getY());
                    if (compareY != 0) {
                        return compareY;
                    }
                    int compareX = Integer.compare(left.getX(), right.getX());
                    if (compareX != 0) {
                        return compareX;
                    }
                    return Integer.compare(left.getZ(), right.getZ());
                }))
                .forEach(entry -> {
                    BlockPos relative = entry.getKey().subtract(min);
                    entries.add(new SurfaceExecutionCaseDefinition.BlockEntry(
                            relative.getX(),
                            relative.getY(),
                            relative.getZ(),
                            BuiltInRegistries.BLOCK.getKey(entry.getValue().getBlock()).toString(),
                            serializeProperties(entry.getValue())
                    ));
                });

        return new SurfaceExecutionCaseDefinition(
                1,
                name,
                toRelativeAnchor(fixture.startPos(), fixture.startSide(), min),
                toRelativeAnchor(fixture.goalPos(), fixture.goalSide(), min),
                entries
        );
    }

    private static SurfaceExecutionCaseDefinition.Anchor toRelativeAnchor(BlockPos pos, Direction side, BlockPos min) {
        BlockPos relative = pos.subtract(min);
        return new SurfaceExecutionCaseDefinition.Anchor(relative.getX(), relative.getY(), relative.getZ(), side);
    }

    private static BlockPos minPos(TopLevelGameTestFixture fixture, BlockPos startSupport, BlockPos goalSupport) {
        BlockPos min = min(fixture.startPos(), fixture.goalPos());
        min = min(min, startSupport);
        min = min(min, goalSupport);
        for (TopLevelGameTestFixture.Placement placement : fixture.placements()) {
            min = min(min, placement.pos());
        }
        return min;
    }

    private static BlockPos min(BlockPos left, BlockPos right) {
        return new BlockPos(
                Math.min(left.getX(), right.getX()),
                Math.min(left.getY(), right.getY()),
                Math.min(left.getZ(), right.getZ())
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
}
