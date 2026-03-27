package com.scarasol.fungalhazard.entity.ai.surface.execution.framework;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;
import com.scarasol.fungalhazard.entity.ai.surface.SurfaceWorldView;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfacePathExecutionAnalyzer;
import com.scarasol.fungalhazard.entity.ai.surface.execution.SurfaceTraversalBody;

import java.util.List;
import java.util.stream.Collectors;

public final class TopLevelExecutionDiagnosticSupport {

    private TopLevelExecutionDiagnosticSupport() {
    }

    public static TopLevelExecutionDiagnostics diagnostics(SurfaceWorldView world,
                                                           SurfaceTraversalBody body,
                                                           TopLevelExecutionPathSource pathSource,
                                                           List<SurfacePathNode> resolvedPath,
                                                           List<SurfacePathNode> referencePath) {
        SurfacePathExecutionAnalyzer analyzer = new SurfacePathExecutionAnalyzer();
        PathProbe resolvedProbe = probe(world, body, resolvedPath, pathSource);
        PathProbe referenceProbe = probe(world, body, referencePath, TopLevelExecutionPathSource.EXPLICIT);

        return new TopLevelExecutionDiagnostics(
                resolvedProbe.source(),
                resolvedProbe.signature(),
                resolvedProbe.nodeCount(),
                resolvedProbe.executable(),
                resolvedProbe.message(),
                referenceProbe.available(),
                referenceProbe.signature(),
                referenceProbe.nodeCount(),
                referenceProbe.executable(),
                referenceProbe.message(),
                resolvedProbe.available() && referenceProbe.available() && resolvedProbe.signature().equals(referenceProbe.signature())
        );
    }

    public static TopLevelExecutionDiagnostics missing() {
        return TopLevelExecutionDiagnostics.empty();
    }

    private static PathProbe probe(SurfaceWorldView world,
                                   SurfaceTraversalBody body,
                                   List<SurfacePathNode> path,
                                   TopLevelExecutionPathSource source) {
        if (path == null || path.isEmpty()) {
            return new PathProbe(source, false, "", -1, false, "missing path");
        }

        SurfacePathExecutionAnalyzer.PathAnalysis analysis = new SurfacePathExecutionAnalyzer().analyze(world, body, path);
        return new PathProbe(
                source,
                true,
                signature(path),
                path.size(),
                analysis.valid(),
                analysis.valid() ? "" : analysis.message()
        );
    }

    private static String signature(List<SurfacePathNode> path) {
        return path.stream()
                .map(node -> "(" + node.pos().getX() + "," + node.pos().getY() + "," + node.pos().getZ() + "):" + node.side().getName())
                .collect(Collectors.joining(" -> "));
    }

    private record PathProbe(TopLevelExecutionPathSource source,
                             boolean available,
                             String signature,
                             int nodeCount,
                             boolean executable,
                             String message) {
    }
}
