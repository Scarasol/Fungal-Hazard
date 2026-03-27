package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class PartialBlockExecutionScenarioFactory {

    private PartialBlockExecutionScenarioFactory() {
    }

    public static List<PartialBlockScenario> generateAll() {
        Map<String, PartialBlockScenario> catalog = new LinkedHashMap<>();
        for (PartialBlockScenario scenario : PartialBlockScenarioFactory.generateAll()) {
            catalog.put(scenario.name(), scenario);
        }

        List<PartialBlockScenario> scenarios = new ArrayList<>();
        include(catalog, scenarios,
                "simple_slab_bottom_runway",
                "simple_slab_top_lip",
                "simple_trapdoor_floor_bridge",
                "simple_trapdoor_ceiling_lane",
                "simple_trapdoor_wall_panel",
                "mixed_full_top_slab_wall_lip",
                "negative_slab_split_level_false_runway",
                "negative_iron_bars_false_floor_lane",
                "negative_stair_capped_ramp",
                "negative_slab_stair_full_choke",
                "negative_all_partials_overconstrained_atrium"
        );

        return List.copyOf(scenarios);
    }

    private static void include(Map<String, PartialBlockScenario> catalog, List<PartialBlockScenario> output, String... names) {
        for (String name : names) {
            PartialBlockScenario scenario = catalog.get(name);
            if (scenario == null) {
                throw new IllegalStateException("Missing partial-block catalog scenario: " + name);
            }
            output.add(scenario);
        }
    }
}
