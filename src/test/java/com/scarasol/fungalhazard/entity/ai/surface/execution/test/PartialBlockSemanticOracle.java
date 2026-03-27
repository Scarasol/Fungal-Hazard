package com.scarasol.fungalhazard.entity.ai.surface.execution.test;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class PartialBlockSemanticOracle {

    private static final double BROAD_FACE_MIN_SPAN = 0.75D;
    private static final double NARROW_SUPPORT_MAX_THICKNESS = 0.25D;

    public ValidationResult validate(PartialBlockScenario scenario) {
        Map<PartialBlockCoverageTag, Boolean> features = detectFeatures(scenario.world());
        List<String> missing = new ArrayList<>();

        for (PartialBlockCoverageTag tag : scenario.coverageTags()) {
            if (!features.getOrDefault(tag, false)) {
                missing.add(tag.name());
            }
        }

        if (scenario.isNegative()
                && scenario.coverageTags().stream().noneMatch(tag ->
                tag == PartialBlockCoverageTag.NARROW_SUPPORT_REJECTION
                        || tag == PartialBlockCoverageTag.CAPPED_SURMOUNT_REJECTION
                        || tag == PartialBlockCoverageTag.DISCONTINUOUS_SUPPORT_REJECTION)) {
            missing.add("NEGATIVE_SCENARIO_WITHOUT_NEGATIVE_TAG");
        }

        if (missing.isEmpty()) {
            return new ValidationResult(true, "");
        }
        return new ValidationResult(false, "missing semantic features: " + String.join(", ", missing));
    }

    private Map<PartialBlockCoverageTag, Boolean> detectFeatures(ShapeGridWorldView world) {
        Map<PartialBlockCoverageTag, Boolean> features = new EnumMap<>(PartialBlockCoverageTag.class);
        List<Double> broadFloorHeights = new ArrayList<>();
        for (ShapeGridWorldView.Placement placement : world.placements()) {
            PartialBlockType type = placement.type();
            boolean nonFullShape = type != PartialBlockType.FULL_BLOCK;
            boolean cappedFromAbove = world.blockType(placement.pos().above()) != null;
            double maxY = maxY(type.shape());

            for (AABB box : type.shape().toAabbs()) {
                double dx = box.maxX - box.minX;
                double dy = box.maxY - box.minY;
                double dz = box.maxZ - box.minZ;

                if (dx >= BROAD_FACE_MIN_SPAN && dz >= BROAD_FACE_MIN_SPAN) {
                    features.put(PartialBlockCoverageTag.BROAD_FLOOR_FACE, true);
                    features.put(PartialBlockCoverageTag.BROAD_CEILING_FACE, true);
                    broadFloorHeights.add(placement.pos().getY() + box.maxY);
                }
                if ((dx >= BROAD_FACE_MIN_SPAN && dy >= BROAD_FACE_MIN_SPAN)
                        || (dz >= BROAD_FACE_MIN_SPAN && dy >= BROAD_FACE_MIN_SPAN)) {
                    features.put(PartialBlockCoverageTag.BROAD_WALL_FACE, true);
                }
                if (Math.min(dx, Math.min(dy, dz)) <= NARROW_SUPPORT_MAX_THICKNESS) {
                    features.put(PartialBlockCoverageTag.NARROW_SUPPORT_REJECTION, true);
                }
            }

            if (nonFullShape && maxY >= 1.0D) {
                features.put(PartialBlockCoverageTag.SURMOUNTABLE_BARRIER, true);
                if (cappedFromAbove) {
                    features.put(PartialBlockCoverageTag.CAPPED_SURMOUNT_REJECTION, true);
                }
            }
        }
        if (hasDiscontinuousBroadFloors(broadFloorHeights)) {
            features.put(PartialBlockCoverageTag.DISCONTINUOUS_SUPPORT_REJECTION, true);
        }
        return features;
    }

    private static boolean hasDiscontinuousBroadFloors(List<Double> heights) {
        for (int i = 0; i < heights.size(); i++) {
            for (int j = i + 1; j < heights.size(); j++) {
                if (Math.abs(heights.get(i) - heights.get(j)) >= 0.5D) {
                    return true;
                }
            }
        }
        return false;
    }

    private static double maxY(VoxelShape shape) {
        double max = 0.0D;
        for (AABB box : shape.toAabbs()) {
            max = Math.max(max, box.maxY);
        }
        return max;
    }

    public record ValidationResult(boolean valid, String message) {
    }
}
