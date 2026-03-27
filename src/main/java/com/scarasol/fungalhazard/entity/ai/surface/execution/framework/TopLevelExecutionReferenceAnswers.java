package com.scarasol.fungalhazard.entity.ai.surface.execution.framework;

import java.util.Map;

public final class TopLevelExecutionReferenceAnswers {

    private static final Map<String, ScenarioExpectation> V1_FOUNDATION = Map.ofEntries(
            Map.entry("top_straight_floor_lane", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_floor_to_wall_transition", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_floor_to_wall_balanced", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_floor_to_wall_short_wide", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_floor_to_wall_tall_balanced", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_floor_to_wall_wide", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_floor_to_wall_long_narrow", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_floor_to_wall_maximal", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_floor_to_wall_tall_tight", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_wall_to_ceiling_transition", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_wall_to_ceiling_balanced", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_wall_to_ceiling_short_wide", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_wall_to_ceiling_tall_balanced", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_wall_to_ceiling_wide", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_wall_to_ceiling_long_narrow", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_wall_to_ceiling_maximal", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_wall_traverse_lane", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_wall_traverse_square_mid", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_wall_traverse_tall_narrow", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_wall_traverse_tall_long", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_wall_traverse_wide_short", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_outer_corner_wrap", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_partial_slab_lane", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_partial_slab_lip", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_partial_mixed_wall_lip", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            // The 1-block-wide east stair runway is traversable for small/default bodies, but the 2.4x1.5
            // large body overlaps the raised third stair before completing edge 0, so it is geometrically unsolved.
            Map.entry("top_partial_stair_east_ramp", ScenarioExpectation.byBody(
                    ExpectedStatus.PASSED,
                    ExpectedStatus.PASSED,
                    ExpectedStatus.FAILED
            )),
            Map.entry("top_partial_stair_north_landing", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_partial_mixed_slab_transition", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            // The mixed stair floor ramp leaves enough lateral escape for small/default bodies, but the 2.4x1.5
            // large body collides on the final rise into the stair-supported landing.
            Map.entry("top_partial_mixed_stair_floor_ramp", ScenarioExpectation.byBody(
                    ExpectedStatus.PASSED,
                    ExpectedStatus.PASSED,
                    ExpectedStatus.FAILED
            )),
            // The mixed wall buttress route is solvable for the small body, while default/large bodies collide
            // on the stair-buttress handoff and should be treated as unsolved in the current geometry.
            Map.entry("top_partial_mixed_stair_wall_buttress", ScenarioExpectation.byBody(
                    ExpectedStatus.PASSED,
                    ExpectedStatus.FAILED,
                    ExpectedStatus.FAILED
            )),
            Map.entry("top_partial_mixed_trapdoor_floor_lip", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_partial_mixed_trapdoor_ceiling_pocket", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            // The fence-island strip remains solvable for small/default bodies, but the 2.4x1.5 large body cannot
            // complete the repeated one-block-width surmounts on the narrow strip.
            Map.entry("top_partial_mixed_fence_floor_island", ScenarioExpectation.byBody(
                    ExpectedStatus.PASSED,
                    ExpectedStatus.PASSED,
                    ExpectedStatus.FAILED
            )),
            // The iron-bar channel still leaves a usable detour for small/default bodies, while the large body
            // collides immediately when trying to enter the narrow wall-side route.
            Map.entry("top_partial_mixed_iron_bars_floor_channel", ScenarioExpectation.byBody(
                    ExpectedStatus.PASSED,
                    ExpectedStatus.PASSED,
                    ExpectedStatus.FAILED
            )),
            // This wall-side iron-bars screen remains broad enough for all tracked bodies because the traversal
            // is along the screen face rather than through a one-block floor choke.
            Map.entry("top_partial_iron_bars_wall_screen", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            // This floor channel keeps wide escape lanes around the fence and iron-bar islands for all tracked bodies.
            Map.entry("top_complex_fence_bars_full_channel", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            // The ceiling pocket remains viable for small/default bodies, while the large body still loses
            // support on the pocket handoff before reaching the far side.
            Map.entry("top_complex_full_trapdoor_ceiling_pocket", ScenarioExpectation.byBody(
                    ExpectedStatus.PASSED,
                    ExpectedStatus.PASSED,
                    ExpectedStatus.FAILED
            )),
            // The corner route remains solvable only for the small body; default and large bodies jam on
            // the stair-to-wall handoff at the end of the corner.
            Map.entry("top_complex_slab_stair_full_corner", ScenarioExpectation.byBody(
                    ExpectedStatus.PASSED,
                    ExpectedStatus.FAILED,
                    ExpectedStatus.FAILED
            )),
            // The U-turn is only stable for the default body in the current geometry; the small body drops support
            // at the final turn and the large body cannot fit through the bend cleanly.
            Map.entry("top_complex_stair_trapdoor_full_u_turn", ScenarioExpectation.byBody(
                    ExpectedStatus.FAILED,
                    ExpectedStatus.PASSED,
                    ExpectedStatus.FAILED
            )),
            // The ribbed corridor keeps a full-width floor pad around every fence rib, so all tracked bodies should
            // still complete it even though the local planner must route around repeated vertical obstacles.
            Map.entry("top_complex_full_fence_rib_corridor", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            // Small/default bodies can still use the bridge spine, but the 2.4x1.5 large body runs out of clearance
            // once the fence-and-bars clutter forces it back onto the one-block-wide centerline.
            Map.entry("top_complex_slab_fence_bars_full_bridge", ScenarioExpectation.byBody(
                    ExpectedStatus.PASSED,
                    ExpectedStatus.PASSED,
                    ExpectedStatus.FAILED
            )),
            Map.entry("top_trapdoor_floor_bridge", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_trapdoor_ceiling_lane", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            Map.entry("top_trapdoor_face_lane", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            // Current fixture has open lateral space, no ceiling cap, and a two-slab landing.
            // For this geometry the fence is a surmountable obstacle for all tracked body profiles.
            Map.entry("top_fence_surmount", ScenarioExpectation.byBody(
                    ExpectedStatus.PASSED,
                    ExpectedStatus.PASSED,
                    ExpectedStatus.PASSED
            )),
            // The lane forces a one-block rise underneath a low lintel. The small body can still thread the rise,
            // while default and large bodies should be rejected on clearance.
            Map.entry("top_low_clearance_step_up_lane_z", ScenarioExpectation.byBody(
                    ExpectedStatus.PASSED,
                    ExpectedStatus.FAILED,
                    ExpectedStatus.FAILED
            )),
            Map.entry("top_low_clearance_step_up_lane_x", ScenarioExpectation.byBody(
                    ExpectedStatus.PASSED,
                    ExpectedStatus.FAILED,
                    ExpectedStatus.FAILED
            )),
            Map.entry("top_low_clearance_step_up_extended", ScenarioExpectation.byBody(
                    ExpectedStatus.PASSED,
                    ExpectedStatus.FAILED,
                    ExpectedStatus.FAILED
            )),
            Map.entry("top_negative_iron_bars_false_floor_lane", ScenarioExpectation.all(ExpectedStatus.FAILED)),
            // The split-level lip is discontinuous enough that no tracked body should treat it as one clean runway.
            Map.entry("top_negative_slab_split_level_false_runway", ScenarioExpectation.all(ExpectedStatus.FAILED)),
            // The current fixture does not force a ceiling handoff; all tracked body sizes can complete it
            // by staying on the broad trapdoor floor face, so the end-to-end top-level answer is PASS.
            Map.entry("top_negative_trapdoor_thin_edge_tunnel", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            // With the canonical isolated-fence collision shape, the capped barrier still leaves a side detour
            // for small/default bodies, while the large body remains blocked.
            Map.entry("top_negative_fence_surmount_capped", ScenarioExpectation.byBody(
                    ExpectedStatus.PASSED,
                    ExpectedStatus.PASSED,
                    ExpectedStatus.FAILED
            )),
            // The false corridor still admits a small-body ceiling-to-wall detour, but default/large bodies
            // correctly collide before completing the first handoff.
            Map.entry("top_negative_trapdoor_wall_false_corridor", ScenarioExpectation.byBody(
                    ExpectedStatus.PASSED,
                    ExpectedStatus.FAILED,
                    ExpectedStatus.FAILED
            )),
            // The current shaft fixture leaves a full-floor perimeter detour around the capped fence-and-bars pair,
            // so all tracked body sizes can complete it by routing around the obstacle core.
            Map.entry("top_negative_fence_bars_capped_shaft", ScenarioExpectation.all(ExpectedStatus.PASSED)),
            // This capped ramp still leaves an open underside-and-flank detour that the small body can route through,
            // while default and large remain correctly blocked by the capped stair stack.
            Map.entry("top_negative_stair_capped_ramp", ScenarioExpectation.byBody(
                    ExpectedStatus.PASSED,
                    ExpectedStatus.FAILED,
                    ExpectedStatus.FAILED
            )),
            // The current choke still leaves a narrow side-and-wall detour that only the small body profile
            // can complete; default and large bodies remain correctly blocked.
            Map.entry("top_negative_slab_stair_full_choke", ScenarioExpectation.byBody(
                    ExpectedStatus.PASSED,
                    ExpectedStatus.FAILED,
                    ExpectedStatus.FAILED
            )),
            // The current atrium fixture also leaves a complete full-floor perimeter around the partial-block core,
            // so all tracked body sizes can still route to the goal without entering the constrained center lane.
            Map.entry("top_negative_all_partials_overconstrained_atrium", ScenarioExpectation.all(ExpectedStatus.PASSED))
    );

    private TopLevelExecutionReferenceAnswers() {
    }

    public static ExpectedStatus expectedV1Foundation(String bodyProfile, String scenarioName) {
        if (scenarioName.startsWith("top_generated_floor_to_wall_")
                || scenarioName.startsWith("top_generated_floor_wall_ceiling_")
                || scenarioName.startsWith("top_generated_wall_traverse_")) {
            return ExpectedStatus.PASSED;
        }
        ScenarioExpectation expectation = V1_FOUNDATION.get(scenarioName);
        if (expectation == null) {
            throw new IllegalArgumentException("No v1 foundation reference answer for scenario: " + scenarioName);
        }
        return expectation.forBody(bodyProfile);
    }

    public static ExpectedStatus expectedV2Enhanced(String bodyProfile, String scenarioName) {
        return switch (scenarioName) {
            case "top_inner_corner_wrap",
                 "top_world_change_invalidation",
                 "top_recovery_after_stall",
                 "top_v2_recovery_suffix_rejoin",
                 "top_v2_recovery_anchor_rejoin",
                 "top_v2_recovery_double_invalidation",
                 "top_v2_low_clearance_detour_replan_z",
                 "top_v2_low_clearance_detour_replan_x",
                 "top_v2_auto_world_change_local_recovery",
                 "top_v2_auto_world_change_requires_replan",
                 "top_v2_auto_world_change_false_alarm_guard",
                 "top_v2_world_change_requires_replan" -> ExpectedStatus.PASSED;
            case "top_v2_auto_world_change_no_solution",
                 "top_v2_world_change_no_solution_after_change" -> ExpectedStatus.FAILED;
            default -> expectedV1Foundation(bodyProfile, scenarioName);
        };
    }

    public enum ExpectedStatus {
        PASSED,
        FAILED
    }

    private record ScenarioExpectation(ExpectedStatus small, ExpectedStatus defaultBody, ExpectedStatus large) {
        private static ScenarioExpectation all(ExpectedStatus status) {
            return new ScenarioExpectation(status, status, status);
        }

        private static ScenarioExpectation byBody(ExpectedStatus small, ExpectedStatus defaultBody, ExpectedStatus large) {
            return new ScenarioExpectation(small, defaultBody, large);
        }

        private ExpectedStatus forBody(String bodyProfile) {
            return switch (bodyProfile) {
                case "small" -> small;
                case "default" -> defaultBody;
                case "large" -> large;
                default -> throw new IllegalArgumentException("Unknown body profile: " + bodyProfile);
            };
        }
    }
}
