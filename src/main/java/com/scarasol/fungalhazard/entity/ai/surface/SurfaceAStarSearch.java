package com.scarasol.fungalhazard.entity.ai.surface;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/** Shared A* engine; traversal semantics remain in each caller's node evaluator. */
public final class SurfaceAStarSearch {

    private SurfaceAStarSearch() {
    }

    @Nullable
    public static List<SurfacePathNode> find(SurfacePathNode start,
                                             SurfacePathNode goal,
                                             int maxExpansions,
                                             Heuristic heuristic,
                                             NeighborProvider neighborProvider) {
        return findAny(
                List.of(start),
                Set.of(goal),
                maxExpansions,
                current -> heuristic.estimate(current, goal),
                neighborProvider
        );
    }

    @Nullable
    public static List<SurfacePathNode> findAny(List<SurfacePathNode> starts,
                                                Set<SurfacePathNode> goals,
                                                int maxExpansions,
                                                GoalHeuristic heuristic,
                                                NeighborProvider neighborProvider) {
        if (starts.isEmpty() || goals.isEmpty()) {
            return null;
        }

        PriorityQueue<NodeRecord> openSet = new PriorityQueue<>(Comparator.comparingDouble(NodeRecord::fScore));
        Map<SurfacePathNode, SurfacePathNode> cameFrom = new HashMap<>();
        Map<SurfacePathNode, Float> gScore = new HashMap<>();

        for (SurfacePathNode start : starts) {
            if (gScore.putIfAbsent(start, 0.0F) == null) {
                openSet.add(new NodeRecord(start, heuristic.estimate(start), 0.0F));
            }
        }

        int expansions = 0;
        while (!openSet.isEmpty() && expansions++ < maxExpansions) {
            NodeRecord record = openSet.poll();
            SurfacePathNode current = record.node();
            float currentScore = gScore.getOrDefault(current, Float.POSITIVE_INFINITY);
            if (record.gScore() > currentScore) {
                continue;
            }

            if (goals.contains(current)) {
                return reconstructPath(cameFrom, current);
            }

            for (Neighbor neighbor : neighborProvider.neighbors(current, currentScore)) {
                float tentative = currentScore + neighbor.cost();
                if (tentative < gScore.getOrDefault(neighbor.node(), Float.POSITIVE_INFINITY)) {
                    cameFrom.put(neighbor.node(), current);
                    gScore.put(neighbor.node(), tentative);
                    openSet.add(new NodeRecord(
                            neighbor.node(),
                            tentative + heuristic.estimate(neighbor.node()),
                            tentative
                    ));
                }
            }
        }

        return null;
    }

    private static List<SurfacePathNode> reconstructPath(Map<SurfacePathNode, SurfacePathNode> cameFrom,
                                                          SurfacePathNode current) {
        List<SurfacePathNode> resolved = new ArrayList<>();
        SurfacePathNode cursor = current;
        while (cursor != null) {
            resolved.add(0, cursor);
            cursor = cameFrom.get(cursor);
        }
        return List.copyOf(resolved);
    }

    @FunctionalInterface
    public interface Heuristic {
        float estimate(SurfacePathNode current, SurfacePathNode goal);
    }

    @FunctionalInterface
    public interface GoalHeuristic {
        float estimate(SurfacePathNode current);
    }

    @FunctionalInterface
    public interface NeighborProvider {
        List<Neighbor> neighbors(SurfacePathNode current, float currentScore);
    }

    public record Neighbor(SurfacePathNode node, float cost) {
    }

    private record NodeRecord(SurfacePathNode node, float fScore, float gScore) {
    }
}
