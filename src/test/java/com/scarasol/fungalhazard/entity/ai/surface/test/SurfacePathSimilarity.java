package com.scarasol.fungalhazard.entity.ai.surface.test;

import com.scarasol.fungalhazard.entity.ai.surface.SurfacePathNode;

import java.util.ArrayList;
import java.util.List;

public final class SurfacePathSimilarity {

    private SurfacePathSimilarity() {
    }

    public static double similarity(List<SurfacePathNode> left, List<SurfacePathNode> right) {
        List<SurfacePathNode> normalizedLeft = normalize(left);
        List<SurfacePathNode> normalizedRight = normalize(right);

        int common = lcs(normalizedLeft, normalizedRight);
        int base = Math.max(normalizedLeft.size(), normalizedRight.size());
        return base == 0 ? 1.0D : common / (double) base;
    }

    private static List<SurfacePathNode> normalize(List<SurfacePathNode> path) {
        List<SurfacePathNode> normalized = new ArrayList<>();
        SurfacePathNode previous = null;
        for (SurfacePathNode node : path) {
            if (!node.equals(previous)) {
                normalized.add(node);
            }
            previous = node;
        }
        return normalized;
    }

    private static int lcs(List<SurfacePathNode> left, List<SurfacePathNode> right) {
        int[][] dp = new int[left.size() + 1][right.size() + 1];
        for (int i = 1; i <= left.size(); i++) {
            for (int j = 1; j <= right.size(); j++) {
                if (left.get(i - 1).equals(right.get(j - 1))) {
                    dp[i][j] = dp[i - 1][j - 1] + 1;
                } else {
                    dp[i][j] = Math.max(dp[i - 1][j], dp[i][j - 1]);
                }
            }
        }
        return dp[left.size()][right.size()];
    }
}
