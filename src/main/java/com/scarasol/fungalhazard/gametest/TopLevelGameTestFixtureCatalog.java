package com.scarasol.fungalhazard.gametest;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionScenario;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionScenarioCatalog;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class TopLevelGameTestFixtureCatalog {

    private TopLevelGameTestFixtureCatalog() {
    }

    static Map<String, TopLevelGameTestFixture> createV1Fixtures() {
        Map<String, TopLevelGameTestFixture> fixtures = new LinkedHashMap<>();
        fixtures.put("top_straight_floor_lane", straightFloorLane());
        fixtures.put("top_floor_to_wall_transition", floorToWallTransition());
        fixtures.put("top_floor_to_wall_balanced", floorToWallFixture("top_floor_to_wall_balanced", 5, 4, 3));
        fixtures.put("top_floor_to_wall_short_wide", floorToWallFixture("top_floor_to_wall_short_wide", 5, 4, 4));
        fixtures.put("top_floor_to_wall_tall_balanced", floorToWallFixture("top_floor_to_wall_tall_balanced", 6, 6, 3));
        fixtures.put("top_floor_to_wall_wide", floorToWallWide());
        fixtures.put("top_floor_to_wall_long_narrow", floorToWallLongNarrow());
        fixtures.put("top_floor_to_wall_maximal", floorToWallMaximal());
        fixtures.put("top_floor_to_wall_tall_tight", floorToWallTallTight());
        fixtures.put("top_wall_to_ceiling_transition", wallToCeilingTransition());
        fixtures.put("top_wall_to_ceiling_balanced", wallToCeilingFixture("top_wall_to_ceiling_balanced", 5, 4, 3));
        fixtures.put("top_wall_to_ceiling_short_wide", wallToCeilingFixture("top_wall_to_ceiling_short_wide", 5, 4, 4));
        fixtures.put("top_wall_to_ceiling_tall_balanced", wallToCeilingFixture("top_wall_to_ceiling_tall_balanced", 6, 5, 3));
        fixtures.put("top_wall_to_ceiling_wide", wallToCeilingWide());
        fixtures.put("top_wall_to_ceiling_long_narrow", wallToCeilingLongNarrow());
        fixtures.put("top_wall_to_ceiling_maximal", wallToCeilingMaximal());
        fixtures.put("top_wall_traverse_lane", wallTraverseLane());
        fixtures.put("top_wall_traverse_square_mid", wallTraverseFixture("top_wall_traverse_square_mid", 7, 7));
        fixtures.put("top_wall_traverse_tall_narrow", wallTraverseFixture("top_wall_traverse_tall_narrow", 8, 4));
        fixtures.put("top_wall_traverse_tall_long", wallTraverseTallLong());
        fixtures.put("top_wall_traverse_wide_short", wallTraverseWideShort());
        fixtures.put("top_outer_corner_wrap", outerCornerWrap());
        fixtures.put("top_partial_slab_lane", partialSlabLane());
        fixtures.put("top_partial_slab_lip", partialSlabLip());
        fixtures.put("top_partial_mixed_wall_lip", partialMixedWallLip());
        fixtures.put("top_partial_stair_east_ramp", partialStairEastRamp());
        fixtures.put("top_partial_stair_north_landing", partialStairNorthLanding());
        fixtures.put("top_partial_mixed_slab_transition", partialMixedSlabTransition());
        fixtures.put("top_partial_mixed_stair_floor_ramp", partialMixedStairFloorRamp());
        fixtures.put("top_partial_mixed_stair_wall_buttress", partialMixedStairWallButtress());
        fixtures.put("top_partial_mixed_trapdoor_floor_lip", partialMixedTrapdoorFloorLip());
        fixtures.put("top_partial_mixed_trapdoor_ceiling_pocket", partialMixedTrapdoorCeilingPocket());
        fixtures.put("top_partial_mixed_fence_floor_island", partialMixedFenceFloorIsland());
        fixtures.put("top_partial_mixed_iron_bars_floor_channel", partialMixedIronBarsFloorChannel());
        fixtures.put("top_partial_iron_bars_wall_screen", partialIronBarsWallScreen());
        fixtures.put("top_complex_fence_bars_full_channel", complexFenceBarsFullChannel());
        fixtures.put("top_complex_full_trapdoor_ceiling_pocket", complexFullTrapdoorCeilingPocket());
        fixtures.put("top_complex_slab_stair_full_corner", complexSlabStairFullCorner());
        fixtures.put("top_complex_stair_trapdoor_full_u_turn", complexStairTrapdoorFullUTurn());
        fixtures.put("top_complex_full_fence_rib_corridor", complexFullFenceRibCorridor());
        fixtures.put("top_complex_slab_fence_bars_full_bridge", complexSlabFenceBarsFullBridge());
        fixtures.put("top_trapdoor_floor_bridge", trapdoorFloorBridge());
        fixtures.put("top_trapdoor_ceiling_lane", trapdoorCeilingLane());
        fixtures.put("top_trapdoor_face_lane", trapdoorFaceLane());
        fixtures.put("top_fence_surmount", fenceSurmount());
        fixtures.put("top_low_clearance_step_up_lane_z", lowClearanceStepUpLaneZ());
        fixtures.put("top_low_clearance_step_up_lane_x", lowClearanceStepUpLaneX());
        fixtures.put("top_low_clearance_step_up_extended", lowClearanceStepUpExtended());
        fixtures.put("top_negative_iron_bars_false_floor_lane", negativeIronBarsFalseFloorLane());
        fixtures.put("top_negative_slab_split_level_false_runway", negativeSlabSplitLevelFalseRunway());
        fixtures.put("top_negative_trapdoor_thin_edge_tunnel", negativeTrapdoorThinEdgeTunnel());
        fixtures.put("top_negative_fence_surmount_capped", negativeFenceSurmountCapped());
        fixtures.put("top_negative_trapdoor_wall_false_corridor", negativeTrapdoorWallFalseCorridor());
        fixtures.put("top_negative_fence_bars_capped_shaft", negativeFenceBarsCappedShaft());
        fixtures.put("top_negative_stair_capped_ramp", negativeStairCappedRamp());
        fixtures.put("top_negative_slab_stair_full_choke", negativeSlabStairFullChoke());
        fixtures.put("top_negative_all_partials_overconstrained_atrium", negativeAllPartialsOverconstrainedAtrium());
        addGeneratedFoundationFixtures(fixtures);
        return Map.copyOf(fixtures);
    }

    static Map<String, TopLevelGameTestFixture> createV2Fixtures() {
        Map<String, TopLevelGameTestFixture> fixtures = new LinkedHashMap<>(createV1Fixtures());
        fixtures.put("top_inner_corner_wrap", innerCornerFixture());
        fixtures.put("top_world_change_invalidation", new TopLevelGameTestFixture(
                "top_world_change_invalidation",
                fill(0, 0, 0, 6, 0, 0, stone()),
                new BlockPos(1, 1, 0),
                Direction.DOWN,
                new BlockPos(5, 1, 0),
                Direction.DOWN,
                List.of(),
                List.of()
        ));
        fixtures.put("top_recovery_after_stall", new TopLevelGameTestFixture(
                "top_recovery_after_stall",
                recoveryAfterStallPlacements(),
                new BlockPos(1, 1, 0),
                Direction.DOWN,
                new BlockPos(6, 2, 0),
                Direction.DOWN,
                List.of(),
                List.of()
        ));
        fixtures.put("top_v2_recovery_suffix_rejoin", new TopLevelGameTestFixture(
                "top_v2_recovery_suffix_rejoin",
                fill(0, 0, 0, 6, 0, 0, stone()),
                new BlockPos(1, 1, 0),
                Direction.DOWN,
                new BlockPos(5, 1, 0),
                Direction.DOWN,
                List.of(),
                List.of()
        ));
        fixtures.put("top_v2_recovery_anchor_rejoin", floorToWallFixture("top_v2_recovery_anchor_rejoin", 5, 4, 3));
        fixtures.put("top_v2_recovery_double_invalidation", new TopLevelGameTestFixture(
                "top_v2_recovery_double_invalidation",
                fill(0, 0, 0, 8, 0, 0, stone()),
                new BlockPos(1, 1, 0),
                Direction.DOWN,
                new BlockPos(7, 1, 0),
                Direction.DOWN,
                List.of(),
                List.of()
        ));
        fixtures.put("top_v2_low_clearance_detour_replan_z", lowClearanceDetourReplanZ());
        fixtures.put("top_v2_low_clearance_detour_replan_x", lowClearanceDetourReplanX());
        fixtures.put("top_v2_body_routing_small_shortcut_wide_detour_z", bodyRoutingSmallShortcutWideDetourZ());
        fixtures.put("top_v2_body_routing_small_shortcut_wide_detour_x", bodyRoutingSmallShortcutWideDetourX());
        fixtures.put("top_v2_body_routing_small_shortcut_two_wide_detour_z", bodyRoutingSmallShortcutTwoWideDetourZ());
        fixtures.put("top_v2_auto_world_change_short_detour_replan", new TopLevelGameTestFixture(
                "top_v2_auto_world_change_short_detour_replan",
                fill(0, 0, 0, 6, 0, 2, stone()),
                new BlockPos(1, 1, 1),
                Direction.DOWN,
                new BlockPos(5, 1, 1),
                Direction.DOWN,
                List.of(),
                List.of()
        ));
        fixtures.put("top_v2_auto_world_change_requires_replan", new TopLevelGameTestFixture(
                "top_v2_auto_world_change_requires_replan",
                worldChangeRequiresReplanPlacements(),
                new BlockPos(1, 1, 0),
                Direction.DOWN,
                new BlockPos(5, 1, 0),
                Direction.DOWN,
                List.of(),
                List.of()
        ));
        fixtures.put("top_v2_auto_world_change_no_solution", new TopLevelGameTestFixture(
                "top_v2_auto_world_change_no_solution",
                fill(0, 0, 0, 6, 0, 0, stone()),
                new BlockPos(1, 1, 0),
                Direction.DOWN,
                new BlockPos(5, 1, 0),
                Direction.DOWN,
                List.of(),
                List.of()
        ));
        fixtures.put("top_v2_auto_world_change_false_alarm_guard", new TopLevelGameTestFixture(
                "top_v2_auto_world_change_false_alarm_guard",
                falseAlarmGuardPlacements(),
                new BlockPos(1, 1, 0),
                Direction.DOWN,
                new BlockPos(5, 1, 0),
                Direction.DOWN,
                List.of(),
                List.of()
        ));
        fixtures.put("top_v2_world_change_requires_replan", new TopLevelGameTestFixture(
                "top_v2_world_change_requires_replan",
                worldChangeRequiresReplanPlacements(),
                new BlockPos(1, 1, 0),
                Direction.DOWN,
                new BlockPos(5, 1, 0),
                Direction.DOWN,
                List.of(),
                List.of()
        ));
        fixtures.put("top_v2_world_change_no_solution_after_change", new TopLevelGameTestFixture(
                "top_v2_world_change_no_solution_after_change",
                fill(0, 0, 0, 6, 0, 0, stone()),
                new BlockPos(1, 1, 0),
                Direction.DOWN,
                new BlockPos(5, 1, 0),
                Direction.DOWN,
                List.of(),
                List.of()
        ));
        return Map.copyOf(fixtures);
    }

    private static List<TopLevelGameTestFixture.Placement> recoveryAfterStallPlacements() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>(fill(0, 0, 0, 6, 0, 0, stone()));
        placements.add(TopLevelGameTestFixture.block(6, 1, 0, stone()));
        return placements;
    }

    private static List<TopLevelGameTestFixture.Placement> worldChangeRequiresReplanPlacements() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>(fill(0, 0, 0, 6, 0, 0, stone()));
        placements.addAll(fill(2, 0, 1, 4, 0, 1, stone()));
        return placements;
    }

    private static List<TopLevelGameTestFixture.Placement> falseAlarmGuardPlacements() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>(fill(0, 0, 0, 6, 0, 0, stone()));
        placements.add(TopLevelGameTestFixture.block(3, 0, 3, stone()));
        return placements;
    }

    private static TopLevelGameTestFixture bodyRoutingSmallShortcutWideDetourZ() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        placements.addAll(fill(0, 0, 0, 0, 0, 8, stone()));
        placements.addAll(fill(1, 0, 2, 3, 0, 6, stone()));
        BlockState topSlab = topSlab();
        placements.add(TopLevelGameTestFixture.block(0, 1, 3, topSlab));
        placements.add(TopLevelGameTestFixture.block(0, 1, 4, topSlab));
        placements.add(TopLevelGameTestFixture.block(0, 1, 5, topSlab));
        return new TopLevelGameTestFixture(
                "top_v2_body_routing_small_shortcut_wide_detour_z",
                placements,
                new BlockPos(0, 1, 0),
                Direction.DOWN,
                new BlockPos(0, 1, 8),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture bodyRoutingSmallShortcutWideDetourX() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        placements.addAll(fill(0, 0, 0, 8, 0, 0, stone()));
        placements.addAll(fill(2, 0, 1, 6, 0, 3, stone()));
        BlockState topSlab = topSlab();
        placements.add(TopLevelGameTestFixture.block(3, 1, 0, topSlab));
        placements.add(TopLevelGameTestFixture.block(4, 1, 0, topSlab));
        placements.add(TopLevelGameTestFixture.block(5, 1, 0, topSlab));
        return new TopLevelGameTestFixture(
                "top_v2_body_routing_small_shortcut_wide_detour_x",
                placements,
                new BlockPos(0, 1, 0),
                Direction.DOWN,
                new BlockPos(8, 1, 0),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture bodyRoutingSmallShortcutTwoWideDetourZ() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        placements.addAll(fill(0, 0, 0, 0, 0, 8, stone()));
        placements.addAll(fill(1, 0, 2, 2, 0, 6, stone()));
        BlockState topSlab = topSlab();
        placements.add(TopLevelGameTestFixture.block(0, 1, 3, topSlab));
        placements.add(TopLevelGameTestFixture.block(0, 1, 4, topSlab));
        placements.add(TopLevelGameTestFixture.block(0, 1, 5, topSlab));
        return new TopLevelGameTestFixture(
                "top_v2_body_routing_small_shortcut_two_wide_detour_z",
                placements,
                new BlockPos(0, 1, 0),
                Direction.DOWN,
                new BlockPos(0, 1, 8),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture innerCornerFixture() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        placements.addAll(fill(0, 0, 0, 4, 0, 4, stone()));
        placements.addAll(fill(2, 1, 0, 2, 3, 2, stone()));
        placements.addAll(fill(2, 1, 2, 4, 3, 2, stone()));
        return new TopLevelGameTestFixture(
                "top_inner_corner_wrap",
                placements,
                new BlockPos(1, 1, 1),
                Direction.DOWN,
                new BlockPos(3, 2, 3),
                Direction.NORTH,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture straightFloorLane() {
        return new TopLevelGameTestFixture(
                "top_straight_floor_lane",
                fill(0, 0, 0, 6, 0, 2, stone()),
                new BlockPos(1, 1, 1),
                Direction.DOWN,
                new BlockPos(5, 1, 1),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture floorToWallTransition() {
        return floorToWallFixture("top_floor_to_wall_transition", 4, 3, 2);
    }

    private static TopLevelGameTestFixture floorToWallWide() {
        return floorToWallFixture("top_floor_to_wall_wide", 6, 5, 4);
    }

    private static TopLevelGameTestFixture floorToWallLongNarrow() {
        return floorToWallFixture("top_floor_to_wall_long_narrow", 8, 6, 2);
    }

    private static TopLevelGameTestFixture floorToWallMaximal() {
        return floorToWallFixture("top_floor_to_wall_maximal", 8, 6, 4);
    }

    private static TopLevelGameTestFixture floorToWallTallTight() {
        return floorToWallFixture("top_floor_to_wall_tall_tight", 4, 6, 2);
    }

    private static TopLevelGameTestFixture floorToWallFixture(String name, int floorLength, int wallHeight, int width) {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        placements.addAll(fill(0, 0, 0, floorLength, 0, width, stone()));
        placements.addAll(fill(floorLength, 1, 0, floorLength, wallHeight, width, stone()));
        return new TopLevelGameTestFixture(
                name,
                placements,
                new BlockPos(1, 1, width / 2),
                Direction.DOWN,
                new BlockPos(floorLength - 1, wallHeight - 1, width / 2),
                Direction.EAST,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture wallToCeilingTransition() {
        return wallToCeilingFixture("top_wall_to_ceiling_transition", 4, 3, 2);
    }

    private static TopLevelGameTestFixture wallToCeilingWide() {
        return wallToCeilingFixture("top_wall_to_ceiling_wide", 6, 5, 4);
    }

    private static TopLevelGameTestFixture wallToCeilingLongNarrow() {
        return wallToCeilingFixture("top_wall_to_ceiling_long_narrow", 7, 5, 2);
    }

    private static TopLevelGameTestFixture wallToCeilingMaximal() {
        return wallToCeilingFixture("top_wall_to_ceiling_maximal", 7, 5, 4);
    }

    private static TopLevelGameTestFixture wallToCeilingFixture(String name, int floorLength, int wallHeight, int width) {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        placements.addAll(fill(0, 0, 0, floorLength, 0, width, stone()));
        placements.addAll(fill(floorLength, 1, 0, floorLength, wallHeight, width, stone()));
        placements.addAll(fill(0, wallHeight + 1, 0, floorLength, wallHeight + 1, width, stone()));
        return new TopLevelGameTestFixture(
                name,
                placements,
                new BlockPos(1, 1, width / 2),
                Direction.DOWN,
                new BlockPos(Math.max(1, floorLength - 2), wallHeight, width / 2),
                Direction.UP,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture wallTraverseLane() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        placements.addAll(fill(0, 0, 0, 0, 6, 6, stone()));
        return new TopLevelGameTestFixture(
                "top_wall_traverse_lane",
                placements,
                new BlockPos(1, 1, 1),
                Direction.WEST,
                new BlockPos(1, 5, 5),
                Direction.WEST,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture wallTraverseTallLong() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        placements.addAll(fill(0, 0, 0, 0, 8, 8, stone()));
        return new TopLevelGameTestFixture(
                "top_wall_traverse_tall_long",
                placements,
                new BlockPos(1, 1, 1),
                Direction.WEST,
                new BlockPos(1, 7, 7),
                Direction.WEST,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture wallTraverseWideShort() {
        return wallTraverseFixture("top_wall_traverse_wide_short", 4, 8);
    }

    private static TopLevelGameTestFixture wallTraverseFixture(String name, int wallHeight, int wallLength) {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        placements.addAll(fill(0, 0, 0, 0, wallHeight, wallLength, stone()));
        return new TopLevelGameTestFixture(
                name,
                placements,
                new BlockPos(1, 1, 1),
                Direction.WEST,
                new BlockPos(1, wallHeight - 1, wallLength - 1),
                Direction.WEST,
                List.of(),
                List.of()
        );
    }

    private static void addGeneratedFoundationFixtures(Map<String, TopLevelGameTestFixture> fixtures) {
        for (TopLevelExecutionScenario scenario : TopLevelExecutionScenarioCatalog.forTier(TopLevelExecutionTier.V1_FOUNDATION)) {
            if (!scenario.name().startsWith("top_generated_")) {
                continue;
            }
            if (fixtures.containsKey(scenario.name())) {
                continue;
            }
            fixtures.put(scenario.name(), generatedFixture(scenario.name(), scenario.sourceKey()));
        }
    }

    private static TopLevelGameTestFixture generatedFixture(String name, String sourceKey) {
        if (sourceKey.startsWith("floor_to_wall_")) {
            int[] dims = parseTrailingDimensions(sourceKey, "floor_to_wall_");
            return floorToWallFixture(name, dims[0], dims[1], dims[2]);
        }
        if (sourceKey.startsWith("floor_wall_ceiling_")) {
            int[] dims = parseTrailingDimensions(sourceKey, "floor_wall_ceiling_");
            return wallToCeilingFixture(name, dims[0], dims[1], dims[2]);
        }
        if (sourceKey.startsWith("wall_traverse_")) {
            int[] dims = parseTrailingDimensions(sourceKey, "wall_traverse_");
            return wallTraverseFixture(name, dims[0], dims[1]);
        }
        throw new IllegalArgumentException("Unsupported generated top-level source key: " + sourceKey);
    }

    private static int[] parseTrailingDimensions(String sourceKey, String prefix) {
        String[] parts = sourceKey.substring(prefix.length()).split("_");
        int[] values = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            values[i] = Integer.parseInt(parts[i]);
        }
        return values;
    }

    private static TopLevelGameTestFixture outerCornerWrap() {
        return new TopLevelGameTestFixture(
                "top_outer_corner_wrap",
                List.of(TopLevelGameTestFixture.block(1, 1, 1, stone())),
                new BlockPos(0, 1, 1),
                Direction.EAST,
                new BlockPos(1, 2, 1),
                Direction.DOWN,
                List.of(
                        new SurfacePathNode(new BlockPos(0, 1, 1), Direction.EAST),
                        new SurfacePathNode(new BlockPos(1, 2, 1), Direction.DOWN)
                ),
                List.of(
                        new SurfacePathNode(new BlockPos(0, 1, 1), Direction.EAST),
                        new SurfacePathNode(new BlockPos(1, 2, 1), Direction.DOWN)
                )
        );
    }

    private static TopLevelGameTestFixture partialSlabLane() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState bottomSlab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState()
                .setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        for (int x = 0; x <= 4; x++) {
            placements.add(TopLevelGameTestFixture.block(x, 0, 0, bottomSlab));
        }
        return new TopLevelGameTestFixture(
                "top_partial_slab_lane",
                placements,
                new BlockPos(0, 1, -1),
                Direction.DOWN,
                new BlockPos(4, 1, 1),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture partialSlabLip() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState topSlab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState()
                .setValue(SlabBlock.TYPE, SlabType.TOP);
        for (int x = 0; x <= 3; x++) {
            placements.add(TopLevelGameTestFixture.block(x, 0, 0, topSlab));
        }
        for (int x = 2; x <= 3; x++) {
            placements.add(TopLevelGameTestFixture.block(x, 0, 1, topSlab));
        }
        return new TopLevelGameTestFixture(
                "top_partial_slab_lip",
                placements,
                new BlockPos(0, 1, 0),
                Direction.DOWN,
                new BlockPos(3, 1, 2),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture partialMixedWallLip() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState topSlab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState()
                .setValue(SlabBlock.TYPE, SlabType.TOP);
        placements.addAll(fill(0, 0, 0, 2, 2, 0, stone()));
        placements.addAll(fill(3, 0, 0, 4, 2, 0, topSlab));
        return new TopLevelGameTestFixture(
                "top_partial_mixed_wall_lip",
                placements,
                new BlockPos(0, 1, 1),
                Direction.NORTH,
                new BlockPos(4, 2, 1),
                Direction.NORTH,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture partialStairEastRamp() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState stairEast = stairEast();
        placements.add(TopLevelGameTestFixture.block(0, 0, 0, stairEast));
        placements.add(TopLevelGameTestFixture.block(1, 0, 0, stairEast));
        placements.add(TopLevelGameTestFixture.block(2, 1, 0, stairEast));
        placements.add(TopLevelGameTestFixture.block(3, 1, 0, stairEast));
        return new TopLevelGameTestFixture(
                "top_partial_stair_east_ramp",
                placements,
                new BlockPos(0, 1, -1),
                Direction.DOWN,
                new BlockPos(3, 2, 1),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture partialStairNorthLanding() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState stairNorth = stairNorth();
        placements.add(TopLevelGameTestFixture.block(0, 0, 0, stairNorth));
        placements.add(TopLevelGameTestFixture.block(1, 0, 0, stairNorth));
        placements.add(TopLevelGameTestFixture.block(2, 1, 0, stairNorth));
        placements.add(TopLevelGameTestFixture.block(3, 1, 0, stairNorth));
        return new TopLevelGameTestFixture(
                "top_partial_stair_north_landing",
                placements,
                new BlockPos(0, 1, 1),
                Direction.DOWN,
                new BlockPos(3, 2, -1),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture partialMixedSlabTransition() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState bottomSlab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState()
                .setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        placements.addAll(fill(0, 0, 0, 2, 0, 0, stone()));
        for (int x = 3; x <= 5; x++) {
            placements.add(TopLevelGameTestFixture.block(x, 0, 0, bottomSlab));
        }
        return new TopLevelGameTestFixture(
                "top_partial_mixed_slab_transition",
                placements,
                new BlockPos(0, 1, -1),
                Direction.DOWN,
                new BlockPos(5, 1, 1),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture partialMixedStairFloorRamp() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState stairEast = stairEast();
        placements.addAll(fill(0, 0, 0, 2, 0, 0, stone()));
        placements.add(TopLevelGameTestFixture.block(3, 0, 0, stairEast));
        placements.add(TopLevelGameTestFixture.block(4, 0, 0, stairEast));
        placements.add(TopLevelGameTestFixture.block(5, 1, 0, stairEast));
        return new TopLevelGameTestFixture(
                "top_partial_mixed_stair_floor_ramp",
                placements,
                new BlockPos(0, 1, -1),
                Direction.DOWN,
                new BlockPos(5, 2, 1),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture partialMixedStairWallButtress() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState stairNorth = stairNorth();
        placements.addAll(fill(0, 0, 0, 2, 2, 0, stone()));
        placements.add(TopLevelGameTestFixture.block(3, 0, 0, stairNorth));
        placements.add(TopLevelGameTestFixture.block(4, 1, 0, stairNorth));
        placements.add(TopLevelGameTestFixture.block(5, 1, 0, stairNorth));
        return new TopLevelGameTestFixture(
                "top_partial_mixed_stair_wall_buttress",
                placements,
                new BlockPos(0, 1, 1),
                Direction.NORTH,
                new BlockPos(5, 2, 1),
                Direction.NORTH,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture partialMixedTrapdoorFloorLip() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState floorTrapdoor = trapdoorFloor();
        placements.addAll(fill(0, 0, 0, 2, 0, 0, stone()));
        for (int x = 3; x <= 5; x++) {
            placements.add(TopLevelGameTestFixture.block(x, 0, 0, floorTrapdoor));
        }
        return new TopLevelGameTestFixture(
                "top_partial_mixed_trapdoor_floor_lip",
                placements,
                new BlockPos(0, 1, -1),
                Direction.DOWN,
                new BlockPos(5, 1, 1),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture partialMixedTrapdoorCeilingPocket() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState ceilingTrapdoor = trapdoorCeiling();
        placements.addAll(fill(0, 2, 0, 2, 2, 0, stone()));
        for (int x = 3; x <= 4; x++) {
            placements.add(TopLevelGameTestFixture.block(x, 2, 0, ceilingTrapdoor));
        }
        return new TopLevelGameTestFixture(
                "top_partial_mixed_trapdoor_ceiling_pocket",
                placements,
                new BlockPos(0, 1, 0),
                Direction.UP,
                new BlockPos(4, 1, 2),
                Direction.UP,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture partialMixedFenceFloorIsland() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        placements.addAll(fill(0, 0, 0, 5, 0, 0, stone()));
        placements.add(TopLevelGameTestFixture.block(2, 1, 0, Blocks.OAK_FENCE.defaultBlockState()));
        placements.add(TopLevelGameTestFixture.block(4, 1, 0, Blocks.OAK_FENCE.defaultBlockState()));
        return new TopLevelGameTestFixture(
                "top_partial_mixed_fence_floor_island",
                placements,
                new BlockPos(0, 1, -1),
                Direction.DOWN,
                new BlockPos(5, 1, 1),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture partialFenceSpineLane() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        for (int x = 0; x <= 4; x++) {
            placements.add(TopLevelGameTestFixture.block(x, 0, 0, Blocks.OAK_FENCE.defaultBlockState()));
        }
        return new TopLevelGameTestFixture(
                "top_partial_fence_spine_lane",
                placements,
                new BlockPos(0, 1, -1),
                Direction.DOWN,
                new BlockPos(4, 1, 1),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture partialMixedIronBarsFloorChannel() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        placements.addAll(fill(0, 0, 0, 5, 0, 0, stone()));
        placements.add(TopLevelGameTestFixture.block(1, 1, 0, Blocks.IRON_BARS.defaultBlockState()));
        placements.add(TopLevelGameTestFixture.block(3, 1, 0, Blocks.IRON_BARS.defaultBlockState()));
        placements.add(TopLevelGameTestFixture.block(5, 1, 0, Blocks.IRON_BARS.defaultBlockState()));
        return new TopLevelGameTestFixture(
                "top_partial_mixed_iron_bars_floor_channel",
                placements,
                new BlockPos(0, 1, -1),
                Direction.DOWN,
                new BlockPos(5, 1, 1),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture partialIronBarsWallScreen() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        for (int x = 0; x <= 3; x++) {
            for (int y = 0; y <= 2; y++) {
                placements.add(TopLevelGameTestFixture.block(x, y, 0, Blocks.IRON_BARS.defaultBlockState()));
            }
        }
        return new TopLevelGameTestFixture(
                "top_partial_iron_bars_wall_screen",
                placements,
                new BlockPos(0, 1, 1),
                Direction.NORTH,
                new BlockPos(3, 2, 1),
                Direction.NORTH,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture partialMixedFenceWallRib() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        placements.addAll(fill(0, 0, 0, 4, 2, 0, stone()));
        placements.add(TopLevelGameTestFixture.block(1, 0, 0, Blocks.OAK_FENCE.defaultBlockState()));
        placements.add(TopLevelGameTestFixture.block(1, 1, 0, Blocks.OAK_FENCE.defaultBlockState()));
        placements.add(TopLevelGameTestFixture.block(3, 1, 0, Blocks.OAK_FENCE.defaultBlockState()));
        placements.add(TopLevelGameTestFixture.block(3, 2, 0, Blocks.OAK_FENCE.defaultBlockState()));
        return new TopLevelGameTestFixture(
                "top_partial_mixed_fence_wall_rib",
                placements,
                new BlockPos(0, 1, 1),
                Direction.NORTH,
                new BlockPos(4, 2, 1),
                Direction.NORTH,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture partialMixedIronBarsWallScreen() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        placements.addAll(fill(0, 0, 0, 2, 2, 0, stone()));
        for (int x = 3; x <= 5; x++) {
            for (int y = 0; y <= 2; y++) {
                placements.add(TopLevelGameTestFixture.block(x, y, 0, Blocks.IRON_BARS.defaultBlockState()));
            }
        }
        return new TopLevelGameTestFixture(
                "top_partial_mixed_iron_bars_wall_screen",
                placements,
                new BlockPos(0, 1, 1),
                Direction.NORTH,
                new BlockPos(5, 2, 1),
                Direction.NORTH,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture complexFenceBarsFullChannel() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        placements.addAll(fill(0, 0, 0, 5, 0, 2, stone()));
        placements.add(TopLevelGameTestFixture.block(1, 1, 0, Blocks.OAK_FENCE.defaultBlockState()));
        placements.add(TopLevelGameTestFixture.block(2, 1, 1, Blocks.IRON_BARS.defaultBlockState()));
        placements.add(TopLevelGameTestFixture.block(3, 1, 0, Blocks.OAK_FENCE.defaultBlockState()));
        placements.add(TopLevelGameTestFixture.block(4, 1, 1, Blocks.IRON_BARS.defaultBlockState()));
        return new TopLevelGameTestFixture(
                "top_complex_fence_bars_full_channel",
                placements,
                new BlockPos(0, 1, -1),
                Direction.DOWN,
                new BlockPos(5, 1, 2),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture complexFullTrapdoorCeilingPocket() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState ceilingTrapdoor = trapdoorCeiling();
        BlockState northWallTrapdoor = trapdoorWallNorth();
        placements.addAll(fill(0, 2, 0, 5, 2, 0, stone()));
        for (int x = 2; x <= 4; x++) {
            placements.add(TopLevelGameTestFixture.block(x, 2, 1, ceilingTrapdoor));
        }
        for (int x = 1; x <= 4; x++) {
            for (int y = 0; y <= 2; y++) {
                placements.add(TopLevelGameTestFixture.block(x, y, 2, northWallTrapdoor));
            }
        }
        return new TopLevelGameTestFixture(
                "top_complex_full_trapdoor_ceiling_pocket",
                placements,
                new BlockPos(0, 1, 0),
                Direction.UP,
                new BlockPos(5, 1, 2),
                Direction.UP,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture complexFullSlabCornerStack() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState bottomSlab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState()
                .setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState topSlab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState()
                .setValue(SlabBlock.TYPE, SlabType.TOP);
        placements.addAll(fill(0, 0, 0, 2, 0, 1, stone()));
        placements.add(TopLevelGameTestFixture.block(2, 0, 1, bottomSlab));
        placements.add(TopLevelGameTestFixture.block(2, 0, 2, bottomSlab));
        placements.add(TopLevelGameTestFixture.block(3, 0, 1, bottomSlab));
        placements.add(TopLevelGameTestFixture.block(3, 0, 2, bottomSlab));
        placements.add(TopLevelGameTestFixture.block(4, 0, 1, bottomSlab));
        placements.add(TopLevelGameTestFixture.block(4, 0, 2, bottomSlab));
        for (int x = 2; x <= 4; x++) {
            for (int y = 0; y <= 2; y++) {
                placements.add(TopLevelGameTestFixture.block(x, y, 2, topSlab));
            }
        }
        return new TopLevelGameTestFixture(
                "top_complex_full_slab_corner_stack",
                placements,
                new BlockPos(0, 1, -1),
                Direction.DOWN,
                new BlockPos(4, 2, 2),
                Direction.NORTH,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture complexFullStairSwitchback() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState stairEast = stairEast();
        BlockState stairNorth = stairNorth();
        placements.addAll(fill(0, 0, 0, 2, 0, 0, stone()));
        placements.add(TopLevelGameTestFixture.block(2, 1, 0, stairEast));
        placements.add(TopLevelGameTestFixture.block(3, 1, 0, stairEast));
        placements.add(TopLevelGameTestFixture.block(4, 2, 1, stairNorth));
        placements.add(TopLevelGameTestFixture.block(5, 2, 1, stairNorth));
        placements.addAll(fill(3, 0, 2, 5, 0, 2, stone()));
        return new TopLevelGameTestFixture(
                "top_complex_full_stair_switchback",
                placements,
                new BlockPos(0, 1, -1),
                Direction.DOWN,
                new BlockPos(5, 3, 2),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture complexSlabStairFullCorner() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState bottomSlab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState()
                .setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState stairNorth = stairNorth();
        placements.addAll(fill(0, 0, 0, 2, 0, 0, stone()));
        for (int x = 2; x <= 4; x++) {
            placements.add(TopLevelGameTestFixture.block(x, 0, 1, bottomSlab));
        }
        placements.add(TopLevelGameTestFixture.block(4, 0, 1, stairNorth));
        placements.add(TopLevelGameTestFixture.block(5, 1, 1, stairNorth));
        placements.addAll(fill(3, 0, 2, 5, 2, 2, stone()));
        return new TopLevelGameTestFixture(
                "top_complex_slab_stair_full_corner",
                placements,
                new BlockPos(0, 1, -1),
                Direction.DOWN,
                new BlockPos(5, 2, 2),
                Direction.NORTH,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture complexSlabTrapdoorFullCeilingLane() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState bottomSlab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState()
                .setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState ceilingTrapdoor = trapdoorCeiling();
        placements.add(TopLevelGameTestFixture.block(0, 0, 0, bottomSlab));
        placements.add(TopLevelGameTestFixture.block(1, 0, 0, bottomSlab));
        placements.add(TopLevelGameTestFixture.block(2, 0, 0, bottomSlab));
        placements.addAll(fill(2, 0, 0, 5, 0, 0, stone()));
        for (int x = 1; x <= 4; x++) {
            placements.add(TopLevelGameTestFixture.block(x, 2, 0, ceilingTrapdoor));
        }
        placements.addAll(fill(4, 0, 2, 5, 2, 2, stone()));
        return new TopLevelGameTestFixture(
                "top_complex_slab_trapdoor_full_ceiling_lane",
                placements,
                new BlockPos(0, 1, 0),
                Direction.DOWN,
                new BlockPos(5, 1, 2),
                Direction.UP,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture complexTrapdoorBarsFullInnerPocket() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState northWallTrapdoor = trapdoorWallNorth();
        placements.addAll(fill(0, 0, 2, 5, 2, 2, stone()));
        placements.addAll(fill(0, 0, 0, 5, 0, 0, stone()));
        for (int x = 1; x <= 2; x++) {
            for (int y = 0; y <= 2; y++) {
                placements.add(TopLevelGameTestFixture.block(x, y, 1, northWallTrapdoor));
            }
        }
        for (int x = 3; x <= 4; x++) {
            for (int y = 0; y <= 2; y++) {
                placements.add(TopLevelGameTestFixture.block(x, y, 1, Blocks.IRON_BARS.defaultBlockState()));
            }
        }
        return new TopLevelGameTestFixture(
                "top_complex_trapdoor_bars_full_inner_pocket",
                placements,
                new BlockPos(0, 1, 1),
                Direction.NORTH,
                new BlockPos(5, 2, 1),
                Direction.NORTH,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture complexStairTrapdoorFullUTurn() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState stairNorth = stairNorth();
        BlockState northWallTrapdoor = trapdoorWallNorth();
        BlockState floorTrapdoor = trapdoorFloor();
        placements.addAll(fill(0, 0, 0, 3, 0, 1, stone()));
        placements.add(TopLevelGameTestFixture.block(3, 0, 1, stairNorth));
        placements.add(TopLevelGameTestFixture.block(4, 1, 1, stairNorth));
        for (int x = 2; x <= 5; x++) {
            for (int y = 0; y <= 2; y++) {
                placements.add(TopLevelGameTestFixture.block(x, y, 2, northWallTrapdoor));
            }
        }
        for (int x = 3; x <= 5; x++) {
            placements.add(TopLevelGameTestFixture.block(x, 0, 2, floorTrapdoor));
        }
        return new TopLevelGameTestFixture(
                "top_complex_stair_trapdoor_full_u_turn",
                placements,
                new BlockPos(0, 1, -1),
                Direction.DOWN,
                new BlockPos(5, 2, 2),
                Direction.NORTH,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture complexFullFenceRibCorridor() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        placements.addAll(fill(0, 0, 0, 5, 0, 2, stone()));
        placements.addAll(fill(1, 1, 0, 1, 1, 1, Blocks.OAK_FENCE.defaultBlockState()));
        placements.addAll(fill(3, 1, 0, 3, 1, 1, Blocks.OAK_FENCE.defaultBlockState()));
        placements.addAll(fill(5, 1, 0, 5, 1, 1, Blocks.OAK_FENCE.defaultBlockState()));
        return new TopLevelGameTestFixture(
                "top_complex_full_fence_rib_corridor",
                placements,
                new BlockPos(0, 1, -1),
                Direction.DOWN,
                new BlockPos(5, 1, 2),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture complexSlabFenceBarsFullBridge() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState bottomSlab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState()
                .setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState topSlab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState()
                .setValue(SlabBlock.TYPE, SlabType.TOP);
        placements.addAll(fill(0, 0, 0, 6, 0, 0, stone()));
        placements.add(TopLevelGameTestFixture.block(1, 0, 1, bottomSlab));
        placements.add(TopLevelGameTestFixture.block(2, 0, 1, bottomSlab));
        placements.add(TopLevelGameTestFixture.block(3, 1, 0, Blocks.OAK_FENCE.defaultBlockState()));
        placements.add(TopLevelGameTestFixture.block(4, 1, 1, Blocks.IRON_BARS.defaultBlockState()));
        placements.add(TopLevelGameTestFixture.block(5, 0, 1, topSlab));
        placements.add(TopLevelGameTestFixture.block(6, 0, 1, topSlab));
        return new TopLevelGameTestFixture(
                "top_complex_slab_fence_bars_full_bridge",
                placements,
                new BlockPos(0, 1, -1),
                Direction.DOWN,
                new BlockPos(6, 1, 2),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture trapdoorFloorBridge() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState floorTrapdoor = trapdoorFloor();
        for (int x = 0; x <= 4; x++) {
            placements.add(TopLevelGameTestFixture.block(x, 0, 0, floorTrapdoor));
        }
        return new TopLevelGameTestFixture(
                "top_trapdoor_floor_bridge",
                placements,
                new BlockPos(0, 1, -1),
                Direction.DOWN,
                new BlockPos(4, 1, 1),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture trapdoorCeilingLane() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState ceilingTrapdoor = trapdoorCeiling();
        for (int x = 0; x <= 4; x++) {
            placements.add(TopLevelGameTestFixture.block(x, 2, 0, ceilingTrapdoor));
        }
        return new TopLevelGameTestFixture(
                "top_trapdoor_ceiling_lane",
                placements,
                new BlockPos(0, 1, 0),
                Direction.UP,
                new BlockPos(4, 1, 2),
                Direction.UP,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture trapdoorFaceLane() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState northWallTrapdoor = trapdoorWallNorth();
        for (int x = 0; x <= 3; x++) {
            for (int y = 0; y <= 2; y++) {
                placements.add(TopLevelGameTestFixture.block(x, y, 0, northWallTrapdoor));
            }
        }
        return new TopLevelGameTestFixture(
                "top_trapdoor_face_lane",
                placements,
                new BlockPos(0, 1, 1),
                Direction.NORTH,
                new BlockPos(3, 2, 1),
                Direction.NORTH,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture fenceSurmount() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState bottomSlab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState()
                .setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        placements.add(TopLevelGameTestFixture.block(0, 0, 0, stone()));
        placements.add(TopLevelGameTestFixture.block(1, 0, 0, stone()));
        placements.add(TopLevelGameTestFixture.block(2, 0, 0, Blocks.OAK_FENCE.defaultBlockState()));
        placements.add(TopLevelGameTestFixture.block(3, 1, 0, bottomSlab));
        placements.add(TopLevelGameTestFixture.block(4, 1, 0, bottomSlab));
        return new TopLevelGameTestFixture(
                "top_fence_surmount",
                placements,
                new BlockPos(0, 1, 0),
                Direction.DOWN,
                new BlockPos(4, 2, 0),
                Direction.DOWN,
                List.of(),
                List.of(
                        new SurfacePathNode(new BlockPos(0, 1, 0), Direction.DOWN),
                        new SurfacePathNode(new BlockPos(1, 1, 0), Direction.DOWN),
                        new SurfacePathNode(new BlockPos(2, 1, 0), Direction.DOWN),
                        new SurfacePathNode(new BlockPos(3, 2, 0), Direction.DOWN),
                        new SurfacePathNode(new BlockPos(4, 2, 0), Direction.DOWN)
                )
        );
    }

    private static TopLevelGameTestFixture lowClearanceStepUpLaneZ() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState topSlab = topSlab();
        placements.addAll(fill(0, 0, 0, 0, 0, 3, stone()));
        placements.addAll(fill(0, 1, 4, 0, 1, 8, stone()));
        placements.add(TopLevelGameTestFixture.block(0, 2, 4, topSlab));
        placements.add(TopLevelGameTestFixture.block(0, 2, 5, topSlab));
        return new TopLevelGameTestFixture(
                "top_low_clearance_step_up_lane_z",
                placements,
                new BlockPos(0, 1, 0),
                Direction.DOWN,
                new BlockPos(0, 2, 8),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture lowClearanceStepUpLaneX() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState topSlab = topSlab();
        placements.addAll(fill(0, 0, 0, 3, 0, 0, stone()));
        placements.addAll(fill(4, 1, 0, 8, 1, 0, stone()));
        placements.add(TopLevelGameTestFixture.block(4, 2, 0, topSlab));
        placements.add(TopLevelGameTestFixture.block(5, 2, 0, topSlab));
        return new TopLevelGameTestFixture(
                "top_low_clearance_step_up_lane_x",
                placements,
                new BlockPos(0, 1, 0),
                Direction.DOWN,
                new BlockPos(8, 2, 0),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture lowClearanceStepUpExtended() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState topSlab = topSlab();
        placements.addAll(fill(0, 0, 0, 0, 0, 4, stone()));
        placements.addAll(fill(0, 1, 5, 0, 1, 10, stone()));
        placements.add(TopLevelGameTestFixture.block(0, 2, 5, topSlab));
        placements.add(TopLevelGameTestFixture.block(0, 2, 6, topSlab));
        placements.add(TopLevelGameTestFixture.block(0, 2, 7, topSlab));
        return new TopLevelGameTestFixture(
                "top_low_clearance_step_up_extended",
                placements,
                new BlockPos(0, 1, 0),
                Direction.DOWN,
                new BlockPos(0, 2, 10),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture lowClearanceDetourReplanZ() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState topSlab = topSlab();
        placements.addAll(fill(0, 0, 0, 2, 0, 10, stone()));
        placements.add(TopLevelGameTestFixture.block(0, 1, 4, stone()));
        placements.add(TopLevelGameTestFixture.block(0, 2, 4, topSlab));
        placements.add(TopLevelGameTestFixture.block(0, 2, 5, topSlab));
        return new TopLevelGameTestFixture(
                "top_v2_low_clearance_detour_replan_z",
                placements,
                new BlockPos(0, 1, 0),
                Direction.DOWN,
                new BlockPos(0, 1, 10),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture lowClearanceDetourReplanX() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState topSlab = topSlab();
        placements.addAll(fill(0, 0, 0, 10, 0, 2, stone()));
        placements.add(TopLevelGameTestFixture.block(4, 1, 0, stone()));
        placements.add(TopLevelGameTestFixture.block(4, 2, 0, topSlab));
        placements.add(TopLevelGameTestFixture.block(5, 2, 0, topSlab));
        return new TopLevelGameTestFixture(
                "top_v2_low_clearance_detour_replan_x",
                placements,
                new BlockPos(0, 1, 0),
                Direction.DOWN,
                new BlockPos(10, 1, 0),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture negativeIronBarsFalseFloorLane() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState ironBars = Blocks.IRON_BARS.defaultBlockState();
        for (int x = 0; x <= 4; x++) {
            placements.add(TopLevelGameTestFixture.block(x, 0, 0, ironBars));
        }
        return new TopLevelGameTestFixture(
                "top_negative_iron_bars_false_floor_lane",
                placements,
                new BlockPos(0, 1, -1),
                Direction.DOWN,
                new BlockPos(4, 1, 1),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture negativeSlabSplitLevelFalseRunway() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState bottomSlab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState()
                .setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState topSlab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState()
                .setValue(SlabBlock.TYPE, SlabType.TOP);
        for (int x = 0; x <= 1; x++) {
            placements.add(TopLevelGameTestFixture.block(x, 0, 0, bottomSlab));
        }
        for (int x = 3; x <= 4; x++) {
            placements.add(TopLevelGameTestFixture.block(x, 0, 0, topSlab));
        }
        return new TopLevelGameTestFixture(
                "top_negative_slab_split_level_false_runway",
                placements,
                new BlockPos(0, 1, -1),
                Direction.DOWN,
                new BlockPos(4, 1, 1),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture negativeTrapdoorThinEdgeTunnel() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState floorTrapdoor = trapdoorFloor();
        BlockState ceilingTrapdoor = trapdoorCeiling();
        for (int x = 0; x <= 4; x++) {
            placements.add(TopLevelGameTestFixture.block(x, 0, 0, floorTrapdoor));
            placements.add(TopLevelGameTestFixture.block(x, 1, 0, ceilingTrapdoor));
        }
        return new TopLevelGameTestFixture(
                "top_negative_trapdoor_thin_edge_tunnel",
                placements,
                new BlockPos(0, 1, 0),
                Direction.DOWN,
                new BlockPos(4, 1, 2),
                Direction.UP,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture negativeFenceSurmountCapped() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        placements.addAll(fill(0, 0, 0, 5, 0, 0, stone()));
        placements.add(TopLevelGameTestFixture.block(3, 1, 0, Blocks.OAK_FENCE.defaultBlockState()));
        placements.add(TopLevelGameTestFixture.block(3, 2, 0, stone()));
        return new TopLevelGameTestFixture(
                "top_negative_fence_surmount_capped",
                placements,
                new BlockPos(0, 1, -1),
                Direction.DOWN,
                new BlockPos(5, 1, 1),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture negativeTrapdoorWallFalseCorridor() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState northWallTrapdoor = trapdoorWallNorth();
        placements.addAll(fill(0, 0, 0, 4, 2, 0, stone()));
        for (int x = 1; x <= 3; x++) {
            for (int y = 0; y <= 2; y++) {
                placements.add(TopLevelGameTestFixture.block(x, y, 1, northWallTrapdoor));
            }
        }
        return new TopLevelGameTestFixture(
                "top_negative_trapdoor_wall_false_corridor",
                placements,
                new BlockPos(0, 1, 1),
                Direction.NORTH,
                new BlockPos(4, 2, 1),
                Direction.NORTH,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture negativeFenceBarsCappedShaft() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        placements.addAll(fill(0, 0, 0, 4, 0, 2, stone()));
        placements.add(TopLevelGameTestFixture.block(1, 1, 1, Blocks.OAK_FENCE.defaultBlockState()));
        placements.add(TopLevelGameTestFixture.block(2, 1, 1, Blocks.IRON_BARS.defaultBlockState()));
        placements.add(TopLevelGameTestFixture.block(1, 2, 1, stone()));
        placements.add(TopLevelGameTestFixture.block(2, 2, 1, stone()));
        return new TopLevelGameTestFixture(
                "top_negative_fence_bars_capped_shaft",
                placements,
                new BlockPos(0, 1, 0),
                Direction.DOWN,
                new BlockPos(4, 1, 2),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture negativeStairCappedRamp() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState stairEast = stairEast();
        placements.addAll(fill(0, 0, 0, 2, 0, 0, stone()));
        placements.add(TopLevelGameTestFixture.block(3, 0, 0, stairEast));
        placements.add(TopLevelGameTestFixture.block(4, 1, 0, stairEast));
        placements.add(TopLevelGameTestFixture.block(4, 2, 0, stone()));
        placements.add(TopLevelGameTestFixture.block(5, 2, 0, stone()));
        return new TopLevelGameTestFixture(
                "top_negative_stair_capped_ramp",
                placements,
                new BlockPos(0, 1, -1),
                Direction.DOWN,
                new BlockPos(5, 2, 1),
                Direction.DOWN,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture negativeSlabStairFullChoke() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState bottomSlab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState()
                .setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState stairEast = stairEast();
        placements.addAll(fill(0, 0, 0, 2, 0, 0, stone()));
        placements.add(TopLevelGameTestFixture.block(2, 0, 1, bottomSlab));
        placements.add(TopLevelGameTestFixture.block(3, 0, 1, bottomSlab));
        placements.add(TopLevelGameTestFixture.block(4, 0, 1, stairEast));
        placements.add(TopLevelGameTestFixture.block(5, 1, 1, stairEast));
        placements.addAll(fill(4, 0, 2, 6, 2, 2, stone()));
        return new TopLevelGameTestFixture(
                "top_negative_slab_stair_full_choke",
                placements,
                new BlockPos(0, 1, -1),
                Direction.DOWN,
                new BlockPos(6, 2, 2),
                Direction.NORTH,
                List.of(),
                List.of()
        );
    }

    private static TopLevelGameTestFixture negativeAllPartialsOverconstrainedAtrium() {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        BlockState bottomSlab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState()
                .setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState stairNorth = stairNorth();
        BlockState floorTrapdoor = trapdoorFloor();
        BlockState northWallTrapdoor = trapdoorWallNorth();
        placements.addAll(fill(0, 0, 0, 7, 0, 3, stone()));
        for (int x = 1; x <= 2; x++) {
            placements.add(TopLevelGameTestFixture.block(x, 0, 1, bottomSlab));
        }
        placements.add(TopLevelGameTestFixture.block(3, 0, 1, stairNorth));
        for (int x = 4; x <= 5; x++) {
            placements.add(TopLevelGameTestFixture.block(x, 0, 1, floorTrapdoor));
        }
        placements.add(TopLevelGameTestFixture.block(2, 1, 2, Blocks.OAK_FENCE.defaultBlockState()));
        for (int x = 4; x <= 6; x++) {
            for (int y = 0; y <= 2; y++) {
                placements.add(TopLevelGameTestFixture.block(x, y, 3, Blocks.IRON_BARS.defaultBlockState()));
            }
        }
        for (int x = 0; x <= 1; x++) {
            for (int y = 0; y <= 2; y++) {
                placements.add(TopLevelGameTestFixture.block(x, y, 3, northWallTrapdoor));
            }
        }
        placements.addAll(fill(1, 2, 1, 6, 2, 1, stone()));
        placements.add(TopLevelGameTestFixture.block(3, 2, 2, stone()));
        return new TopLevelGameTestFixture(
                "top_negative_all_partials_overconstrained_atrium",
                placements,
                new BlockPos(0, 1, 0),
                Direction.DOWN,
                new BlockPos(7, 2, 3),
                Direction.NORTH,
                List.of(),
                List.of()
        );
    }

    private static List<TopLevelGameTestFixture.Placement> fill(int minX, int minY, int minZ,
                                                                int maxX, int maxY, int maxZ,
                                                                BlockState state) {
        List<TopLevelGameTestFixture.Placement> placements = new ArrayList<>();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    placements.add(TopLevelGameTestFixture.block(x, y, z, state));
                }
            }
        }
        return placements;
    }

    private static BlockState stone() {
        return Blocks.STONE.defaultBlockState();
    }

    private static BlockState stairEast() {
        return Blocks.OAK_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.EAST)
                .setValue(StairBlock.HALF, Half.BOTTOM)
                .setValue(StairBlock.SHAPE, StairsShape.STRAIGHT);
    }

    private static BlockState stairNorth() {
        return Blocks.OAK_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.NORTH)
                .setValue(StairBlock.HALF, Half.BOTTOM)
                .setValue(StairBlock.SHAPE, StairsShape.STRAIGHT);
    }

    private static BlockState trapdoorFloor() {
        return Blocks.OAK_TRAPDOOR.defaultBlockState()
                .setValue(TrapDoorBlock.OPEN, false)
                .setValue(TrapDoorBlock.FACING, Direction.NORTH)
                .setValue(TrapDoorBlock.HALF, Half.BOTTOM);
    }

    private static BlockState topSlab() {
        return Blocks.SMOOTH_STONE_SLAB.defaultBlockState()
                .setValue(SlabBlock.TYPE, SlabType.TOP);
    }

    private static BlockState trapdoorCeiling() {
        return Blocks.OAK_TRAPDOOR.defaultBlockState()
                .setValue(TrapDoorBlock.OPEN, false)
                .setValue(TrapDoorBlock.FACING, Direction.NORTH)
                .setValue(TrapDoorBlock.HALF, Half.TOP);
    }

    private static BlockState trapdoorWallNorth() {
        return Blocks.OAK_TRAPDOOR.defaultBlockState()
                .setValue(TrapDoorBlock.OPEN, true)
                .setValue(TrapDoorBlock.FACING, Direction.NORTH)
                .setValue(TrapDoorBlock.HALF, Half.BOTTOM);
    }
}
