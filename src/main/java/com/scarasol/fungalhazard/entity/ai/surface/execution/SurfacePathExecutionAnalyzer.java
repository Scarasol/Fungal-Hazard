package com.scarasol.fungalhazard.entity.ai.surface.execution;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public class SurfacePathExecutionAnalyzer {

    private final LocalTransitionResolver transitionResolver;

    public SurfacePathExecutionAnalyzer() {
        this(new LocalTransitionResolver());
    }

    public SurfacePathExecutionAnalyzer(LocalTransitionResolver transitionResolver) {
        this.transitionResolver = transitionResolver;
    }

    public PathAnalysis analyze(SurfaceWorldView world, SurfaceTraversalBody body, List<SurfacePathNode> path) {
        if (path.size() < 2) {
            return PathAnalysis.success(List.of());
        }

        SurfaceNodeEvaluator evaluator = new SurfaceNodeEvaluator(world, body);
        List<SurfacePathNode> normalized = evaluator.normalizePath(path);
        if (normalized == null) {
            return PathAnalysis.failure(0, List.of(), "path has no connected occupancy-region interpretation");
        }

        Vec3 current = evaluator.anchor(normalized.get(0));
        List<LocalTransitionPlan> plans = new ArrayList<>(normalized.size() - 1);
        for (int i = 1; i < normalized.size(); i++) {
            SurfacePathNode fromNode = normalized.get(i - 1);
            SurfacePathNode toNode = normalized.get(i);

            LocalTransitionPlan plan = transitionResolver.resolve(world, body, evaluator, fromNode, toNode, current);
            if (plan == null) {
                return PathAnalysis.failure(
                        i - 1,
                        plans,
                        "unsupported transition from " + fromNode + " to " + toNode
                                + " [" + transitionResolver.explainResolveFailure(world, body, fromNode, toNode) + "]"
                );
            }

            plans.add(plan);
            current = plan.waypoints().get(plan.waypoints().size() - 1).target();
        }

        return PathAnalysis.success(plans);
    }

    public record PathAnalysis(boolean valid, int failedEdgeIndex, List<LocalTransitionPlan> plans, String message) {
        private static PathAnalysis success(List<LocalTransitionPlan> plans) {
            return new PathAnalysis(true, -1, List.copyOf(plans), "");
        }

        private static PathAnalysis failure(int failedEdgeIndex, List<LocalTransitionPlan> plans, String message) {
            return new PathAnalysis(false, failedEdgeIndex, List.copyOf(plans), message);
        }
    }
}
