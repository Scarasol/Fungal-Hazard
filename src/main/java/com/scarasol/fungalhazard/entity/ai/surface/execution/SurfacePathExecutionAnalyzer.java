package com.scarasol.fungalhazard.entity.ai.surface.execution;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;

import java.util.ArrayList;
import java.util.List;

public class SurfacePathExecutionAnalyzer {

    private final LocalTransitionResolver transitionResolver;
    private final SurfaceEdgeValidator edgeValidator;

    public SurfacePathExecutionAnalyzer() {
        this(new LocalTransitionResolver(), new SurfaceEdgeValidator());
    }

    public SurfacePathExecutionAnalyzer(LocalTransitionResolver transitionResolver, SurfaceEdgeValidator edgeValidator) {
        this.transitionResolver = transitionResolver;
        this.edgeValidator = edgeValidator;
    }

    public PathAnalysis analyze(SurfaceWorldView world, SurfaceTraversalBody body, List<SurfacePathNode> path) {
        if (path.size() < 2) {
            return PathAnalysis.success(List.of());
        }

        List<LocalTransitionPlan> plans = new ArrayList<>(Math.max(0, path.size() - 1));
        for (int i = 1; i < path.size(); i++) {
            SurfacePathNode fromNode = path.get(i - 1);
            SurfacePathNode toNode = path.get(i);

            LocalTransitionPlan plan = transitionResolver.resolve(world, body, fromNode, toNode);
            if (plan == null) {
                return PathAnalysis.failure(
                        i - 1,
                        plans,
                        "unsupported transition from " + fromNode + " to " + toNode
                                + " [" + transitionResolver.explainResolveFailure(world, body, fromNode, toNode) + "]"
                );
            }

            plans.add(plan);
            SurfaceEdgeValidator.ValidationResult validation = edgeValidator.validate(world, body, plan);
            if (!validation.valid()) {
                return PathAnalysis.failure(i - 1, plans, validation.message());
            }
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
