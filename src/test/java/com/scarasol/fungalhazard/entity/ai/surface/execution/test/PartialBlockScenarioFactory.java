package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class PartialBlockScenarioFactory {

    private PartialBlockScenarioFactory() {
    }

    public static List<PartialBlockScenario> generateAll() {
        List<PartialBlockScenario> scenarios = new ArrayList<>();
        addSimpleScenarios(scenarios);
        addMixedScenarios(scenarios);
        addComplexScenarios(scenarios);
        return List.copyOf(scenarios);
    }

    private static void addSimpleScenarios(List<PartialBlockScenario> scenarios) {
        scenarios.add(scenario(
                "simple_slab_bottom_runway",
                PartialBlockScenarioComplexity.SIMPLE,
                "Bottom slabs as a low floor runway with no full-cube support.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(4, 1, 1), Direction.DOWN,
                builder -> floorStrip(builder, PartialBlockType.BOTTOM_SLAB, 0, 4, 0, 0),
                PartialBlockCoverageTag.BROAD_FLOOR_FACE
        ));
        scenarios.add(scenario(
                "simple_slab_top_lip",
                PartialBlockScenarioComplexity.SIMPLE,
                "Top slabs forming a raised lip and landing strip without full cubes.",
                new BlockPos(0, 1, 0), Direction.DOWN,
                new BlockPos(3, 1, 2), Direction.DOWN,
                builder -> {
                    floorStrip(builder, PartialBlockType.TOP_SLAB, 0, 3, 0, 0);
                    floorStrip(builder, PartialBlockType.TOP_SLAB, 2, 3, 0, 1);
                }
        ));
        scenarios.add(scenario(
                "simple_stair_east_ramp",
                PartialBlockScenarioComplexity.SIMPLE,
                "East-facing stairs building a stepped partial-block ramp.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(3, 2, 1), Direction.DOWN,
                builder -> {
                    builder.block(0, 0, 0, PartialBlockType.STAIR_EAST);
                    builder.block(1, 0, 0, PartialBlockType.STAIR_EAST);
                    builder.block(2, 1, 0, PartialBlockType.STAIR_EAST);
                    builder.block(3, 1, 0, PartialBlockType.STAIR_EAST);
                },
                PartialBlockCoverageTag.SURMOUNTABLE_BARRIER
        ));
        scenarios.add(scenario(
                "simple_stair_north_landing",
                PartialBlockScenarioComplexity.SIMPLE,
                "North-facing stairs arranged as a partial landing and lip.",
                new BlockPos(0, 1, 1), Direction.DOWN,
                new BlockPos(3, 2, -1), Direction.DOWN,
                builder -> {
                    builder.block(0, 0, 0, PartialBlockType.STAIR_NORTH);
                    builder.block(1, 0, 0, PartialBlockType.STAIR_NORTH);
                    builder.block(2, 1, 0, PartialBlockType.STAIR_NORTH);
                    builder.block(3, 1, 0, PartialBlockType.STAIR_NORTH);
                },
                PartialBlockCoverageTag.SURMOUNTABLE_BARRIER
        ));
        scenarios.add(scenario(
                "simple_trapdoor_floor_bridge",
                PartialBlockScenarioComplexity.SIMPLE,
                "Floor trapdoors as a thin bridge with no full-block assistance.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(4, 1, 1), Direction.DOWN,
                builder -> floorStrip(builder, PartialBlockType.TRAPDOOR_FLOOR, 0, 4, 0, 0),
                PartialBlockCoverageTag.BROAD_FLOOR_FACE
        ));
        scenarios.add(scenario(
                "simple_trapdoor_ceiling_lane",
                PartialBlockScenarioComplexity.SIMPLE,
                "Ceiling trapdoors providing a broad upper face that should be considered explicitly.",
                new BlockPos(0, 1, 0), Direction.UP,
                new BlockPos(4, 1, 2), Direction.UP,
                builder -> ceilingStrip(builder, PartialBlockType.TRAPDOOR_CEILING, 0, 4, 2, 0),
                PartialBlockCoverageTag.BROAD_CEILING_FACE
        ));
        scenarios.add(scenario(
                "simple_trapdoor_wall_panel",
                PartialBlockScenarioComplexity.SIMPLE,
                "Wall-mounted trapdoors creating a thin north wall panel.",
                new BlockPos(0, 1, 1), Direction.NORTH,
                new BlockPos(3, 2, 1), Direction.NORTH,
                builder -> wallNorth(builder, PartialBlockType.TRAPDOOR_WALL_NORTH, 0, 3, 0, 2, 0),
                PartialBlockCoverageTag.BROAD_WALL_FACE
        ));
        scenarios.add(scenario(
                "simple_fence_spine_lane",
                PartialBlockScenarioComplexity.SIMPLE,
                "Fence posts making a narrow spine lane without any full blocks.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(4, 1, 1), Direction.DOWN,
                builder -> floorStrip(builder, PartialBlockType.FENCE_CROSS, 0, 4, 0, 0),
                PartialBlockCoverageTag.SURMOUNTABLE_BARRIER
        ));
        scenarios.add(scenario(
                "simple_fence_cluster_ring",
                PartialBlockScenarioComplexity.SIMPLE,
                "Fence cluster ring that stresses thin tall collision islands.",
                new BlockPos(0, 1, 0), Direction.DOWN,
                new BlockPos(2, 1, 2), Direction.DOWN,
                builder -> {
                    builder.block(0, 0, 0, PartialBlockType.FENCE_CROSS);
                    builder.block(1, 0, 0, PartialBlockType.FENCE_CROSS);
                    builder.block(2, 0, 0, PartialBlockType.FENCE_CROSS);
                    builder.block(0, 0, 2, PartialBlockType.FENCE_CROSS);
                    builder.block(1, 0, 2, PartialBlockType.FENCE_CROSS);
                    builder.block(2, 0, 2, PartialBlockType.FENCE_CROSS);
                }
        ));
        scenarios.add(scenario(
                "simple_fence_surmount_barrier",
                PartialBlockScenarioComplexity.SIMPLE,
                "A single fence barrier that should be treated as a surmountable obstacle, not a hard stop.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(4, 1, 1), Direction.DOWN,
                builder -> {
                    floorStrip(builder, PartialBlockType.FENCE_CROSS, 0, 4, 0, 0);
                    builder.block(2, 1, 0, PartialBlockType.FENCE_CROSS);
                },
                PartialBlockCoverageTag.SURMOUNTABLE_BARRIER
        ));
        scenarios.add(scenario(
                "simple_iron_bars_screen_lane",
                PartialBlockScenarioComplexity.SIMPLE,
                "Iron bars in a straight lane to represent thin cross-section screens.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(4, 1, 1), Direction.DOWN,
                builder -> floorStrip(builder, PartialBlockType.IRON_BARS_EW, 0, 4, 0, 0),
                PartialBlockCoverageTag.NARROW_SUPPORT_REJECTION
        ));
        scenarios.add(scenario(
                "simple_iron_bars_wall_screen",
                PartialBlockScenarioComplexity.SIMPLE,
                "Iron bars stacked into a vertical screen without full cubes.",
                new BlockPos(0, 1, 1), Direction.NORTH,
                new BlockPos(3, 2, 1), Direction.NORTH,
                builder -> wallNorth(builder, PartialBlockType.IRON_BARS_EW, 0, 3, 0, 2, 0)
        ));
        scenarios.add(negativeScenario(
                "negative_slab_split_level_false_runway",
                PartialBlockScenarioComplexity.SIMPLE,
                "Split-level slab lane with an abrupt unsupported lip that should not count as a clean runway.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(4, 1, 1), Direction.DOWN,
                builder -> {
                    floorStrip(builder, PartialBlockType.BOTTOM_SLAB, 0, 1, 0, 0);
                    floorStrip(builder, PartialBlockType.TOP_SLAB, 3, 4, 0, 0);
                },
                PartialBlockCoverageTag.DISCONTINUOUS_SUPPORT_REJECTION
        ));
        scenarios.add(negativeScenario(
                "negative_trapdoor_thin_edge_tunnel",
                PartialBlockScenarioComplexity.SIMPLE,
                "Trapdoor floor and ceiling create a thin-edged tunnel that should not be treated as a stable channel.",
                new BlockPos(0, 1, 0), Direction.DOWN,
                new BlockPos(4, 1, 2), Direction.UP,
                builder -> {
                    floorStrip(builder, PartialBlockType.TRAPDOOR_FLOOR, 0, 4, 0, 0);
                    ceilingStrip(builder, PartialBlockType.TRAPDOOR_CEILING, 0, 4, 1, 0);
                },
                PartialBlockCoverageTag.BROAD_FLOOR_FACE,
                PartialBlockCoverageTag.BROAD_CEILING_FACE,
                PartialBlockCoverageTag.NARROW_SUPPORT_REJECTION
        ));
        scenarios.add(negativeScenario(
                "negative_iron_bars_false_floor_lane",
                PartialBlockScenarioComplexity.SIMPLE,
                "Iron bars laid into a lane should not be upgraded into a stable floor walkway.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(4, 1, 1), Direction.DOWN,
                builder -> floorStrip(builder, PartialBlockType.IRON_BARS_EW, 0, 4, 0, 0),
                PartialBlockCoverageTag.NARROW_SUPPORT_REJECTION
        ));
    }

    private static void addMixedScenarios(List<PartialBlockScenario> scenarios) {
        scenarios.add(scenario(
                "mixed_full_slab_floor_transition",
                PartialBlockScenarioComplexity.MIXED,
                "Full-cube floor transitioning onto a bottom-slab strip.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(5, 1, 1), Direction.DOWN,
                builder -> {
                    floorStrip(builder, PartialBlockType.FULL_BLOCK, 0, 2, 0, 0);
                    floorStrip(builder, PartialBlockType.BOTTOM_SLAB, 3, 5, 0, 0);
                },
                PartialBlockCoverageTag.BROAD_FLOOR_FACE
        ));
        scenarios.add(scenario(
                "mixed_full_top_slab_wall_lip",
                PartialBlockScenarioComplexity.MIXED,
                "Full wall with a top-slab lip forming a mixed ledge.",
                new BlockPos(0, 1, 1), Direction.NORTH,
                new BlockPos(4, 2, 1), Direction.NORTH,
                builder -> {
                    wallNorth(builder, PartialBlockType.FULL_BLOCK, 0, 2, 0, 2, 0);
                    wallNorth(builder, PartialBlockType.TOP_SLAB, 3, 4, 0, 2, 0);
                }
        ));
        scenarios.add(scenario(
                "mixed_full_stair_floor_ramp",
                PartialBlockScenarioComplexity.MIXED,
                "Full floor that climbs into an east-facing stair ramp.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(5, 2, 1), Direction.DOWN,
                builder -> {
                    floorStrip(builder, PartialBlockType.FULL_BLOCK, 0, 2, 0, 0);
                    builder.block(3, 0, 0, PartialBlockType.STAIR_EAST);
                    builder.block(4, 0, 0, PartialBlockType.STAIR_EAST);
                    builder.block(5, 1, 0, PartialBlockType.STAIR_EAST);
                },
                PartialBlockCoverageTag.SURMOUNTABLE_BARRIER
        ));
        scenarios.add(scenario(
                "mixed_full_stair_wall_buttress",
                PartialBlockScenarioComplexity.MIXED,
                "Full cubes with north-facing stairs inset as a wall buttress.",
                new BlockPos(0, 1, 1), Direction.NORTH,
                new BlockPos(5, 2, 1), Direction.NORTH,
                builder -> {
                    wallNorth(builder, PartialBlockType.FULL_BLOCK, 0, 2, 0, 2, 0);
                    builder.block(3, 0, 0, PartialBlockType.STAIR_NORTH);
                    builder.block(4, 1, 0, PartialBlockType.STAIR_NORTH);
                    builder.block(5, 1, 0, PartialBlockType.STAIR_NORTH);
                },
                PartialBlockCoverageTag.SURMOUNTABLE_BARRIER
        ));
        scenarios.add(scenario(
                "mixed_full_trapdoor_floor_lip",
                PartialBlockScenarioComplexity.MIXED,
                "Full cubes leading into a floor-trapdoor lip and thin landing.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(5, 1, 1), Direction.DOWN,
                builder -> {
                    floorStrip(builder, PartialBlockType.FULL_BLOCK, 0, 2, 0, 0);
                    floorStrip(builder, PartialBlockType.TRAPDOOR_FLOOR, 3, 5, 0, 0);
                },
                PartialBlockCoverageTag.BROAD_FLOOR_FACE
        ));
        scenarios.add(scenario(
                "mixed_full_trapdoor_ceiling_pocket",
                PartialBlockScenarioComplexity.MIXED,
                "Full cubes below a ceiling trapdoor pocket.",
                new BlockPos(0, 1, 0), Direction.UP,
                new BlockPos(4, 1, 2), Direction.UP,
                builder -> {
                    ceilingStrip(builder, PartialBlockType.FULL_BLOCK, 0, 2, 2, 0);
                    ceilingStrip(builder, PartialBlockType.TRAPDOOR_CEILING, 3, 4, 2, 0);
                },
                PartialBlockCoverageTag.BROAD_CEILING_FACE
        ));
        scenarios.add(scenario(
                "mixed_full_fence_floor_island",
                PartialBlockScenarioComplexity.MIXED,
                "Full floor with fence islands interrupting the support lane.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(5, 1, 1), Direction.DOWN,
                builder -> {
                    floorStrip(builder, PartialBlockType.FULL_BLOCK, 0, 5, 0, 0);
                    builder.block(2, 1, 0, PartialBlockType.FENCE_CROSS);
                    builder.block(4, 1, 0, PartialBlockType.FENCE_CROSS);
                },
                PartialBlockCoverageTag.SURMOUNTABLE_BARRIER
        ));
        scenarios.add(scenario(
                "mixed_full_fence_wall_rib",
                PartialBlockScenarioComplexity.MIXED,
                "Full wall ribbed with fence columns.",
                new BlockPos(0, 1, 1), Direction.NORTH,
                new BlockPos(4, 2, 1), Direction.NORTH,
                builder -> {
                    wallNorth(builder, PartialBlockType.FULL_BLOCK, 0, 4, 0, 2, 0);
                    column(builder, PartialBlockType.FENCE_CROSS, 1, 0, 0, 1);
                    column(builder, PartialBlockType.FENCE_CROSS, 3, 0, 1, 2);
                },
                PartialBlockCoverageTag.SURMOUNTABLE_BARRIER
        ));
        scenarios.add(scenario(
                "mixed_full_iron_bars_floor_channel",
                PartialBlockScenarioComplexity.MIXED,
                "Full floor crossed by iron-bars channels.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(5, 1, 1), Direction.DOWN,
                builder -> {
                    floorStrip(builder, PartialBlockType.FULL_BLOCK, 0, 5, 0, 0);
                    builder.block(1, 1, 0, PartialBlockType.IRON_BARS_POST);
                    builder.block(3, 1, 0, PartialBlockType.IRON_BARS_POST);
                    builder.block(5, 1, 0, PartialBlockType.IRON_BARS_POST);
                }
        ));
        scenarios.add(scenario(
                "mixed_full_iron_bars_wall_screen",
                PartialBlockScenarioComplexity.MIXED,
                "Full wall broken up by iron-bars screen sections.",
                new BlockPos(0, 1, 1), Direction.NORTH,
                new BlockPos(5, 2, 1), Direction.NORTH,
                builder -> {
                    wallNorth(builder, PartialBlockType.FULL_BLOCK, 0, 2, 0, 2, 0);
                    wallNorth(builder, PartialBlockType.IRON_BARS_EW, 3, 5, 0, 2, 0);
                }
        ));
        scenarios.add(negativeScenario(
                "negative_stair_capped_ramp",
                PartialBlockScenarioComplexity.MIXED,
                "A stair ramp capped by full cubes should be treated as blocked rather than climbable.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(5, 2, 1), Direction.DOWN,
                builder -> {
                    floorStrip(builder, PartialBlockType.FULL_BLOCK, 0, 2, 0, 0);
                    builder.block(3, 0, 0, PartialBlockType.STAIR_EAST);
                    builder.block(4, 1, 0, PartialBlockType.STAIR_EAST);
                    builder.block(4, 2, 0, PartialBlockType.FULL_BLOCK);
                    builder.block(5, 2, 0, PartialBlockType.FULL_BLOCK);
                },
                PartialBlockCoverageTag.SURMOUNTABLE_BARRIER,
                PartialBlockCoverageTag.CAPPED_SURMOUNT_REJECTION
        ));
        scenarios.add(negativeScenario(
                "negative_fence_surmount_capped_barrier",
                PartialBlockScenarioComplexity.MIXED,
                "A fence barrier under a low full-block cap should not be treated as a surmountable obstacle.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(5, 1, 1), Direction.DOWN,
                builder -> {
                    floorStrip(builder, PartialBlockType.FULL_BLOCK, 0, 5, 0, 0);
                    builder.block(3, 1, 0, PartialBlockType.FENCE_CROSS);
                    builder.block(3, 2, 0, PartialBlockType.FULL_BLOCK);
                },
                PartialBlockCoverageTag.SURMOUNTABLE_BARRIER,
                PartialBlockCoverageTag.CAPPED_SURMOUNT_REJECTION
        ));
        scenarios.add(negativeScenario(
                "negative_trapdoor_wall_false_corridor",
                PartialBlockScenarioComplexity.MIXED,
                "Wall trapdoors backed by full cubes form a thin false corridor that should be rejected.",
                new BlockPos(0, 1, 1), Direction.NORTH,
                new BlockPos(4, 2, 1), Direction.NORTH,
                builder -> {
                    wallNorth(builder, PartialBlockType.FULL_BLOCK, 0, 4, 0, 2, 0);
                    wallNorth(builder, PartialBlockType.TRAPDOOR_WALL_NORTH, 1, 3, 0, 2, 1);
                },
                PartialBlockCoverageTag.BROAD_WALL_FACE,
                PartialBlockCoverageTag.NARROW_SUPPORT_REJECTION
        ));
    }

    private static void addComplexScenarios(List<PartialBlockScenario> scenarios) {
        scenarios.add(scenario(
                "complex_full_slab_corner_stack",
                PartialBlockScenarioComplexity.COMPLEX,
                "Full cubes and slabs wrapping an outer corner with layered heights.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(4, 2, 2), Direction.NORTH,
                builder -> {
                    floorPad(builder, PartialBlockType.FULL_BLOCK, 0, 2, 0, 1, 0);
                    floorPad(builder, PartialBlockType.BOTTOM_SLAB, 2, 4, 1, 2, 0);
                    wallNorth(builder, PartialBlockType.TOP_SLAB, 2, 4, 0, 2, 2);
                }
        ));
        scenarios.add(scenario(
                "complex_full_stair_switchback",
                PartialBlockScenarioComplexity.COMPLEX,
                "Stairs embedded into full cubes to create a switchback ramp.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(5, 3, 2), Direction.DOWN,
                builder -> {
                    floorStrip(builder, PartialBlockType.FULL_BLOCK, 0, 2, 0, 0);
                    builder.block(2, 1, 0, PartialBlockType.STAIR_EAST);
                    builder.block(3, 1, 0, PartialBlockType.STAIR_EAST);
                    builder.block(4, 2, 1, PartialBlockType.STAIR_NORTH);
                    builder.block(5, 2, 1, PartialBlockType.STAIR_NORTH);
                    floorStrip(builder, PartialBlockType.FULL_BLOCK, 3, 5, 2, 2);
                }
        ));
        scenarios.add(scenario(
                "complex_full_trapdoor_ceiling_pocket",
                PartialBlockScenarioComplexity.COMPLEX,
                "Trapdoor ceiling pockets woven into a full-cube overhang.",
                new BlockPos(0, 1, 0), Direction.UP,
                new BlockPos(5, 1, 2), Direction.UP,
                builder -> {
                    ceilingStrip(builder, PartialBlockType.FULL_BLOCK, 0, 5, 2, 0);
                    ceilingStrip(builder, PartialBlockType.TRAPDOOR_CEILING, 2, 4, 2, 1);
                    wallNorth(builder, PartialBlockType.TRAPDOOR_WALL_NORTH, 1, 4, 0, 2, 2);
                },
                PartialBlockCoverageTag.BROAD_CEILING_FACE,
                PartialBlockCoverageTag.BROAD_WALL_FACE
        ));
        scenarios.add(scenario(
                "complex_full_fence_rib_corridor",
                PartialBlockScenarioComplexity.COMPLEX,
                "Fence ribs and full cubes forming a segmented corridor.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(5, 1, 2), Direction.DOWN,
                builder -> {
                    floorPad(builder, PartialBlockType.FULL_BLOCK, 0, 5, 0, 2, 0);
                    column(builder, PartialBlockType.FENCE_CROSS, 1, 1, 0, 1);
                    column(builder, PartialBlockType.FENCE_CROSS, 3, 1, 0, 1);
                    column(builder, PartialBlockType.FENCE_CROSS, 5, 1, 0, 1);
                },
                PartialBlockCoverageTag.SURMOUNTABLE_BARRIER
        ));
        scenarios.add(scenario(
                "complex_full_bars_screen_wrap",
                PartialBlockScenarioComplexity.COMPLEX,
                "Iron bars wrapping around full cubes as thin screens and gates.",
                new BlockPos(0, 1, 1), Direction.NORTH,
                new BlockPos(5, 2, 1), Direction.NORTH,
                builder -> {
                    floorPad(builder, PartialBlockType.FULL_BLOCK, 0, 5, 0, 1, 0);
                    wallNorth(builder, PartialBlockType.IRON_BARS_EW, 0, 5, 0, 2, 2);
                    builder.block(2, 1, 1, PartialBlockType.IRON_BARS_POST);
                    builder.block(4, 1, 1, PartialBlockType.IRON_BARS_POST);
                }
        ));
        scenarios.add(scenario(
                "complex_slab_stair_full_corner",
                PartialBlockScenarioComplexity.COMPLEX,
                "Bottom slabs and stairs join full cubes around a stepped corner.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(5, 2, 2), Direction.NORTH,
                builder -> {
                    floorStrip(builder, PartialBlockType.FULL_BLOCK, 0, 2, 0, 0);
                    floorStrip(builder, PartialBlockType.BOTTOM_SLAB, 2, 4, 0, 1);
                    builder.block(4, 0, 1, PartialBlockType.STAIR_NORTH);
                    builder.block(5, 1, 1, PartialBlockType.STAIR_NORTH);
                    wallNorth(builder, PartialBlockType.FULL_BLOCK, 3, 5, 0, 2, 2);
                }
        ));
        scenarios.add(scenario(
                "complex_slab_trapdoor_full_ceiling_lane",
                PartialBlockScenarioComplexity.COMPLEX,
                "Slabs and ceiling trapdoors combined with full cubes in a narrow lane.",
                new BlockPos(0, 1, 0), Direction.DOWN,
                new BlockPos(5, 1, 2), Direction.UP,
                builder -> {
                    floorStrip(builder, PartialBlockType.BOTTOM_SLAB, 0, 2, 0, 0);
                    floorStrip(builder, PartialBlockType.FULL_BLOCK, 2, 5, 0, 0);
                    ceilingStrip(builder, PartialBlockType.TRAPDOOR_CEILING, 1, 4, 2, 0);
                    wallNorth(builder, PartialBlockType.FULL_BLOCK, 4, 5, 0, 2, 2);
                }
        ));
        scenarios.add(scenario(
                "complex_stair_fence_full_buttress",
                PartialBlockScenarioComplexity.COMPLEX,
                "Stairs braced by fence posts against a full-cube buttress.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(5, 2, 2), Direction.DOWN,
                builder -> {
                    floorStrip(builder, PartialBlockType.FULL_BLOCK, 0, 2, 0, 0);
                    builder.block(2, 1, 0, PartialBlockType.FENCE_CROSS);
                    builder.block(3, 0, 0, PartialBlockType.STAIR_EAST);
                    builder.block(4, 1, 0, PartialBlockType.STAIR_EAST);
                    builder.block(5, 1, 1, PartialBlockType.FENCE_CROSS);
                    wallNorth(builder, PartialBlockType.FULL_BLOCK, 3, 5, 0, 2, 2);
                }
        ));
        scenarios.add(scenario(
                "complex_trapdoor_bars_full_inner_pocket",
                PartialBlockScenarioComplexity.COMPLEX,
                "Wall trapdoors and iron bars shaping a thin inner pocket against full cubes.",
                new BlockPos(0, 1, 1), Direction.NORTH,
                new BlockPos(5, 2, 1), Direction.NORTH,
                builder -> {
                    wallNorth(builder, PartialBlockType.FULL_BLOCK, 0, 5, 0, 2, 2);
                    wallNorth(builder, PartialBlockType.TRAPDOOR_WALL_NORTH, 1, 2, 0, 2, 1);
                    wallNorth(builder, PartialBlockType.IRON_BARS_EW, 3, 4, 0, 2, 1);
                    floorStrip(builder, PartialBlockType.FULL_BLOCK, 0, 5, 0, 0);
                },
                PartialBlockCoverageTag.BROAD_WALL_FACE
        ));
        scenarios.add(scenario(
                "complex_fence_bars_full_channel",
                PartialBlockScenarioComplexity.COMPLEX,
                "Fence and iron-bar channels segmented by full-cube islands.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(5, 1, 2), Direction.DOWN,
                builder -> {
                    floorPad(builder, PartialBlockType.FULL_BLOCK, 0, 5, 0, 2, 0);
                    builder.block(1, 1, 0, PartialBlockType.FENCE_CROSS);
                    builder.block(2, 1, 1, PartialBlockType.IRON_BARS_POST);
                    builder.block(3, 1, 0, PartialBlockType.FENCE_CROSS);
                    builder.block(4, 1, 1, PartialBlockType.IRON_BARS_POST);
                },
                PartialBlockCoverageTag.SURMOUNTABLE_BARRIER
        ));
        scenarios.add(scenario(
                "complex_slab_fence_bars_full_bridge",
                PartialBlockScenarioComplexity.COMPLEX,
                "Slabs, fences, and iron bars all appear over a full-block bridge spine.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(6, 1, 2), Direction.DOWN,
                builder -> {
                    floorStrip(builder, PartialBlockType.FULL_BLOCK, 0, 6, 0, 0);
                    floorStrip(builder, PartialBlockType.BOTTOM_SLAB, 1, 2, 0, 1);
                    builder.block(3, 1, 0, PartialBlockType.FENCE_CROSS);
                    builder.block(4, 1, 1, PartialBlockType.IRON_BARS_POST);
                    floorStrip(builder, PartialBlockType.TOP_SLAB, 5, 6, 0, 1);
                }
        ));
        scenarios.add(scenario(
                "complex_stair_trapdoor_full_u_turn",
                PartialBlockScenarioComplexity.COMPLEX,
                "Stairs and trapdoors wrap a full-cube U-turn with floor and wall elements.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(5, 2, 2), Direction.NORTH,
                builder -> {
                    floorPad(builder, PartialBlockType.FULL_BLOCK, 0, 3, 0, 1, 0);
                    builder.block(3, 0, 1, PartialBlockType.STAIR_NORTH);
                    builder.block(4, 1, 1, PartialBlockType.STAIR_NORTH);
                    wallNorth(builder, PartialBlockType.TRAPDOOR_WALL_NORTH, 2, 5, 0, 2, 2);
                    floorStrip(builder, PartialBlockType.TRAPDOOR_FLOOR, 3, 5, 0, 2);
                },
                PartialBlockCoverageTag.BROAD_WALL_FACE,
                PartialBlockCoverageTag.BROAD_FLOOR_FACE
        ));
        scenarios.add(scenario(
                "complex_slab_stair_trapdoor_full_stack",
                PartialBlockScenarioComplexity.COMPLEX,
                "Slabs, stairs, and trapdoors stack against full cubes across floor and wall.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(6, 2, 2), Direction.NORTH,
                builder -> {
                    floorStrip(builder, PartialBlockType.FULL_BLOCK, 0, 2, 0, 0);
                    floorStrip(builder, PartialBlockType.BOTTOM_SLAB, 2, 4, 0, 1);
                    builder.block(4, 0, 1, PartialBlockType.STAIR_EAST);
                    builder.block(5, 1, 1, PartialBlockType.STAIR_EAST);
                    wallNorth(builder, PartialBlockType.TRAPDOOR_WALL_NORTH, 4, 6, 0, 2, 2);
                    ceilingStrip(builder, PartialBlockType.FULL_BLOCK, 3, 6, 2, 1);
                },
                PartialBlockCoverageTag.SURMOUNTABLE_BARRIER,
                PartialBlockCoverageTag.BROAD_WALL_FACE
        ));
        scenarios.add(scenario(
                "complex_fence_trapdoor_bars_full_shaft",
                PartialBlockScenarioComplexity.COMPLEX,
                "Fence posts, trapdoors, and iron bars crowd a full-cube shaft.",
                new BlockPos(0, 1, 0), Direction.NORTH,
                new BlockPos(4, 2, 2), Direction.UP,
                builder -> {
                    floorPad(builder, PartialBlockType.FULL_BLOCK, 0, 4, 0, 2, 0);
                    column(builder, PartialBlockType.FENCE_CROSS, 1, 1, 0, 1);
                    wallNorth(builder, PartialBlockType.TRAPDOOR_WALL_NORTH, 2, 3, 0, 2, 2);
                    builder.block(4, 1, 1, PartialBlockType.IRON_BARS_POST);
                    ceilingStrip(builder, PartialBlockType.FULL_BLOCK, 0, 4, 2, 2);
                },
                PartialBlockCoverageTag.SURMOUNTABLE_BARRIER,
                PartialBlockCoverageTag.BROAD_WALL_FACE
        ));
        scenarios.add(scenario(
                "complex_all_families_full_atrium",
                PartialBlockScenarioComplexity.COMPLEX,
                "All target partial families mixed with full cubes in one atrium layout.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(7, 2, 3), Direction.NORTH,
                builder -> {
                    floorPad(builder, PartialBlockType.FULL_BLOCK, 0, 7, 0, 3, 0);
                    floorStrip(builder, PartialBlockType.BOTTOM_SLAB, 1, 2, 0, 1);
                    builder.block(3, 0, 1, PartialBlockType.STAIR_NORTH);
                    builder.block(4, 1, 1, PartialBlockType.STAIR_NORTH);
                    floorStrip(builder, PartialBlockType.TRAPDOOR_FLOOR, 5, 6, 0, 1);
                    builder.block(2, 1, 2, PartialBlockType.FENCE_CROSS);
                    wallNorth(builder, PartialBlockType.IRON_BARS_EW, 4, 6, 0, 2, 3);
                    wallNorth(builder, PartialBlockType.TRAPDOOR_WALL_NORTH, 0, 1, 0, 2, 3);
                    ceilingStrip(builder, PartialBlockType.FULL_BLOCK, 3, 7, 2, 2);
                },
                PartialBlockCoverageTag.BROAD_FLOOR_FACE,
                PartialBlockCoverageTag.BROAD_WALL_FACE,
                PartialBlockCoverageTag.SURMOUNTABLE_BARRIER
        ));
        scenarios.add(negativeScenario(
                "negative_slab_stair_full_choke",
                PartialBlockScenarioComplexity.COMPLEX,
                "Slabs and stairs backed by full cubes collapse into a choke that should fail execution.",
                new BlockPos(0, 1, -1), Direction.DOWN,
                new BlockPos(6, 2, 2), Direction.NORTH,
                builder -> {
                    floorStrip(builder, PartialBlockType.FULL_BLOCK, 0, 2, 0, 0);
                    floorStrip(builder, PartialBlockType.BOTTOM_SLAB, 2, 4, 0, 1);
                    builder.block(4, 0, 1, PartialBlockType.STAIR_EAST);
                    builder.block(5, 1, 1, PartialBlockType.STAIR_EAST);
                    builder.block(5, 2, 1, PartialBlockType.FULL_BLOCK);
                    wallNorth(builder, PartialBlockType.FULL_BLOCK, 4, 6, 0, 2, 2);
                },
                PartialBlockCoverageTag.SURMOUNTABLE_BARRIER,
                PartialBlockCoverageTag.CAPPED_SURMOUNT_REJECTION
        ));
        scenarios.add(negativeScenario(
                "negative_fence_bars_capped_shaft",
                PartialBlockScenarioComplexity.COMPLEX,
                "Fence surmount and iron-bar squeeze combined under a cap should stay blocked.",
                new BlockPos(0, 1, 0), Direction.DOWN,
                new BlockPos(4, 1, 2), Direction.DOWN,
                builder -> {
                    floorPad(builder, PartialBlockType.FULL_BLOCK, 0, 4, 0, 2, 0);
                    builder.block(1, 1, 1, PartialBlockType.FENCE_CROSS);
                    builder.block(2, 1, 1, PartialBlockType.IRON_BARS_POST);
                    builder.block(1, 2, 1, PartialBlockType.FULL_BLOCK);
                    builder.block(2, 2, 1, PartialBlockType.FULL_BLOCK);
                },
                PartialBlockCoverageTag.SURMOUNTABLE_BARRIER,
                PartialBlockCoverageTag.CAPPED_SURMOUNT_REJECTION
        ));
        scenarios.add(negativeScenario(
                "negative_all_partials_overconstrained_atrium",
                PartialBlockScenarioComplexity.COMPLEX,
                "All partial families plus full cubes packed into an overconstrained atrium should be a negative case.",
                new BlockPos(0, 1, 0), Direction.DOWN,
                new BlockPos(7, 2, 3), Direction.NORTH,
                builder -> {
                    floorPad(builder, PartialBlockType.FULL_BLOCK, 0, 7, 0, 3, 0);
                    floorStrip(builder, PartialBlockType.BOTTOM_SLAB, 1, 2, 0, 1);
                    builder.block(3, 0, 1, PartialBlockType.STAIR_NORTH);
                    floorStrip(builder, PartialBlockType.TRAPDOOR_FLOOR, 4, 5, 0, 1);
                    builder.block(2, 1, 2, PartialBlockType.FENCE_CROSS);
                    wallNorth(builder, PartialBlockType.IRON_BARS_EW, 4, 6, 0, 2, 3);
                    wallNorth(builder, PartialBlockType.TRAPDOOR_WALL_NORTH, 0, 1, 0, 2, 3);
                    ceilingStrip(builder, PartialBlockType.FULL_BLOCK, 1, 6, 2, 1);
                    builder.block(3, 2, 2, PartialBlockType.FULL_BLOCK);
                },
                PartialBlockCoverageTag.BROAD_FLOOR_FACE,
                PartialBlockCoverageTag.BROAD_WALL_FACE,
                PartialBlockCoverageTag.NARROW_SUPPORT_REJECTION,
                PartialBlockCoverageTag.SURMOUNTABLE_BARRIER,
                PartialBlockCoverageTag.CAPPED_SURMOUNT_REJECTION
        ));
    }

    private static PartialBlockScenario scenario(String name,
                                                 PartialBlockScenarioComplexity complexity,
                                                 String intent,
                                                 BlockPos startPos,
                                                 Direction startSide,
                                                 BlockPos goalPos,
                                                 Direction goalSide,
                                                 Consumer<ShapeGridWorldView.Builder> consumer,
                                                 PartialBlockCoverageTag... coverageTags) {
        return scenario(
                name,
                complexity,
                PartialBlockExpectation.POSITIVE,
                intent,
                startPos,
                startSide,
                goalPos,
                goalSide,
                consumer,
                coverageTags
        );
    }

    private static PartialBlockScenario negativeScenario(String name,
                                                         PartialBlockScenarioComplexity complexity,
                                                         String intent,
                                                         BlockPos startPos,
                                                         Direction startSide,
                                                         BlockPos goalPos,
                                                         Direction goalSide,
                                                         Consumer<ShapeGridWorldView.Builder> consumer,
                                                         PartialBlockCoverageTag... coverageTags) {
        return scenario(
                name,
                complexity,
                PartialBlockExpectation.NEGATIVE,
                intent,
                startPos,
                startSide,
                goalPos,
                goalSide,
                consumer,
                coverageTags
        );
    }

    private static PartialBlockScenario scenario(String name,
                                                 PartialBlockScenarioComplexity complexity,
                                                 PartialBlockExpectation expectation,
                                                 String intent,
                                                 BlockPos startPos,
                                                 Direction startSide,
                                                 BlockPos goalPos,
                                                 Direction goalSide,
                                                 Consumer<ShapeGridWorldView.Builder> consumer,
                                                 PartialBlockCoverageTag... coverageTags) {
        ShapeGridWorldView.Builder builder = ShapeGridWorldView.builder();
        consumer.accept(builder);
        return PartialBlockScenario.create(
                name,
                complexity,
                expectation,
                intent,
                builder.build(),
                startPos,
                startSide,
                goalPos,
                goalSide,
                coverageTags
        );
    }

    private static void floorStrip(ShapeGridWorldView.Builder builder,
                                   PartialBlockType type,
                                   int minX,
                                   int maxX,
                                   int y,
                                   int z) {
        builder.fill(minX, y, z, maxX, y, z, type);
    }

    private static void floorPad(ShapeGridWorldView.Builder builder,
                                 PartialBlockType type,
                                 int minX,
                                 int maxX,
                                 int minZ,
                                 int maxZ,
                                 int y) {
        builder.fill(minX, y, minZ, maxX, y, maxZ, type);
    }

    private static void wallNorth(ShapeGridWorldView.Builder builder,
                                  PartialBlockType type,
                                  int minX,
                                  int maxX,
                                  int minY,
                                  int maxY,
                                  int z) {
        builder.fill(minX, minY, z, maxX, maxY, z, type);
    }

    private static void ceilingStrip(ShapeGridWorldView.Builder builder,
                                     PartialBlockType type,
                                     int minX,
                                     int maxX,
                                     int y,
                                     int z) {
        builder.fill(minX, y, z, maxX, y, z, type);
    }

    private static void column(ShapeGridWorldView.Builder builder,
                               PartialBlockType type,
                               int x,
                               int z,
                               int minY,
                               int maxY) {
        builder.fill(x, minY, z, x, maxY, z, type);
    }
}
