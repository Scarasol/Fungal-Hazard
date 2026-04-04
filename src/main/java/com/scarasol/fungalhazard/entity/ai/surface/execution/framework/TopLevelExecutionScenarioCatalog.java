package com.scarasol.fungalhazard.entity.ai.surface.execution.framework;

import java.util.EnumSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class TopLevelExecutionScenarioCatalog {

    private TopLevelExecutionScenarioCatalog() {
    }

    public static List<TopLevelExecutionScenario> all() {
        List<TopLevelExecutionScenario> scenarios = new ArrayList<>(List.of(
                scenario("top_straight_floor_lane", TopLevelExecutionScenarioFamily.STRAIGHT, TopLevelExecutionTier.V1_FOUNDATION, true, "floor_wall_ceiling", "Straight execution across a stable surface lane."),
                scenario("top_floor_to_wall_transition", TopLevelExecutionScenarioFamily.FLOOR_TO_WALL, TopLevelExecutionTier.V1_FOUNDATION, true, "floor_wall_ceiling", "Continuous floor-to-wall transition without visible stop."),
                scenario("top_floor_to_wall_balanced", TopLevelExecutionScenarioFamily.FLOOR_TO_WALL, TopLevelExecutionTier.V1_FOUNDATION, true, "floor_to_wall_5_4_3", "Continuous floor-to-wall transition on a balanced mid-sized layout."),
                scenario("top_floor_to_wall_short_wide", TopLevelExecutionScenarioFamily.FLOOR_TO_WALL, TopLevelExecutionTier.V1_FOUNDATION, true, "floor_to_wall_5_4_4", "Continuous floor-to-wall transition on a short but wide layout."),
                scenario("top_floor_to_wall_tall_balanced", TopLevelExecutionScenarioFamily.FLOOR_TO_WALL, TopLevelExecutionTier.V1_FOUNDATION, true, "floor_to_wall_6_6_3", "Continuous floor-to-wall transition on a tall balanced layout."),
                scenario("top_floor_to_wall_wide", TopLevelExecutionScenarioFamily.FLOOR_TO_WALL, TopLevelExecutionTier.V1_FOUNDATION, true, "floor_to_wall_6_5_4", "Continuous floor-to-wall transition on a wider, taller layout."),
                scenario("top_floor_to_wall_long_narrow", TopLevelExecutionScenarioFamily.FLOOR_TO_WALL, TopLevelExecutionTier.V1_FOUNDATION, true, "floor_to_wall_8_6_2", "Continuous floor-to-wall transition on a long narrow layout."),
                scenario("top_floor_to_wall_maximal", TopLevelExecutionScenarioFamily.FLOOR_TO_WALL, TopLevelExecutionTier.V1_FOUNDATION, true, "floor_to_wall_8_6_4", "Continuous floor-to-wall transition at the largest generated v1 footprint."),
                scenario("top_floor_to_wall_tall_tight", TopLevelExecutionScenarioFamily.FLOOR_TO_WALL, TopLevelExecutionTier.V1_FOUNDATION, true, "floor_to_wall_4_6_2", "Continuous floor-to-wall transition on a tall, tight footprint."),
                scenario("top_wall_to_ceiling_transition", TopLevelExecutionScenarioFamily.WALL_TO_CEILING, TopLevelExecutionTier.V1_FOUNDATION, true, "floor_wall_ceiling", "Continuous wall-to-ceiling transition."),
                scenario("top_wall_to_ceiling_balanced", TopLevelExecutionScenarioFamily.WALL_TO_CEILING, TopLevelExecutionTier.V1_FOUNDATION, true, "floor_wall_ceiling_5_4_3", "Continuous wall-to-ceiling transition on a balanced mid-sized layout."),
                scenario("top_wall_to_ceiling_short_wide", TopLevelExecutionScenarioFamily.WALL_TO_CEILING, TopLevelExecutionTier.V1_FOUNDATION, true, "floor_wall_ceiling_5_4_4", "Continuous wall-to-ceiling transition on a short but wide layout."),
                scenario("top_wall_to_ceiling_tall_balanced", TopLevelExecutionScenarioFamily.WALL_TO_CEILING, TopLevelExecutionTier.V1_FOUNDATION, true, "floor_wall_ceiling_6_5_3", "Continuous wall-to-ceiling transition on a taller balanced layout."),
                scenario("top_wall_to_ceiling_wide", TopLevelExecutionScenarioFamily.WALL_TO_CEILING, TopLevelExecutionTier.V1_FOUNDATION, true, "floor_wall_ceiling_6_5_4", "Continuous wall-to-ceiling transition on a wider, taller layout."),
                scenario("top_wall_to_ceiling_long_narrow", TopLevelExecutionScenarioFamily.WALL_TO_CEILING, TopLevelExecutionTier.V1_FOUNDATION, true, "floor_wall_ceiling_7_5_2", "Continuous wall-to-ceiling transition on a long narrow layout."),
                scenario("top_wall_to_ceiling_maximal", TopLevelExecutionScenarioFamily.WALL_TO_CEILING, TopLevelExecutionTier.V1_FOUNDATION, true, "floor_wall_ceiling_7_5_4", "Continuous wall-to-ceiling transition at the largest generated v1 footprint."),
                scenario("top_wall_traverse_lane", TopLevelExecutionScenarioFamily.WALL_TRAVERSE, TopLevelExecutionTier.V1_FOUNDATION, true, "wall_traverse_6_6", "Traverse a longer wall lane without detaching."),
                scenario("top_wall_traverse_square_mid", TopLevelExecutionScenarioFamily.WALL_TRAVERSE, TopLevelExecutionTier.V1_FOUNDATION, true, "wall_traverse_7_7", "Traverse a square mid-sized wall lane without detaching."),
                scenario("top_wall_traverse_tall_narrow", TopLevelExecutionScenarioFamily.WALL_TRAVERSE, TopLevelExecutionTier.V1_FOUNDATION, true, "wall_traverse_8_4", "Traverse a tall but narrower wall lane without detaching."),
                scenario("top_wall_traverse_tall_long", TopLevelExecutionScenarioFamily.WALL_TRAVERSE, TopLevelExecutionTier.V1_FOUNDATION, true, "wall_traverse_8_8", "Traverse a taller and longer wall lane without detaching."),
                scenario("top_wall_traverse_wide_short", TopLevelExecutionScenarioFamily.WALL_TRAVERSE, TopLevelExecutionTier.V1_FOUNDATION, true, "wall_traverse_4_8", "Traverse a wide but shorter wall lane without detaching."),
                scenario("top_outer_corner_wrap", TopLevelExecutionScenarioFamily.OUTER_CORNER, TopLevelExecutionTier.V1_FOUNDATION, true, "pillar_traverse", "Wrap an outer corner with continuous motion."),
                scenario("top_partial_slab_lane", TopLevelExecutionScenarioFamily.PARTIAL_SUPPORT, TopLevelExecutionTier.V1_FOUNDATION, true, "simple_slab_bottom_runway", "Execute over broad slab support."),
                scenario("top_partial_slab_lip", TopLevelExecutionScenarioFamily.PARTIAL_SUPPORT, TopLevelExecutionTier.V1_FOUNDATION, true, "simple_slab_top_lip", "Execute over a raised top-slab lip and landing."),
                scenario("top_partial_mixed_wall_lip", TopLevelExecutionScenarioFamily.PARTIAL_SUPPORT, TopLevelExecutionTier.V1_FOUNDATION, true, "mixed_full_top_slab_wall_lip", "Execute across a mixed full-block and top-slab wall lip."),
                scenario("top_partial_stair_east_ramp", TopLevelExecutionScenarioFamily.PARTIAL_SUPPORT, TopLevelExecutionTier.V1_FOUNDATION, true, "simple_stair_east_ramp", "Execute up an east-facing stair ramp."),
                scenario("top_partial_stair_north_landing", TopLevelExecutionScenarioFamily.PARTIAL_SUPPORT, TopLevelExecutionTier.V1_FOUNDATION, true, "simple_stair_north_landing", "Execute across a north-facing stair landing."),
                scenario("top_partial_mixed_slab_transition", TopLevelExecutionScenarioFamily.PARTIAL_SUPPORT, TopLevelExecutionTier.V1_FOUNDATION, true, "mixed_full_slab_floor_transition", "Execute from full blocks onto a slab-supported floor transition."),
                scenario("top_partial_mixed_stair_floor_ramp", TopLevelExecutionScenarioFamily.PARTIAL_SUPPORT, TopLevelExecutionTier.V1_FOUNDATION, true, "mixed_full_stair_floor_ramp", "Execute from a full floor into a mixed stair ramp."),
                scenario("top_partial_mixed_stair_wall_buttress", TopLevelExecutionScenarioFamily.PARTIAL_SUPPORT, TopLevelExecutionTier.V1_FOUNDATION, true, "mixed_full_stair_wall_buttress", "Execute across a wall buttress that transitions into stairs."),
                scenario("top_partial_mixed_trapdoor_floor_lip", TopLevelExecutionScenarioFamily.TRAPDOOR_FACE, TopLevelExecutionTier.V1_FOUNDATION, true, "mixed_full_trapdoor_floor_lip", "Execute from full floor support onto a trapdoor floor lip."),
                scenario("top_partial_mixed_trapdoor_ceiling_pocket", TopLevelExecutionScenarioFamily.TRAPDOOR_FACE, TopLevelExecutionTier.V1_FOUNDATION, true, "mixed_full_trapdoor_ceiling_pocket", "Execute below a mixed full-block and trapdoor ceiling pocket."),
                scenario("top_partial_mixed_fence_floor_island", TopLevelExecutionScenarioFamily.PARTIAL_SUPPORT, TopLevelExecutionTier.V1_FOUNDATION, true, "mixed_full_fence_floor_island", "Execute across a full floor interrupted by surmountable fence islands."),
                scenario("top_partial_mixed_iron_bars_floor_channel", TopLevelExecutionScenarioFamily.PARTIAL_SUPPORT, TopLevelExecutionTier.V1_FOUNDATION, true, "mixed_full_iron_bars_floor_channel", "Execute across a full floor cut by narrow iron-bar channels."),
                scenario("top_partial_iron_bars_wall_screen", TopLevelExecutionScenarioFamily.PARTIAL_SUPPORT, TopLevelExecutionTier.V1_FOUNDATION, true, "simple_iron_bars_wall_screen", "Execute across an iron-bars wall screen without promoting it to a false floor."),
                scenario("top_complex_fence_bars_full_channel", TopLevelExecutionScenarioFamily.PARTIAL_SUPPORT, TopLevelExecutionTier.V1_FOUNDATION, true, "complex_fence_bars_full_channel", "Execute through a complex floor channel segmented by fence and iron-bar obstacles."),
                scenario("top_complex_full_trapdoor_ceiling_pocket", TopLevelExecutionScenarioFamily.TRAPDOOR_FACE, TopLevelExecutionTier.V1_FOUNDATION, true, "complex_full_trapdoor_ceiling_pocket", "Execute under a complex ceiling pocket that mixes full blocks and trapdoor faces."),
                scenario("top_complex_slab_stair_full_corner", TopLevelExecutionScenarioFamily.PARTIAL_SUPPORT, TopLevelExecutionTier.V1_FOUNDATION, true, "complex_slab_stair_full_corner", "Execute around a corner where slabs, stairs, and full blocks all contribute support."),
                scenario("top_complex_stair_trapdoor_full_u_turn", TopLevelExecutionScenarioFamily.PARTIAL_SUPPORT, TopLevelExecutionTier.V1_FOUNDATION, true, "complex_stair_trapdoor_full_u_turn", "Execute a U-turn that transitions across stairs, trapdoors, and full blocks."),
                scenario("top_complex_full_fence_rib_corridor", TopLevelExecutionScenarioFamily.PARTIAL_SUPPORT, TopLevelExecutionTier.V1_FOUNDATION, true, "complex_full_fence_rib_corridor", "Execute through a full-floor corridor ribbed by fence columns."),
                scenario("top_complex_slab_fence_bars_full_bridge", TopLevelExecutionScenarioFamily.PARTIAL_SUPPORT, TopLevelExecutionTier.V1_FOUNDATION, true, "complex_slab_fence_bars_full_bridge", "Execute across a full-bridge spine cluttered by slabs, fences, and iron bars."),
                scenario("top_trapdoor_floor_bridge", TopLevelExecutionScenarioFamily.TRAPDOOR_FACE, TopLevelExecutionTier.V1_FOUNDATION, true, "simple_trapdoor_floor_bridge", "Use closed trapdoors as a floor bridge."),
                scenario("top_trapdoor_ceiling_lane", TopLevelExecutionScenarioFamily.TRAPDOOR_FACE, TopLevelExecutionTier.V1_FOUNDATION, true, "simple_trapdoor_ceiling_lane", "Use a broad trapdoor ceiling face as stable upper support."),
                scenario("top_trapdoor_face_lane", TopLevelExecutionScenarioFamily.TRAPDOOR_FACE, TopLevelExecutionTier.V1_FOUNDATION, true, "simple_trapdoor_wall_panel", "Use a broad trapdoor face as stable support."),
                scenario("top_fence_surmount", TopLevelExecutionScenarioFamily.FENCE_SURMOUNT, TopLevelExecutionTier.V1_FOUNDATION, true, "fence_surmount", "Treat a fence as a surmountable obstacle rather than a hard stop."),
                scenario("top_low_clearance_step_up_lane_z", TopLevelExecutionScenarioFamily.LOW_CLEARANCE, TopLevelExecutionTier.V1_FOUNDATION, true, "low_clearance_step_up_lane_z", "A low-ceiling step-up lane where only the smallest body should fit cleanly."),
                scenario("top_low_clearance_step_up_lane_x", TopLevelExecutionScenarioFamily.LOW_CLEARANCE, TopLevelExecutionTier.V1_FOUNDATION, true, "low_clearance_step_up_lane_x", "A rotated low-ceiling step-up lane that should stay body-sensitive in the same way."),
                scenario("top_low_clearance_step_up_extended", TopLevelExecutionScenarioFamily.LOW_CLEARANCE, TopLevelExecutionTier.V1_FOUNDATION, true, "low_clearance_step_up_extended", "A longer low-ceiling step-up approach that still only admits the small body profile."),
                scenario("top_negative_iron_bars_false_floor_lane", TopLevelExecutionScenarioFamily.PARTIAL_NEGATIVE, TopLevelExecutionTier.V1_FOUNDATION, true, "negative_iron_bars_false_floor_lane", "Do not upgrade iron bars into a stable floor lane."),
                scenario("top_negative_slab_split_level_false_runway", TopLevelExecutionScenarioFamily.PARTIAL_NEGATIVE, TopLevelExecutionTier.V1_FOUNDATION, true, "negative_slab_split_level_false_runway", "Reject a split-level slab runway that only appears continuous."),
                scenario("top_negative_trapdoor_thin_edge_tunnel", TopLevelExecutionScenarioFamily.PARTIAL_NEGATIVE, TopLevelExecutionTier.V1_FOUNDATION, true, "negative_trapdoor_thin_edge_tunnel", "Reject a trapdoor tunnel that only offers thin edge contact."),
                scenario("top_negative_fence_surmount_capped", TopLevelExecutionScenarioFamily.PARTIAL_NEGATIVE, TopLevelExecutionTier.V1_FOUNDATION, true, "negative_fence_surmount_capped_barrier", "Reject a fence surmount when a cap removes the vertical clearance."),
                scenario("top_negative_trapdoor_wall_false_corridor", TopLevelExecutionScenarioFamily.PARTIAL_NEGATIVE, TopLevelExecutionTier.V1_FOUNDATION, true, "negative_trapdoor_wall_false_corridor", "Reject a wall-trapdoor false corridor that only appears traversable."),
                scenario("top_negative_fence_bars_capped_shaft", TopLevelExecutionScenarioFamily.PARTIAL_NEGATIVE, TopLevelExecutionTier.V1_FOUNDATION, true, "negative_fence_bars_capped_shaft", "Reject a capped shaft that combines fence surmount and iron-bar squeeze."),
                scenario("top_negative_stair_capped_ramp", TopLevelExecutionScenarioFamily.PARTIAL_NEGATIVE, TopLevelExecutionTier.V1_FOUNDATION, true, "negative_stair_capped_ramp", "Reject a stair ramp that is capped and no longer truly surmountable."),
                scenario("top_negative_slab_stair_full_choke", TopLevelExecutionScenarioFamily.PARTIAL_NEGATIVE, TopLevelExecutionTier.V1_FOUNDATION, true, "negative_slab_stair_full_choke", "Reject a slab-and-stair choke that collapses into an overconstrained path."),
                scenario("top_negative_all_partials_overconstrained_atrium", TopLevelExecutionScenarioFamily.PARTIAL_NEGATIVE, TopLevelExecutionTier.V1_FOUNDATION, true, "negative_all_partials_overconstrained_atrium", "Reject an atrium that packs all partial families into an overconstrained route."),
                scenario("top_inner_corner_wrap", TopLevelExecutionScenarioFamily.INNER_CORNER, TopLevelExecutionTier.V2_ENHANCED, true, "inner_corner", "Handle inner-corner transitions without oscillation."),
                scenario("top_world_change_invalidation", TopLevelExecutionScenarioFamily.WORLD_CHANGE, TopLevelExecutionTier.V2_ENHANCED, true, "world_change", "Invalidate and recover when local support changes at runtime."),
                scenario("top_recovery_after_stall", TopLevelExecutionScenarioFamily.RECOVERY, TopLevelExecutionTier.V2_ENHANCED, true, "recovery", "Recover from a stalled local plan without visible pacing."),
                scenario("top_v2_recovery_suffix_rejoin", TopLevelExecutionScenarioFamily.RECOVERY, TopLevelExecutionTier.V2_ENHANCED, true, "v2_recovery_suffix_rejoin", "Recover by rejoining the remaining suffix of the current edge from the current position."),
                scenario("top_v2_recovery_anchor_rejoin", TopLevelExecutionScenarioFamily.RECOVERY, TopLevelExecutionTier.V2_ENHANCED, true, "v2_recovery_anchor_rejoin", "Recover by discarding a bad mid-transition state and rejoining from the most recent stable anchor."),
                scenario("top_v2_recovery_double_invalidation", TopLevelExecutionScenarioFamily.RECOVERY, TopLevelExecutionTier.V2_ENHANCED, true, "v2_recovery_double_invalidation", "Remain stable across repeated invalidation pulses on the same route."),
                scenario("top_v2_low_clearance_detour_replan_z", TopLevelExecutionScenarioFamily.LOW_CLEARANCE, TopLevelExecutionTier.V2_ENHANCED, true, "v2_low_clearance_detour_replan_z", "When the direct low-clearance step-up only fits the small body, larger bodies should recover by replanning around it."),
                scenario("top_v2_low_clearance_detour_replan_x", TopLevelExecutionScenarioFamily.LOW_CLEARANCE, TopLevelExecutionTier.V2_ENHANCED, true, "v2_low_clearance_detour_replan_x", "The rotated low-clearance detour scenario should likewise replan for larger bodies instead of failing the route."),
                scenario("top_v2_body_routing_small_shortcut_wide_detour_z", TopLevelExecutionScenarioFamily.BODY_ROUTING, TopLevelExecutionTier.V2_ENHANCED, true, "v2_body_routing_small_shortcut_wide_detour_z", "Small should keep the straight low-clearance shortcut, while default and large should plan the adjacent wide detour."),
                scenario("top_v2_body_routing_small_shortcut_wide_detour_x", TopLevelExecutionScenarioFamily.BODY_ROUTING, TopLevelExecutionTier.V2_ENHANCED, true, "v2_body_routing_small_shortcut_wide_detour_x", "The rotated shortcut-vs-wide-detour split should produce the same body-aware lane choice."),
                scenario("top_v2_body_routing_small_shortcut_two_wide_detour_z", TopLevelExecutionScenarioFamily.BODY_ROUTING, TopLevelExecutionTier.V2_ENHANCED, true, "v2_body_routing_small_shortcut_two_wide_detour_z", "Small should keep the shortcut, default should take the two-wide detour, and large should remain unsolved because the bypass is still too narrow."),
                scenario("top_v2_auto_world_change_short_detour_replan", TopLevelExecutionScenarioFamily.WORLD_CHANGE, TopLevelExecutionTier.V2_ENHANCED, true, "v2_auto_world_change_short_detour_replan", "Automatically detect a nearby support break and replan through an adjacent lane without an explicit invalidation signal."),
                scenario("top_v2_auto_world_change_requires_replan", TopLevelExecutionScenarioFamily.WORLD_CHANGE, TopLevelExecutionTier.V2_ENHANCED, true, "v2_auto_world_change_requires_replan", "Automatically detect a route break that requires abandoning the original path and taking a new detour."),
                scenario("top_v2_auto_world_change_no_solution", TopLevelExecutionScenarioFamily.WORLD_CHANGE, TopLevelExecutionTier.V2_ENHANCED, true, "v2_auto_world_change_no_solution", "Automatically fail when a runtime world change destroys the only valid route."),
                scenario("top_v2_auto_world_change_false_alarm_guard", TopLevelExecutionScenarioFamily.WORLD_CHANGE, TopLevelExecutionTier.V2_ENHANCED, true, "v2_auto_world_change_false_alarm_guard", "Ignore unrelated world changes that should not invalidate the current plan."),
                scenario("top_v2_world_change_requires_replan", TopLevelExecutionScenarioFamily.WORLD_CHANGE, TopLevelExecutionTier.V2_ENHANCED, true, "v2_world_change_requires_replan", "Recover after runtime support loss by abandoning the original route and taking a newly valid detour."),
                scenario("top_v2_world_change_no_solution_after_change", TopLevelExecutionScenarioFamily.WORLD_CHANGE, TopLevelExecutionTier.V2_ENHANCED, true, "v2_world_change_no_solution_after_change", "Fail cleanly when runtime world changes destroy the only valid route.")
        ));
        scenarios.addAll(generateRemainingV1FoundationGeneratedScenarios());
        return List.copyOf(scenarios);
    }

    public static List<TopLevelExecutionScenario> forTier(TopLevelExecutionTier tier) {
        return all().stream()
                .filter(scenario -> scenario.isIncludedIn(tier))
                .toList();
    }

    private static TopLevelExecutionScenario scenario(String name,
                                                      TopLevelExecutionScenarioFamily family,
                                                      TopLevelExecutionTier tier,
                                                      boolean requiresGameTest,
                                                      String sourceKey,
                                                      String description) {
        return new TopLevelExecutionScenario(
                name,
                family,
                tier,
                requiresGameTest,
                sourceKey,
                description,
                EnumSet.of(
                        TopLevelExecutionMetric.CORRECTNESS,
                        TopLevelExecutionMetric.RUNTIME_TICKS,
                        TopLevelExecutionMetric.PATH_NODE_COUNT,
                        TopLevelExecutionMetric.STEP_COUNT,
                        TopLevelExecutionMetric.AVERAGE_STEP_LENGTH,
                        TopLevelExecutionMetric.PAUSE_TICKS,
                        TopLevelExecutionMetric.MAX_PAUSE_STREAK,
                        TopLevelExecutionMetric.RECOVERY_COUNT,
                        TopLevelExecutionMetric.REPLAN_COUNT
                )
        );
    }

    private static List<TopLevelExecutionScenario> generateRemainingV1FoundationGeneratedScenarios() {
        List<TopLevelExecutionScenario> scenarios = new ArrayList<>();
        Set<String> includedFloorToWall = Set.of(
                "floor_wall_ceiling",
                "floor_to_wall_5_4_3",
                "floor_to_wall_5_4_4",
                "floor_to_wall_6_6_3",
                "floor_to_wall_6_5_4",
                "floor_to_wall_8_6_2",
                "floor_to_wall_8_6_4",
                "floor_to_wall_4_6_2"
        );
        Set<String> includedFloorWallCeiling = Set.of(
                "floor_wall_ceiling",
                "floor_wall_ceiling_5_4_3",
                "floor_wall_ceiling_5_4_4",
                "floor_wall_ceiling_6_5_3",
                "floor_wall_ceiling_6_5_4",
                "floor_wall_ceiling_7_5_2",
                "floor_wall_ceiling_7_5_4"
        );
        Set<String> includedWallTraverse = Set.of(
                "wall_traverse_6_6",
                "wall_traverse_7_7",
                "wall_traverse_8_4",
                "wall_traverse_8_8",
                "wall_traverse_4_8"
        );

        for (int floorLength = 4; floorLength <= 8; floorLength++) {
            for (int wallHeight = 3; wallHeight <= 6; wallHeight++) {
                for (int width = 2; width <= 4; width++) {
                    String sourceKey = "floor_to_wall_" + floorLength + "_" + wallHeight + "_" + width;
                    if (includedFloorToWall.contains(sourceKey)) {
                        continue;
                    }
                    scenarios.add(scenario(
                            "top_generated_" + sourceKey,
                            TopLevelExecutionScenarioFamily.FLOOR_TO_WALL,
                            TopLevelExecutionTier.V1_FOUNDATION,
                            true,
                            sourceKey,
                            "Generated floor-to-wall foundation scenario for top-level execution coverage."
                    ));
                }
            }
        }

        for (int floorLength = 4; floorLength <= 7; floorLength++) {
            for (int wallHeight = 3; wallHeight <= 5; wallHeight++) {
                for (int width = 2; width <= 4; width++) {
                    String sourceKey = "floor_wall_ceiling_" + floorLength + "_" + wallHeight + "_" + width;
                    if (includedFloorWallCeiling.contains(sourceKey)) {
                        continue;
                    }
                    scenarios.add(scenario(
                            "top_generated_" + sourceKey,
                            TopLevelExecutionScenarioFamily.WALL_TO_CEILING,
                            TopLevelExecutionTier.V1_FOUNDATION,
                            true,
                            sourceKey,
                            "Generated floor-wall-ceiling foundation scenario for top-level execution coverage."
                    ));
                }
            }
        }

        for (int wallHeight = 4; wallHeight <= 8; wallHeight++) {
            for (int wallLength = 4; wallLength <= 8; wallLength++) {
                String sourceKey = "wall_traverse_" + wallHeight + "_" + wallLength;
                if (includedWallTraverse.contains(sourceKey)) {
                    continue;
                }
                scenarios.add(scenario(
                        "top_generated_" + sourceKey,
                        TopLevelExecutionScenarioFamily.WALL_TRAVERSE,
                        TopLevelExecutionTier.V1_FOUNDATION,
                        true,
                        sourceKey,
                        "Generated wall-traverse foundation scenario for top-level execution coverage."
                ));
            }
        }
        return scenarios;
    }
}
