package com.scarasol.fungalhazard.entity.ai.surface.casefile;

import net.minecraft.core.Direction;

import java.util.List;
import java.util.Map;

public record SurfaceExecutionCaseDefinition(
        int version,
        String name,
        Anchor startAnchor,
        Anchor goalAnchor,
        List<BlockEntry> blocks
) {

    public SurfaceExecutionCaseDefinition {
        blocks = List.copyOf(blocks);
    }

    public record Anchor(int x, int y, int z, Direction side) {
    }

    public record BlockEntry(int x, int y, int z, String blockId, Map<String, String> properties) {
        public BlockEntry {
            properties = Map.copyOf(properties);
        }
    }
}
