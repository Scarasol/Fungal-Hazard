package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionScenario;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionScenarioCatalog;
import com.scarasol.fungalhazard.entity.ai.surface.execution.framework.TopLevelExecutionTier;
import com.scarasol.fungalhazard.entity.ai.surface.test.GeneratedSurfaceScenarioFactory;
import com.scarasol.fungalhazard.entity.ai.surface.test.GridWorldView;
import com.scarasol.fungalhazard.entity.ai.surface.test.SurfacePathScenario;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TopLevelExecutionFixtureFactory {

    private TopLevelExecutionFixtureFactory() {
    }

    public static Map<String, TopLevelExecutionFixture> createAll() {
        Map<String, TopLevelExecutionFixture> fixtures = new LinkedHashMap<>();

        fixtures.put("top_straight_floor_lane", TopLevelExecutionFixture.planned(
                "top_straight_floor_lane",
                GridWorldView.builder()
                        .fill(0, 0, 0, 6, 0, 2)
                        .build(),
                new BlockPos(1, 1, 1),
                Direction.DOWN,
                new BlockPos(5, 1, 1),
                Direction.DOWN
        ));

        SurfacePathScenario floorToWall = generated("floor_to_wall_4_3_2");
        fixtures.put("top_floor_to_wall_transition", TopLevelExecutionFixture.planned(
                "top_floor_to_wall_transition",
                floorToWall.world(),
                floorToWall.startPos(),
                floorToWall.startSide(),
                floorToWall.goalPos(),
                floorToWall.goalSide()
        ));
        SurfacePathScenario floorToWallBalanced = generated("floor_to_wall_5_4_3");
        fixtures.put("top_floor_to_wall_balanced", TopLevelExecutionFixture.planned(
                "top_floor_to_wall_balanced",
                floorToWallBalanced.world(),
                floorToWallBalanced.startPos(),
                floorToWallBalanced.startSide(),
                floorToWallBalanced.goalPos(),
                floorToWallBalanced.goalSide()
        ));
        SurfacePathScenario floorToWallShortWide = generated("floor_to_wall_5_4_4");
        fixtures.put("top_floor_to_wall_short_wide", TopLevelExecutionFixture.planned(
                "top_floor_to_wall_short_wide",
                floorToWallShortWide.world(),
                floorToWallShortWide.startPos(),
                floorToWallShortWide.startSide(),
                floorToWallShortWide.goalPos(),
                floorToWallShortWide.goalSide()
        ));
        SurfacePathScenario floorToWallTallBalanced = generated("floor_to_wall_6_6_3");
        fixtures.put("top_floor_to_wall_tall_balanced", TopLevelExecutionFixture.planned(
                "top_floor_to_wall_tall_balanced",
                floorToWallTallBalanced.world(),
                floorToWallTallBalanced.startPos(),
                floorToWallTallBalanced.startSide(),
                floorToWallTallBalanced.goalPos(),
                floorToWallTallBalanced.goalSide()
        ));
        SurfacePathScenario floorToWallWide = generated("floor_to_wall_6_5_4");
        fixtures.put("top_floor_to_wall_wide", TopLevelExecutionFixture.planned(
                "top_floor_to_wall_wide",
                floorToWallWide.world(),
                floorToWallWide.startPos(),
                floorToWallWide.startSide(),
                floorToWallWide.goalPos(),
                floorToWallWide.goalSide()
        ));
        SurfacePathScenario floorToWallLongNarrow = generated("floor_to_wall_8_6_2");
        fixtures.put("top_floor_to_wall_long_narrow", TopLevelExecutionFixture.planned(
                "top_floor_to_wall_long_narrow",
                floorToWallLongNarrow.world(),
                floorToWallLongNarrow.startPos(),
                floorToWallLongNarrow.startSide(),
                floorToWallLongNarrow.goalPos(),
                floorToWallLongNarrow.goalSide()
        ));
        SurfacePathScenario floorToWallMaximal = generated("floor_to_wall_8_6_4");
        fixtures.put("top_floor_to_wall_maximal", TopLevelExecutionFixture.planned(
                "top_floor_to_wall_maximal",
                floorToWallMaximal.world(),
                floorToWallMaximal.startPos(),
                floorToWallMaximal.startSide(),
                floorToWallMaximal.goalPos(),
                floorToWallMaximal.goalSide()
        ));
        SurfacePathScenario floorToWallTallTight = generated("floor_to_wall_4_6_2");
        fixtures.put("top_floor_to_wall_tall_tight", TopLevelExecutionFixture.planned(
                "top_floor_to_wall_tall_tight",
                floorToWallTallTight.world(),
                floorToWallTallTight.startPos(),
                floorToWallTallTight.startSide(),
                floorToWallTallTight.goalPos(),
                floorToWallTallTight.goalSide()
        ));

        SurfacePathScenario floorWallCeiling = generated("floor_wall_ceiling_4_3_2");
        fixtures.put("top_wall_to_ceiling_transition", TopLevelExecutionFixture.planned(
                "top_wall_to_ceiling_transition",
                floorWallCeiling.world(),
                floorWallCeiling.startPos(),
                floorWallCeiling.startSide(),
                floorWallCeiling.goalPos(),
                floorWallCeiling.goalSide()
        ));
        SurfacePathScenario floorWallCeilingBalanced = generated("floor_wall_ceiling_5_4_3");
        fixtures.put("top_wall_to_ceiling_balanced", TopLevelExecutionFixture.planned(
                "top_wall_to_ceiling_balanced",
                floorWallCeilingBalanced.world(),
                floorWallCeilingBalanced.startPos(),
                floorWallCeilingBalanced.startSide(),
                floorWallCeilingBalanced.goalPos(),
                floorWallCeilingBalanced.goalSide()
        ));
        SurfacePathScenario floorWallCeilingShortWide = generated("floor_wall_ceiling_5_4_4");
        fixtures.put("top_wall_to_ceiling_short_wide", TopLevelExecutionFixture.planned(
                "top_wall_to_ceiling_short_wide",
                floorWallCeilingShortWide.world(),
                floorWallCeilingShortWide.startPos(),
                floorWallCeilingShortWide.startSide(),
                floorWallCeilingShortWide.goalPos(),
                floorWallCeilingShortWide.goalSide()
        ));
        SurfacePathScenario floorWallCeilingTallBalanced = generated("floor_wall_ceiling_6_5_3");
        fixtures.put("top_wall_to_ceiling_tall_balanced", TopLevelExecutionFixture.planned(
                "top_wall_to_ceiling_tall_balanced",
                floorWallCeilingTallBalanced.world(),
                floorWallCeilingTallBalanced.startPos(),
                floorWallCeilingTallBalanced.startSide(),
                floorWallCeilingTallBalanced.goalPos(),
                floorWallCeilingTallBalanced.goalSide()
        ));
        SurfacePathScenario floorWallCeilingWide = generated("floor_wall_ceiling_6_5_4");
        fixtures.put("top_wall_to_ceiling_wide", TopLevelExecutionFixture.planned(
                "top_wall_to_ceiling_wide",
                floorWallCeilingWide.world(),
                floorWallCeilingWide.startPos(),
                floorWallCeilingWide.startSide(),
                floorWallCeilingWide.goalPos(),
                floorWallCeilingWide.goalSide()
        ));
        SurfacePathScenario floorWallCeilingLongNarrow = generated("floor_wall_ceiling_7_5_2");
        fixtures.put("top_wall_to_ceiling_long_narrow", TopLevelExecutionFixture.planned(
                "top_wall_to_ceiling_long_narrow",
                floorWallCeilingLongNarrow.world(),
                floorWallCeilingLongNarrow.startPos(),
                floorWallCeilingLongNarrow.startSide(),
                floorWallCeilingLongNarrow.goalPos(),
                floorWallCeilingLongNarrow.goalSide()
        ));
        SurfacePathScenario floorWallCeilingMaximal = generated("floor_wall_ceiling_7_5_4");
        fixtures.put("top_wall_to_ceiling_maximal", TopLevelExecutionFixture.planned(
                "top_wall_to_ceiling_maximal",
                floorWallCeilingMaximal.world(),
                floorWallCeilingMaximal.startPos(),
                floorWallCeilingMaximal.startSide(),
                floorWallCeilingMaximal.goalPos(),
                floorWallCeilingMaximal.goalSide()
        ));
        SurfacePathScenario wallTraverse = generated("wall_traverse_6_6");
        fixtures.put("top_wall_traverse_lane", TopLevelExecutionFixture.planned(
                "top_wall_traverse_lane",
                wallTraverse.world(),
                wallTraverse.startPos(),
                wallTraverse.startSide(),
                wallTraverse.goalPos(),
                wallTraverse.goalSide()
        ));
        SurfacePathScenario wallTraverseSquareMid = generated("wall_traverse_7_7");
        fixtures.put("top_wall_traverse_square_mid", TopLevelExecutionFixture.planned(
                "top_wall_traverse_square_mid",
                wallTraverseSquareMid.world(),
                wallTraverseSquareMid.startPos(),
                wallTraverseSquareMid.startSide(),
                wallTraverseSquareMid.goalPos(),
                wallTraverseSquareMid.goalSide()
        ));
        SurfacePathScenario wallTraverseTallNarrow = generated("wall_traverse_8_4");
        fixtures.put("top_wall_traverse_tall_narrow", TopLevelExecutionFixture.planned(
                "top_wall_traverse_tall_narrow",
                wallTraverseTallNarrow.world(),
                wallTraverseTallNarrow.startPos(),
                wallTraverseTallNarrow.startSide(),
                wallTraverseTallNarrow.goalPos(),
                wallTraverseTallNarrow.goalSide()
        ));
        SurfacePathScenario wallTraverseTallLong = generated("wall_traverse_8_8");
        fixtures.put("top_wall_traverse_tall_long", TopLevelExecutionFixture.planned(
                "top_wall_traverse_tall_long",
                wallTraverseTallLong.world(),
                wallTraverseTallLong.startPos(),
                wallTraverseTallLong.startSide(),
                wallTraverseTallLong.goalPos(),
                wallTraverseTallLong.goalSide()
        ));
        SurfacePathScenario wallTraverseWideShort = generated("wall_traverse_4_8");
        fixtures.put("top_wall_traverse_wide_short", TopLevelExecutionFixture.planned(
                "top_wall_traverse_wide_short",
                wallTraverseWideShort.world(),
                wallTraverseWideShort.startPos(),
                wallTraverseWideShort.startSide(),
                wallTraverseWideShort.goalPos(),
                wallTraverseWideShort.goalSide()
        ));

        fixtures.put("top_outer_corner_wrap", TopLevelExecutionFixture.explicit(
                "top_outer_corner_wrap",
                GridWorldView.builder()
                        .block(1, 1, 1)
                        .build(),
                new SurfacePathNode(new BlockPos(0, 1, 1), Direction.EAST),
                new SurfacePathNode(new BlockPos(1, 2, 1), Direction.DOWN)
        ));

        PartialBlockScenario slabRunway = partial("simple_slab_bottom_runway");
        fixtures.put("top_partial_slab_lane", TopLevelExecutionFixture.planned(
                "top_partial_slab_lane",
                slabRunway.world(),
                slabRunway.startPos(),
                slabRunway.startSide(),
                slabRunway.goalPos(),
                slabRunway.goalSide()
        ));
        PartialBlockScenario slabLip = partial("simple_slab_top_lip");
        fixtures.put("top_partial_slab_lip", TopLevelExecutionFixture.planned(
                "top_partial_slab_lip",
                slabLip.world(),
                slabLip.startPos(),
                slabLip.startSide(),
                slabLip.goalPos(),
                slabLip.goalSide()
        ));
        PartialBlockScenario mixedWallLip = partial("mixed_full_top_slab_wall_lip");
        fixtures.put("top_partial_mixed_wall_lip", TopLevelExecutionFixture.planned(
                "top_partial_mixed_wall_lip",
                mixedWallLip.world(),
                mixedWallLip.startPos(),
                mixedWallLip.startSide(),
                mixedWallLip.goalPos(),
                mixedWallLip.goalSide()
        ));
        PartialBlockScenario stairEastRamp = partial("simple_stair_east_ramp");
        fixtures.put("top_partial_stair_east_ramp", TopLevelExecutionFixture.planned(
                "top_partial_stair_east_ramp",
                stairEastRamp.world(),
                stairEastRamp.startPos(),
                stairEastRamp.startSide(),
                stairEastRamp.goalPos(),
                stairEastRamp.goalSide()
        ));
        PartialBlockScenario stairNorthLanding = partial("simple_stair_north_landing");
        fixtures.put("top_partial_stair_north_landing", TopLevelExecutionFixture.planned(
                "top_partial_stair_north_landing",
                stairNorthLanding.world(),
                stairNorthLanding.startPos(),
                stairNorthLanding.startSide(),
                stairNorthLanding.goalPos(),
                stairNorthLanding.goalSide()
        ));
        PartialBlockScenario mixedSlabTransition = partial("mixed_full_slab_floor_transition");
        fixtures.put("top_partial_mixed_slab_transition", TopLevelExecutionFixture.planned(
                "top_partial_mixed_slab_transition",
                mixedSlabTransition.world(),
                mixedSlabTransition.startPos(),
                mixedSlabTransition.startSide(),
                mixedSlabTransition.goalPos(),
                mixedSlabTransition.goalSide()
        ));
        PartialBlockScenario mixedStairFloorRamp = partial("mixed_full_stair_floor_ramp");
        fixtures.put("top_partial_mixed_stair_floor_ramp", TopLevelExecutionFixture.planned(
                "top_partial_mixed_stair_floor_ramp",
                mixedStairFloorRamp.world(),
                mixedStairFloorRamp.startPos(),
                mixedStairFloorRamp.startSide(),
                mixedStairFloorRamp.goalPos(),
                mixedStairFloorRamp.goalSide()
        ));
        PartialBlockScenario mixedStairWallButtress = partial("mixed_full_stair_wall_buttress");
        fixtures.put("top_partial_mixed_stair_wall_buttress", TopLevelExecutionFixture.planned(
                "top_partial_mixed_stair_wall_buttress",
                mixedStairWallButtress.world(),
                mixedStairWallButtress.startPos(),
                mixedStairWallButtress.startSide(),
                mixedStairWallButtress.goalPos(),
                mixedStairWallButtress.goalSide()
        ));
        PartialBlockScenario mixedTrapdoorFloorLip = partial("mixed_full_trapdoor_floor_lip");
        fixtures.put("top_partial_mixed_trapdoor_floor_lip", TopLevelExecutionFixture.planned(
                "top_partial_mixed_trapdoor_floor_lip",
                mixedTrapdoorFloorLip.world(),
                mixedTrapdoorFloorLip.startPos(),
                mixedTrapdoorFloorLip.startSide(),
                mixedTrapdoorFloorLip.goalPos(),
                mixedTrapdoorFloorLip.goalSide()
        ));
        PartialBlockScenario mixedTrapdoorCeilingPocket = partial("mixed_full_trapdoor_ceiling_pocket");
        fixtures.put("top_partial_mixed_trapdoor_ceiling_pocket", TopLevelExecutionFixture.planned(
                "top_partial_mixed_trapdoor_ceiling_pocket",
                mixedTrapdoorCeilingPocket.world(),
                mixedTrapdoorCeilingPocket.startPos(),
                mixedTrapdoorCeilingPocket.startSide(),
                mixedTrapdoorCeilingPocket.goalPos(),
                mixedTrapdoorCeilingPocket.goalSide()
        ));
        PartialBlockScenario mixedFenceFloorIsland = partial("mixed_full_fence_floor_island");
        fixtures.put("top_partial_mixed_fence_floor_island", TopLevelExecutionFixture.planned(
                "top_partial_mixed_fence_floor_island",
                mixedFenceFloorIsland.world(),
                mixedFenceFloorIsland.startPos(),
                mixedFenceFloorIsland.startSide(),
                mixedFenceFloorIsland.goalPos(),
                mixedFenceFloorIsland.goalSide()
        ));
        PartialBlockScenario mixedIronBarsFloorChannel = partial("mixed_full_iron_bars_floor_channel");
        fixtures.put("top_partial_mixed_iron_bars_floor_channel", TopLevelExecutionFixture.planned(
                "top_partial_mixed_iron_bars_floor_channel",
                mixedIronBarsFloorChannel.world(),
                mixedIronBarsFloorChannel.startPos(),
                mixedIronBarsFloorChannel.startSide(),
                mixedIronBarsFloorChannel.goalPos(),
                mixedIronBarsFloorChannel.goalSide()
        ));
        PartialBlockScenario ironBarsWallScreen = partial("simple_iron_bars_wall_screen");
        fixtures.put("top_partial_iron_bars_wall_screen", TopLevelExecutionFixture.planned(
                "top_partial_iron_bars_wall_screen",
                ironBarsWallScreen.world(),
                ironBarsWallScreen.startPos(),
                ironBarsWallScreen.startSide(),
                ironBarsWallScreen.goalPos(),
                ironBarsWallScreen.goalSide()
        ));
        PartialBlockScenario complexFenceBarsChannel = partial("complex_fence_bars_full_channel");
        fixtures.put("top_complex_fence_bars_full_channel", TopLevelExecutionFixture.planned(
                "top_complex_fence_bars_full_channel",
                complexFenceBarsChannel.world(),
                complexFenceBarsChannel.startPos(),
                complexFenceBarsChannel.startSide(),
                complexFenceBarsChannel.goalPos(),
                complexFenceBarsChannel.goalSide()
        ));
        PartialBlockScenario complexTrapdoorCeilingPocket = partial("complex_full_trapdoor_ceiling_pocket");
        fixtures.put("top_complex_full_trapdoor_ceiling_pocket", TopLevelExecutionFixture.planned(
                "top_complex_full_trapdoor_ceiling_pocket",
                complexTrapdoorCeilingPocket.world(),
                complexTrapdoorCeilingPocket.startPos(),
                complexTrapdoorCeilingPocket.startSide(),
                complexTrapdoorCeilingPocket.goalPos(),
                complexTrapdoorCeilingPocket.goalSide()
        ));
        PartialBlockScenario complexSlabStairCorner = partial("complex_slab_stair_full_corner");
        fixtures.put("top_complex_slab_stair_full_corner", TopLevelExecutionFixture.planned(
                "top_complex_slab_stair_full_corner",
                complexSlabStairCorner.world(),
                complexSlabStairCorner.startPos(),
                complexSlabStairCorner.startSide(),
                complexSlabStairCorner.goalPos(),
                complexSlabStairCorner.goalSide()
        ));
        PartialBlockScenario complexStairTrapdoorUTurn = partial("complex_stair_trapdoor_full_u_turn");
        fixtures.put("top_complex_stair_trapdoor_full_u_turn", TopLevelExecutionFixture.planned(
                "top_complex_stair_trapdoor_full_u_turn",
                complexStairTrapdoorUTurn.world(),
                complexStairTrapdoorUTurn.startPos(),
                complexStairTrapdoorUTurn.startSide(),
                complexStairTrapdoorUTurn.goalPos(),
                complexStairTrapdoorUTurn.goalSide()
        ));
        PartialBlockScenario complexFenceRibCorridor = partial("complex_full_fence_rib_corridor");
        fixtures.put("top_complex_full_fence_rib_corridor", TopLevelExecutionFixture.planned(
                "top_complex_full_fence_rib_corridor",
                complexFenceRibCorridor.world(),
                complexFenceRibCorridor.startPos(),
                complexFenceRibCorridor.startSide(),
                complexFenceRibCorridor.goalPos(),
                complexFenceRibCorridor.goalSide()
        ));
        PartialBlockScenario complexSlabFenceBarsBridge = partial("complex_slab_fence_bars_full_bridge");
        fixtures.put("top_complex_slab_fence_bars_full_bridge", TopLevelExecutionFixture.planned(
                "top_complex_slab_fence_bars_full_bridge",
                complexSlabFenceBarsBridge.world(),
                complexSlabFenceBarsBridge.startPos(),
                complexSlabFenceBarsBridge.startSide(),
                complexSlabFenceBarsBridge.goalPos(),
                complexSlabFenceBarsBridge.goalSide()
        ));

        PartialBlockScenario trapdoorFloor = partial("simple_trapdoor_floor_bridge");
        fixtures.put("top_trapdoor_floor_bridge", TopLevelExecutionFixture.planned(
                "top_trapdoor_floor_bridge",
                trapdoorFloor.world(),
                trapdoorFloor.startPos(),
                trapdoorFloor.startSide(),
                trapdoorFloor.goalPos(),
                trapdoorFloor.goalSide()
        ));
        PartialBlockScenario trapdoorCeiling = partial("simple_trapdoor_ceiling_lane");
        fixtures.put("top_trapdoor_ceiling_lane", TopLevelExecutionFixture.planned(
                "top_trapdoor_ceiling_lane",
                trapdoorCeiling.world(),
                trapdoorCeiling.startPos(),
                trapdoorCeiling.startSide(),
                trapdoorCeiling.goalPos(),
                trapdoorCeiling.goalSide()
        ));
        PartialBlockScenario trapdoorWall = partial("simple_trapdoor_wall_panel");
        fixtures.put("top_trapdoor_face_lane", TopLevelExecutionFixture.planned(
                "top_trapdoor_face_lane",
                trapdoorWall.world(),
                trapdoorWall.startPos(),
                trapdoorWall.startSide(),
                trapdoorWall.goalPos(),
                trapdoorWall.goalSide()
        ));

        fixtures.put("top_fence_surmount", TopLevelExecutionFixture.planned(
                "top_fence_surmount",
                ShapeGridWorldView.builder()
                        .block(0, 0, 0, PartialBlockType.FULL_BLOCK)
                        .block(1, 0, 0, PartialBlockType.FULL_BLOCK)
                        .block(2, 0, 0, PartialBlockType.FENCE_CROSS)
                        .block(3, 1, 0, PartialBlockType.BOTTOM_SLAB)
                        .block(4, 1, 0, PartialBlockType.BOTTOM_SLAB)
                        .build(),
                new BlockPos(0, 1, 0),
                Direction.DOWN,
                new BlockPos(4, 2, 0),
                Direction.DOWN,
                List.of(
                        new SurfacePathNode(new BlockPos(0, 1, 0), Direction.DOWN),
                        new SurfacePathNode(new BlockPos(1, 1, 0), Direction.DOWN),
                        new SurfacePathNode(new BlockPos(2, 1, 0), Direction.DOWN),
                        new SurfacePathNode(new BlockPos(3, 2, 0), Direction.DOWN),
                        new SurfacePathNode(new BlockPos(4, 2, 0), Direction.DOWN)
                )
        ));
        fixtures.put("top_low_clearance_step_up_lane_z", lowClearanceStepUpLaneZ());
        fixtures.put("top_low_clearance_step_up_lane_x", lowClearanceStepUpLaneX());
        fixtures.put("top_low_clearance_step_up_extended", lowClearanceStepUpExtended());
        PartialBlockScenario negativeBars = partial("negative_iron_bars_false_floor_lane");
        fixtures.put("top_negative_iron_bars_false_floor_lane", TopLevelExecutionFixture.planned(
                "top_negative_iron_bars_false_floor_lane",
                negativeBars.world(),
                negativeBars.startPos(),
                negativeBars.startSide(),
                negativeBars.goalPos(),
                negativeBars.goalSide()
        ));
        PartialBlockScenario negativeSplitLevelRunway = partial("negative_slab_split_level_false_runway");
        fixtures.put("top_negative_slab_split_level_false_runway", TopLevelExecutionFixture.planned(
                "top_negative_slab_split_level_false_runway",
                negativeSplitLevelRunway.world(),
                negativeSplitLevelRunway.startPos(),
                negativeSplitLevelRunway.startSide(),
                negativeSplitLevelRunway.goalPos(),
                negativeSplitLevelRunway.goalSide()
        ));
        PartialBlockScenario negativeTrapdoorTunnel = partial("negative_trapdoor_thin_edge_tunnel");
        fixtures.put("top_negative_trapdoor_thin_edge_tunnel", TopLevelExecutionFixture.planned(
                "top_negative_trapdoor_thin_edge_tunnel",
                negativeTrapdoorTunnel.world(),
                negativeTrapdoorTunnel.startPos(),
                negativeTrapdoorTunnel.startSide(),
                negativeTrapdoorTunnel.goalPos(),
                negativeTrapdoorTunnel.goalSide()
        ));
        PartialBlockScenario negativeFenceCapped = partial("negative_fence_surmount_capped_barrier");
        fixtures.put("top_negative_fence_surmount_capped", TopLevelExecutionFixture.planned(
                "top_negative_fence_surmount_capped",
                negativeFenceCapped.world(),
                negativeFenceCapped.startPos(),
                negativeFenceCapped.startSide(),
                negativeFenceCapped.goalPos(),
                negativeFenceCapped.goalSide()
        ));
        PartialBlockScenario negativeTrapdoorWallFalseCorridor = partial("negative_trapdoor_wall_false_corridor");
        fixtures.put("top_negative_trapdoor_wall_false_corridor", TopLevelExecutionFixture.planned(
                "top_negative_trapdoor_wall_false_corridor",
                negativeTrapdoorWallFalseCorridor.world(),
                negativeTrapdoorWallFalseCorridor.startPos(),
                negativeTrapdoorWallFalseCorridor.startSide(),
                negativeTrapdoorWallFalseCorridor.goalPos(),
                negativeTrapdoorWallFalseCorridor.goalSide()
        ));
        PartialBlockScenario negativeFenceBarsCappedShaft = partial("negative_fence_bars_capped_shaft");
        fixtures.put("top_negative_fence_bars_capped_shaft", TopLevelExecutionFixture.planned(
                "top_negative_fence_bars_capped_shaft",
                negativeFenceBarsCappedShaft.world(),
                negativeFenceBarsCappedShaft.startPos(),
                negativeFenceBarsCappedShaft.startSide(),
                negativeFenceBarsCappedShaft.goalPos(),
                negativeFenceBarsCappedShaft.goalSide()
        ));
        PartialBlockScenario negativeCappedRamp = partial("negative_stair_capped_ramp");
        fixtures.put("top_negative_stair_capped_ramp", TopLevelExecutionFixture.planned(
                "top_negative_stair_capped_ramp",
                negativeCappedRamp.world(),
                negativeCappedRamp.startPos(),
                negativeCappedRamp.startSide(),
                negativeCappedRamp.goalPos(),
                negativeCappedRamp.goalSide()
        ));
        PartialBlockScenario negativeChoke = partial("negative_slab_stair_full_choke");
        fixtures.put("top_negative_slab_stair_full_choke", TopLevelExecutionFixture.planned(
                "top_negative_slab_stair_full_choke",
                negativeChoke.world(),
                negativeChoke.startPos(),
                negativeChoke.startSide(),
                negativeChoke.goalPos(),
                negativeChoke.goalSide()
        ));
        PartialBlockScenario negativeAllPartialsAtrium = partial("negative_all_partials_overconstrained_atrium");
        fixtures.put("top_negative_all_partials_overconstrained_atrium", TopLevelExecutionFixture.planned(
                "top_negative_all_partials_overconstrained_atrium",
                negativeAllPartialsAtrium.world(),
                negativeAllPartialsAtrium.startPos(),
                negativeAllPartialsAtrium.startSide(),
                negativeAllPartialsAtrium.goalPos(),
                negativeAllPartialsAtrium.goalSide()
        ));

        SurfacePathScenario innerCorner = generated("inner_corner_4_3_2");
        fixtures.put("top_inner_corner_wrap", TopLevelExecutionFixture.planned(
                "top_inner_corner_wrap",
                innerCorner.world(),
                innerCorner.startPos(),
                innerCorner.startSide(),
                innerCorner.goalPos(),
                innerCorner.goalSide()
        ));
        fixtures.put("top_world_change_invalidation", TopLevelExecutionFixture.planned(
                "top_world_change_invalidation",
                MutableGridWorldView.builder()
                        .fill(0, 0, 0, 6, 0, 0)
                        .build(),
                new BlockPos(1, 1, 0),
                Direction.DOWN,
                new BlockPos(5, 1, 0),
                Direction.DOWN
        ));
        fixtures.put("top_recovery_after_stall", TopLevelExecutionFixture.planned(
                "top_recovery_after_stall",
                MutableGridWorldView.builder()
                        .fill(0, 0, 0, 6, 0, 0)
                        .block(6, 1, 0)
                        .build(),
                new BlockPos(1, 1, 0),
                Direction.DOWN,
                new BlockPos(6, 2, 0),
                Direction.DOWN
        ));
        fixtures.put("top_v2_recovery_suffix_rejoin", TopLevelExecutionFixture.planned(
                "top_v2_recovery_suffix_rejoin",
                MutableGridWorldView.builder()
                        .fill(0, 0, 0, 6, 0, 0)
                        .build(),
                new BlockPos(1, 1, 0),
                Direction.DOWN,
                new BlockPos(5, 1, 0),
                Direction.DOWN
        ));
        SurfacePathScenario recoveryAnchorRejoin = generated("floor_to_wall_5_4_3");
        fixtures.put("top_v2_recovery_anchor_rejoin", TopLevelExecutionFixture.planned(
                "top_v2_recovery_anchor_rejoin",
                recoveryAnchorRejoin.world(),
                recoveryAnchorRejoin.startPos(),
                recoveryAnchorRejoin.startSide(),
                recoveryAnchorRejoin.goalPos(),
                recoveryAnchorRejoin.goalSide()
        ));
        fixtures.put("top_v2_recovery_double_invalidation", TopLevelExecutionFixture.planned(
                "top_v2_recovery_double_invalidation",
                MutableGridWorldView.builder()
                        .fill(0, 0, 0, 8, 0, 0)
                        .build(),
                new BlockPos(1, 1, 0),
                Direction.DOWN,
                new BlockPos(7, 1, 0),
                Direction.DOWN
        ));
        fixtures.put("top_v2_low_clearance_detour_replan_z", lowClearanceDetourReplanZ());
        fixtures.put("top_v2_low_clearance_detour_replan_x", lowClearanceDetourReplanX());
        fixtures.put("top_v2_body_routing_small_shortcut_wide_detour_z", bodyRoutingSmallShortcutWideDetourZ());
        fixtures.put("top_v2_body_routing_small_shortcut_wide_detour_x", bodyRoutingSmallShortcutWideDetourX());
        fixtures.put("top_v2_body_routing_small_shortcut_two_wide_detour_z", bodyRoutingSmallShortcutTwoWideDetourZ());
        fixtures.put("top_v2_auto_world_change_short_detour_replan", TopLevelExecutionFixture.planned(
                "top_v2_auto_world_change_short_detour_replan",
                MutableGridWorldView.builder()
                        .fill(0, 0, 0, 6, 0, 2)
                        .build(),
                new BlockPos(1, 1, 1),
                Direction.DOWN,
                new BlockPos(5, 1, 1),
                Direction.DOWN
        ));
        fixtures.put("top_v2_auto_world_change_requires_replan", TopLevelExecutionFixture.planned(
                "top_v2_auto_world_change_requires_replan",
                MutableGridWorldView.builder()
                        .fill(0, 0, 0, 6, 0, 0)
                        .fill(2, 0, 1, 4, 0, 1)
                        .build(),
                new BlockPos(1, 1, 0),
                Direction.DOWN,
                new BlockPos(5, 1, 0),
                Direction.DOWN
        ));
        fixtures.put("top_v2_auto_world_change_no_solution", TopLevelExecutionFixture.planned(
                "top_v2_auto_world_change_no_solution",
                MutableGridWorldView.builder()
                        .fill(0, 0, 0, 6, 0, 0)
                        .build(),
                new BlockPos(1, 1, 0),
                Direction.DOWN,
                new BlockPos(5, 1, 0),
                Direction.DOWN
        ));
        fixtures.put("top_v2_auto_world_change_false_alarm_guard", TopLevelExecutionFixture.planned(
                "top_v2_auto_world_change_false_alarm_guard",
                MutableGridWorldView.builder()
                        .fill(0, 0, 0, 6, 0, 0)
                        .block(3, 0, 3)
                        .build(),
                new BlockPos(1, 1, 0),
                Direction.DOWN,
                new BlockPos(5, 1, 0),
                Direction.DOWN
        ));
        fixtures.put("top_v2_world_change_requires_replan", TopLevelExecutionFixture.planned(
                "top_v2_world_change_requires_replan",
                MutableGridWorldView.builder()
                        .fill(0, 0, 0, 6, 0, 0)
                        .fill(2, 0, 1, 4, 0, 1)
                        .build(),
                new BlockPos(1, 1, 0),
                Direction.DOWN,
                new BlockPos(5, 1, 0),
                Direction.DOWN
        ));
        fixtures.put("top_v2_world_change_no_solution_after_change", TopLevelExecutionFixture.planned(
                "top_v2_world_change_no_solution_after_change",
                MutableGridWorldView.builder()
                        .fill(0, 0, 0, 6, 0, 0)
                        .build(),
                new BlockPos(1, 1, 0),
                Direction.DOWN,
                new BlockPos(5, 1, 0),
                Direction.DOWN
        ));

        addGeneratedFoundationFixtures(fixtures);
        return Map.copyOf(fixtures);
    }

    private static TopLevelExecutionFixture lowClearanceStepUpLaneZ() {
        return TopLevelExecutionFixture.planned(
                "top_low_clearance_step_up_lane_z",
                ShapeGridWorldView.builder()
                        .full(0, 0, 0)
                        .full(0, 0, 1)
                        .full(0, 0, 2)
                        .full(0, 0, 3)
                        .full(0, 1, 4)
                        .full(0, 1, 5)
                        .full(0, 1, 6)
                        .full(0, 1, 7)
                        .full(0, 1, 8)
                        .block(0, 2, 4, PartialBlockType.TOP_SLAB)
                        .block(0, 2, 5, PartialBlockType.TOP_SLAB)
                        .build(),
                new BlockPos(0, 1, 0),
                Direction.DOWN,
                new BlockPos(0, 2, 8),
                Direction.DOWN
        );
    }

    private static TopLevelExecutionFixture lowClearanceStepUpLaneX() {
        return TopLevelExecutionFixture.planned(
                "top_low_clearance_step_up_lane_x",
                ShapeGridWorldView.builder()
                        .full(0, 0, 0)
                        .full(1, 0, 0)
                        .full(2, 0, 0)
                        .full(3, 0, 0)
                        .full(4, 1, 0)
                        .full(5, 1, 0)
                        .full(6, 1, 0)
                        .full(7, 1, 0)
                        .full(8, 1, 0)
                        .block(4, 2, 0, PartialBlockType.TOP_SLAB)
                        .block(5, 2, 0, PartialBlockType.TOP_SLAB)
                        .build(),
                new BlockPos(0, 1, 0),
                Direction.DOWN,
                new BlockPos(8, 2, 0),
                Direction.DOWN
        );
    }

    private static TopLevelExecutionFixture lowClearanceStepUpExtended() {
        return TopLevelExecutionFixture.planned(
                "top_low_clearance_step_up_extended",
                ShapeGridWorldView.builder()
                        .full(0, 0, 0)
                        .full(0, 0, 1)
                        .full(0, 0, 2)
                        .full(0, 0, 3)
                        .full(0, 0, 4)
                        .full(0, 1, 5)
                        .full(0, 1, 6)
                        .full(0, 1, 7)
                        .full(0, 1, 8)
                        .full(0, 1, 9)
                        .full(0, 1, 10)
                        .block(0, 2, 5, PartialBlockType.TOP_SLAB)
                        .block(0, 2, 6, PartialBlockType.TOP_SLAB)
                        .block(0, 2, 7, PartialBlockType.TOP_SLAB)
                        .build(),
                new BlockPos(0, 1, 0),
                Direction.DOWN,
                new BlockPos(0, 2, 10),
                Direction.DOWN
        );
    }

    private static TopLevelExecutionFixture bodyRoutingSmallShortcutWideDetourZ() {
        return TopLevelExecutionFixture.planned(
                "top_v2_body_routing_small_shortcut_wide_detour_z",
                ShapeGridWorldView.builder()
                        .fillFull(0, 0, 0, 0, 0, 8)
                        .fillFull(1, 0, 2, 3, 0, 6)
                        .block(0, 1, 3, PartialBlockType.TOP_SLAB)
                        .block(0, 1, 4, PartialBlockType.TOP_SLAB)
                        .block(0, 1, 5, PartialBlockType.TOP_SLAB)
                        .build(),
                new BlockPos(0, 1, 0),
                Direction.DOWN,
                new BlockPos(0, 1, 8),
                Direction.DOWN
        );
    }

    private static TopLevelExecutionFixture bodyRoutingSmallShortcutWideDetourX() {
        return TopLevelExecutionFixture.planned(
                "top_v2_body_routing_small_shortcut_wide_detour_x",
                ShapeGridWorldView.builder()
                        .fillFull(0, 0, 0, 8, 0, 0)
                        .fillFull(2, 0, 1, 6, 0, 3)
                        .block(3, 1, 0, PartialBlockType.TOP_SLAB)
                        .block(4, 1, 0, PartialBlockType.TOP_SLAB)
                        .block(5, 1, 0, PartialBlockType.TOP_SLAB)
                        .build(),
                new BlockPos(0, 1, 0),
                Direction.DOWN,
                new BlockPos(8, 1, 0),
                Direction.DOWN
        );
    }

    private static TopLevelExecutionFixture bodyRoutingSmallShortcutTwoWideDetourZ() {
        return TopLevelExecutionFixture.planned(
                "top_v2_body_routing_small_shortcut_two_wide_detour_z",
                ShapeGridWorldView.builder()
                        .fillFull(0, 0, 0, 0, 0, 8)
                        .fillFull(1, 0, 2, 2, 0, 6)
                        .block(0, 1, 3, PartialBlockType.TOP_SLAB)
                        .block(0, 1, 4, PartialBlockType.TOP_SLAB)
                        .block(0, 1, 5, PartialBlockType.TOP_SLAB)
                        .build(),
                new BlockPos(0, 1, 0),
                Direction.DOWN,
                new BlockPos(0, 1, 8),
                Direction.DOWN
        );
    }

    private static TopLevelExecutionFixture lowClearanceDetourReplanZ() {
        return TopLevelExecutionFixture.planned(
                "top_v2_low_clearance_detour_replan_z",
                ShapeGridWorldView.builder()
                        .fillFull(0, 0, 0, 2, 0, 10)
                        .full(0, 1, 4)
                        .block(0, 2, 4, PartialBlockType.TOP_SLAB)
                        .block(0, 2, 5, PartialBlockType.TOP_SLAB)
                        .build(),
                new BlockPos(0, 1, 0),
                Direction.DOWN,
                new BlockPos(0, 1, 10),
                Direction.DOWN
        );
    }

    private static TopLevelExecutionFixture lowClearanceDetourReplanX() {
        return TopLevelExecutionFixture.planned(
                "top_v2_low_clearance_detour_replan_x",
                ShapeGridWorldView.builder()
                        .fillFull(0, 0, 0, 10, 0, 2)
                        .full(4, 1, 0)
                        .block(4, 2, 0, PartialBlockType.TOP_SLAB)
                        .block(5, 2, 0, PartialBlockType.TOP_SLAB)
                        .build(),
                new BlockPos(0, 1, 0),
                Direction.DOWN,
                new BlockPos(10, 1, 0),
                Direction.DOWN
        );
    }

    private static SurfacePathScenario generated(String name) {
        return GeneratedSurfaceScenarioFactory.generateAll().stream()
                .filter(scenario -> scenario.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Missing generated top-level fixture source: " + name));
    }

    private static PartialBlockScenario partial(String name) {
        return PartialBlockScenarioFactory.generateAll().stream()
                .filter(scenario -> scenario.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Missing partial-block top-level fixture source: " + name));
    }

    private static void addGeneratedFoundationFixtures(Map<String, TopLevelExecutionFixture> fixtures) {
        for (TopLevelExecutionScenario scenario : TopLevelExecutionScenarioCatalog.forTier(TopLevelExecutionTier.V1_FOUNDATION)) {
            if (!scenario.name().startsWith("top_generated_")) {
                continue;
            }
            if (fixtures.containsKey(scenario.name())) {
                continue;
            }
            SurfacePathScenario source = generated(scenario.sourceKey());
            fixtures.put(scenario.name(), TopLevelExecutionFixture.planned(
                    scenario.name(),
                    source.world(),
                    source.startPos(),
                    source.startSide(),
                    source.goalPos(),
                    source.goalSide()
            ));
        }
    }
}
