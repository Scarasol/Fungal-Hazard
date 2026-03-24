package com.scarasol.fungalhazard.entity.ai.surface.benchmark;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SurfaceSyntheticScenarioFactory {

    private SurfaceSyntheticScenarioFactory() {
    }

    public static List<SurfaceSyntheticScenario> generateSuite(long seed, int targetCount) {
        List<SurfaceSyntheticScenario> scenarios = new ArrayList<>();
        scenarios.addAll(generateStructuredFamilies());

        RandomSource random = RandomSource.create(seed);
        while (scenarios.size() < targetCount) {
            scenarios.add(generateCompositeScenario(random, scenarios.size()));
        }

        Collections.shuffle(scenarios, new java.util.Random(seed));
        if (scenarios.size() > targetCount) {
            return new ArrayList<>(scenarios.subList(0, targetCount));
        }
        return scenarios;
    }

    private static List<SurfaceSyntheticScenario> generateStructuredFamilies() {
        List<SurfaceSyntheticScenario> scenarios = new ArrayList<>();
        scenarios.addAll(generateFloorWallCeiling());
        scenarios.addAll(generateLongBarrierCrossings());
        scenarios.addAll(generateTreeLikeScenarios());
        scenarios.addAll(generateOverhangScenarios());
        scenarios.addAll(generateDiagonalBlockers());
        scenarios.addAll(generateCourtyardScenarios());
        scenarios.addAll(generatePillarTraverseScenarios());
        return scenarios;
    }

    private static List<SurfaceSyntheticScenario> generateFloorWallCeiling() {
        List<SurfaceSyntheticScenario> scenarios = new ArrayList<>();
        for (int floorLength = 5; floorLength <= 10; floorLength++) {
            for (int wallHeight = 3; wallHeight <= 6; wallHeight++) {
                VoxelSurfaceWorldView world = VoxelSurfaceWorldView.builder()
                        .fill(0, 0, 0, floorLength, 0, 4)
                        .fill(floorLength, 1, 0, floorLength, wallHeight, 4)
                        .fill(0, wallHeight + 1, 0, floorLength, wallHeight + 1, 4)
                        .build();
                scenarios.add(new SurfaceSyntheticScenario(
                        "floor_wall_ceiling_" + floorLength + "_" + wallHeight,
                        "floor_wall_ceiling",
                        world,
                        new BlockPos(1, 1, 2),
                        new BlockPos(Math.max(1, floorLength - 2), wallHeight, 2)
                ));
            }
        }
        return scenarios;
    }

    private static List<SurfaceSyntheticScenario> generateLongBarrierCrossings() {
        List<SurfaceSyntheticScenario> scenarios = new ArrayList<>();
        for (int barrierLength = 8; barrierLength <= 24; barrierLength += 4) {
            for (int barrierHeight = 2; barrierHeight <= 4; barrierHeight++) {
                VoxelSurfaceWorldView world = VoxelSurfaceWorldView.builder()
                        .fill(0, 0, 0, barrierLength + 4, 0, 10)
                        .fill(2, 1, 5, barrierLength + 1, barrierHeight, 5)
                        .build();
                scenarios.add(new SurfaceSyntheticScenario(
                        "long_barrier_" + barrierLength + "_" + barrierHeight,
                        "long_barrier",
                        world,
                        new BlockPos((barrierLength + 4) / 2, 1, 2),
                        new BlockPos((barrierLength + 4) / 2, 1, 8)
                ));
            }
        }
        return scenarios;
    }

    private static List<SurfaceSyntheticScenario> generateTreeLikeScenarios() {
        List<SurfaceSyntheticScenario> scenarios = new ArrayList<>();
        for (int trunkHeight = 4; trunkHeight <= 7; trunkHeight++) {
            for (int canopyRadius = 1; canopyRadius <= 2; canopyRadius++) {
                int canopyY = trunkHeight + 1;
                VoxelSurfaceWorldView.Builder builder = VoxelSurfaceWorldView.builder()
                        .fill(0, 0, 0, 12, 0, 12)
                        .fill(6, 1, 6, 6, trunkHeight, 6)
                        .fill(6 - canopyRadius, canopyY, 6 - canopyRadius, 6 + canopyRadius, canopyY, 6 + canopyRadius)
                        .fill(6 - canopyRadius, canopyY + 1, 6 - canopyRadius, 6 + canopyRadius, canopyY + 1, 6 + canopyRadius);
                if (canopyRadius > 1) {
                    builder.fill(5, canopyY + 2, 5, 7, canopyY + 2, 7);
                } else {
                    builder.fill(6, canopyY + 2, 6, 6, canopyY + 2, 6);
                }

                scenarios.add(new SurfaceSyntheticScenario(
                        "tree_like_" + trunkHeight + "_" + canopyRadius,
                        "tree_like",
                        builder.build(),
                        new BlockPos(6, 1, 3),
                        new BlockPos(6, canopyY + 3, 6)
                ));
            }
        }
        return scenarios;
    }

    private static List<SurfaceSyntheticScenario> generateOverhangScenarios() {
        List<SurfaceSyntheticScenario> scenarios = new ArrayList<>();
        for (int width = 6; width <= 10; width += 2) {
            for (int roofHeight = 4; roofHeight <= 6; roofHeight++) {
                VoxelSurfaceWorldView world = VoxelSurfaceWorldView.builder()
                        .fill(0, 0, 0, width + 6, 0, width + 2)
                        .fill(2, 1, 2, 2, roofHeight, width)
                        .fill(2, roofHeight + 1, 2, width + 2, roofHeight + 1, width)
                        .fill(width + 2, 1, width, width + 2, roofHeight - 1, width)
                        .build();
                scenarios.add(new SurfaceSyntheticScenario(
                        "overhang_" + width + "_" + roofHeight,
                        "overhang",
                        world,
                        new BlockPos(1, 1, 3),
                        new BlockPos(width + 1, roofHeight, width - 1)
                ));
            }
        }
        return scenarios;
    }

    private static List<SurfaceSyntheticScenario> generateDiagonalBlockers() {
        List<SurfaceSyntheticScenario> scenarios = new ArrayList<>();
        for (int height = 2; height <= 4; height++) {
            VoxelSurfaceWorldView world = VoxelSurfaceWorldView.builder()
                    .fill(0, 0, 0, 6, 0, 6)
                    .fill(3, 1, 4, 3, height, 4)
                    .fill(2, 1, 3, 2, height, 3)
                    .build();
            scenarios.add(new SurfaceSyntheticScenario(
                    "diagonal_blocker_" + height,
                    "diagonal_blocker",
                    world,
                    new BlockPos(3, 1, 3),
                    new BlockPos(2, 1, 4)
            ));
        }
        return scenarios;
    }

    private static List<SurfaceSyntheticScenario> generateCourtyardScenarios() {
        List<SurfaceSyntheticScenario> scenarios = new ArrayList<>();
        for (int size = 8; size <= 12; size += 2) {
            for (int wallHeight = 3; wallHeight <= 5; wallHeight++) {
                VoxelSurfaceWorldView.Builder builder = VoxelSurfaceWorldView.builder()
                        .fill(0, 0, 0, size, 0, size)
                        .fill(0, 1, 0, size, wallHeight, 0)
                        .fill(0, 1, size, size, wallHeight, size)
                        .fill(0, 1, 0, 0, wallHeight, size)
                        .fill(size, 1, 0, size, wallHeight, size)
                        .fill(2, wallHeight + 1, 2, size - 2, wallHeight + 1, size - 2);
                scenarios.add(new SurfaceSyntheticScenario(
                        "courtyard_" + size + "_" + wallHeight,
                        "courtyard",
                        builder.build(),
                        new BlockPos(1, 1, size / 2),
                        new BlockPos(size / 2, wallHeight, size / 2)
                ));
            }
        }
        return scenarios;
    }

    private static List<SurfaceSyntheticScenario> generatePillarTraverseScenarios() {
        List<SurfaceSyntheticScenario> scenarios = new ArrayList<>();
        for (int pillarCount = 3; pillarCount <= 6; pillarCount++) {
            for (int pillarHeight = 3; pillarHeight <= 5; pillarHeight++) {
                VoxelSurfaceWorldView.Builder builder = VoxelSurfaceWorldView.builder()
                        .fill(0, 0, 0, pillarCount * 3 + 3, 0, 6);
                for (int i = 0; i < pillarCount; i++) {
                    int x = 2 + i * 3;
                    int z = (i % 2 == 0) ? 2 : 4;
                    builder.fill(x, 1, z, x, pillarHeight, z);
                }

                scenarios.add(new SurfaceSyntheticScenario(
                        "pillar_traverse_" + pillarCount + "_" + pillarHeight,
                        "pillar_traverse",
                        builder.build(),
                        new BlockPos(1, 1, 2),
                        new BlockPos(pillarCount * 3, 1, 4)
                ));
            }
        }
        return scenarios;
    }

    private static SurfaceSyntheticScenario generateCompositeScenario(RandomSource random, int index) {
        int width = 20 + random.nextInt(9);
        int depth = 20 + random.nextInt(9);
        int maxHeight = 8 + random.nextInt(5);

        VoxelSurfaceWorldView.Builder builder = VoxelSurfaceWorldView.builder()
                .fill(0, 0, 0, width, 0, depth);

        int wallCount = 3 + random.nextInt(4);
        for (int i = 0; i < wallCount; i++) {
            boolean alongX = random.nextBoolean();
            int x = 2 + random.nextInt(width - 3);
            int z = 2 + random.nextInt(depth - 3);
            int length = 4 + random.nextInt(8);
            int height = 2 + random.nextInt(Math.max(2, maxHeight - 1));
            if (alongX) {
                builder.fill(x, 1, z, Math.min(width - 1, x + length), height, z);
            } else {
                builder.fill(x, 1, z, x, height, Math.min(depth - 1, z + length));
            }
        }

        int pillarCount = 4 + random.nextInt(5);
        for (int i = 0; i < pillarCount; i++) {
            int x = 2 + random.nextInt(width - 3);
            int z = 2 + random.nextInt(depth - 3);
            int height = 3 + random.nextInt(Math.max(2, maxHeight - 2));
            builder.fill(x, 1, z, x, height, z);

            if (random.nextFloat() < 0.5f) {
                int radius = 1 + random.nextInt(2);
                int canopyY = height + 1;
                builder.fill(Math.max(0, x - radius), canopyY, Math.max(0, z - radius), Math.min(width, x + radius), canopyY, Math.min(depth, z + radius));
            }
        }

        int overhangCount = 1 + random.nextInt(3);
        for (int i = 0; i < overhangCount; i++) {
            int x = 2 + random.nextInt(width - 6);
            int z = 2 + random.nextInt(depth - 6);
            int roofHeight = 3 + random.nextInt(Math.max(2, maxHeight - 1));
            int roofWidth = 3 + random.nextInt(4);
            int roofDepth = 3 + random.nextInt(4);
            builder.fill(x, roofHeight, z, Math.min(width, x + roofWidth), roofHeight, Math.min(depth, z + roofDepth));
        }

        int bridgeCount = 1 + random.nextInt(3);
        for (int i = 0; i < bridgeCount; i++) {
            int x = 2 + random.nextInt(width - 6);
            int z = 2 + random.nextInt(depth - 6);
            int length = 3 + random.nextInt(5);
            int height = 2 + random.nextInt(Math.max(2, maxHeight - 1));
            boolean alongX = random.nextBoolean();
            if (alongX) {
                builder.fill(x, height, z, Math.min(width - 1, x + length), height, z);
            } else {
                builder.fill(x, height, z, x, height, Math.min(depth - 1, z + length));
            }
        }

        BlockPos start = new BlockPos(1, 1, 1);
        BlockPos goal = new BlockPos(width - 1, 1, depth - 1);

        return new SurfaceSyntheticScenario(
                "composite_" + index,
                "composite",
                builder.build(),
                start,
                goal
        );
    }
}
