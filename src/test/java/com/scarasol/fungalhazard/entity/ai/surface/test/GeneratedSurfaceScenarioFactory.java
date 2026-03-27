package com.scarasol.fungalhazard.entity.ai.surface.test;

import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionCapabilityTier;
import com.scarasol.fungalhazard.entity.ai.surface.execution.test.ExecutionScenarioFamily;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;

public final class GeneratedSurfaceScenarioFactory {

    private GeneratedSurfaceScenarioFactory() {
    }

    public static List<SurfacePathScenario> generateAll() {
        List<SurfacePathScenario> scenarios = new ArrayList<>();
        scenarios.addAll(generateFloorToWall());
        scenarios.addAll(generateFloorWallCeiling());
        scenarios.addAll(generateWallTraverse());
        scenarios.addAll(generateInnerCorner());
        return scenarios;
    }

    private static List<SurfacePathScenario> generateFloorToWall() {
        List<SurfacePathScenario> scenarios = new ArrayList<>();
        for (int floorLength = 4; floorLength <= 8; floorLength++) {
            for (int wallHeight = 3; wallHeight <= 6; wallHeight++) {
                for (int width = 2; width <= 4; width++) {
                    GridWorldView world = GridWorldView.builder()
                            .fill(0, 0, 0, floorLength, 0, width)
                            .fill(floorLength, 1, 0, floorLength, wallHeight, width)
                            .build();

                    scenarios.add(new SurfacePathScenario(
                            "floor_to_wall_" + floorLength + "_" + wallHeight + "_" + width,
                            ExecutionScenarioFamily.FLOOR_TO_WALL,
                            ExecutionCapabilityTier.V1_FOUNDATION,
                            world,
                            new BlockPos(1, 1, width / 2),
                            Direction.DOWN,
                            new BlockPos(floorLength - 1, wallHeight - 1, width / 2),
                            Direction.EAST,
                            floorLength + wallHeight - 2,
                            true
                    ));
                }
            }
        }
        return scenarios;
    }

    private static List<SurfacePathScenario> generateFloorWallCeiling() {
        List<SurfacePathScenario> scenarios = new ArrayList<>();
        for (int floorLength = 4; floorLength <= 7; floorLength++) {
            for (int wallHeight = 3; wallHeight <= 5; wallHeight++) {
                for (int width = 2; width <= 4; width++) {
                    GridWorldView world = GridWorldView.builder()
                            .fill(0, 0, 0, floorLength, 0, width)
                            .fill(floorLength, 1, 0, floorLength, wallHeight, width)
                            .fill(0, wallHeight + 1, 0, floorLength, wallHeight + 1, width)
                            .build();

                    scenarios.add(new SurfacePathScenario(
                            "floor_wall_ceiling_" + floorLength + "_" + wallHeight + "_" + width,
                            ExecutionScenarioFamily.FLOOR_WALL_CEILING,
                            ExecutionCapabilityTier.V1_FOUNDATION,
                            world,
                            new BlockPos(1, 1, width / 2),
                            Direction.DOWN,
                            new BlockPos(Math.max(1, floorLength - 2), wallHeight, width / 2),
                            Direction.UP,
                            floorLength + wallHeight - 1,
                            true
                    ));
                }
            }
        }
        return scenarios;
    }

    private static List<SurfacePathScenario> generateWallTraverse() {
        List<SurfacePathScenario> scenarios = new ArrayList<>();
        for (int wallHeight = 4; wallHeight <= 8; wallHeight++) {
            for (int wallLength = 4; wallLength <= 8; wallLength++) {
                GridWorldView world = GridWorldView.builder()
                        .fill(0, 0, 0, 0, wallHeight, wallLength)
                        .build();

                scenarios.add(new SurfacePathScenario(
                        "wall_traverse_" + wallHeight + "_" + wallLength,
                        ExecutionScenarioFamily.WALL_TRAVERSE,
                        ExecutionCapabilityTier.V1_FOUNDATION,
                        world,
                        new BlockPos(1, 1, 1),
                        Direction.WEST,
                        new BlockPos(1, wallHeight - 1, wallLength - 1),
                        Direction.WEST,
                        wallHeight + wallLength - 2,
                        false
                ));
            }
        }
        return scenarios;
    }

    private static List<SurfacePathScenario> generateInnerCorner() {
        List<SurfacePathScenario> scenarios = new ArrayList<>();
        for (int floorSize = 4; floorSize <= 7; floorSize++) {
            for (int wallHeight = 3; wallHeight <= 5; wallHeight++) {
                for (int corner = 2; corner <= Math.min(4, floorSize - 1); corner++) {
                    GridWorldView world = GridWorldView.builder()
                            .fill(0, 0, 0, floorSize, 0, floorSize)
                            .fill(corner, 1, 0, corner, wallHeight, corner)
                            .fill(corner, 1, corner, floorSize, wallHeight, corner)
                            .build();

                    scenarios.add(new SurfacePathScenario(
                            "inner_corner_" + floorSize + "_" + wallHeight + "_" + corner,
                            ExecutionScenarioFamily.INNER_CORNER,
                            ExecutionCapabilityTier.V2_ENHANCED,
                            world,
                            new BlockPos(1, 1, 1),
                            Direction.DOWN,
                            new BlockPos(Math.min(floorSize, corner + 1), Math.max(1, wallHeight - 1), Math.min(floorSize, corner + 1)),
                            Direction.NORTH,
                            floorSize + wallHeight - 2,
                            true
                    ));
                }
            }
        }
        return scenarios;
    }
}
