package com.scarasol.fungalhazard.entity.ai.surface.execution.framework;

import java.util.ArrayList;
import java.util.List;

public final class TopLevelExecutionBodyRoutingExpectations {

    private TopLevelExecutionBodyRoutingExpectations() {
    }

    public static String validate(TopLevelExecutionObservation observation) {
        return switch (observation.scenarioName()) {
            case "top_v2_body_routing_small_shortcut_wide_detour_z" ->
                    validateWideDetourZ(observation);
            case "top_v2_body_routing_small_shortcut_wide_detour_x" ->
                    validateWideDetourX(observation);
            case "top_v2_body_routing_small_shortcut_two_wide_detour_z" ->
                    validateTwoWideDetourZ(observation);
            default -> null;
        };
    }

    private static String validateWideDetourZ(TopLevelExecutionObservation observation) {
        return switch (observation.bodyProfile()) {
            case "small" -> requirePassedWithoutDetourBand(
                    observation,
                    "small wide-detour-z",
                    node -> node.relZ() >= 2 && node.relZ() <= 6 && node.relX() >= 1
            );
            case "default", "large" -> requirePassedWithDetourBand(
                    observation,
                    observation.bodyProfile() + " wide-detour-z",
                    node -> node.relZ() >= 2 && node.relZ() <= 6 && node.relX() >= 2
            );
            default -> null;
        };
    }

    private static String validateWideDetourX(TopLevelExecutionObservation observation) {
        return switch (observation.bodyProfile()) {
            case "small" -> requirePassedWithoutDetourBand(
                    observation,
                    "small wide-detour-x",
                    node -> node.relX() >= 2 && node.relX() <= 6 && node.relZ() >= 1
            );
            case "default", "large" -> requirePassedWithDetourBand(
                    observation,
                    observation.bodyProfile() + " wide-detour-x",
                    node -> node.relX() >= 2 && node.relX() <= 6 && node.relZ() >= 2
            );
            default -> null;
        };
    }

    private static String validateTwoWideDetourZ(TopLevelExecutionObservation observation) {
        return switch (observation.bodyProfile()) {
            case "small" -> requirePassedWithoutDetourBand(
                    observation,
                    "small two-wide-detour-z",
                    node -> node.relZ() >= 2 && node.relZ() <= 6 && node.relX() >= 1
            );
            case "default" -> requirePassedWithDetourBand(
                    observation,
                    "default two-wide-detour-z",
                    node -> node.relZ() >= 2 && node.relZ() <= 6 && node.relX() >= 1
            );
            case "large" -> requireFailed(observation, "large two-wide-detour-z");
            default -> null;
        };
    }

    private static String requirePassedWithDetourBand(TopLevelExecutionObservation observation,
                                                      String label,
                                                      RelativeNodeMatcher matcher) {
        if (observation.status() != TopLevelExecutionObservationStatus.PASSED) {
            return label + " should pass but got " + observation.status();
        }
        List<RelativeNode> relativeNodes = parseRelativeNodes(observation.diagnostics().resolvedPathSignature());
        boolean foundDetour = relativeNodes.stream().anyMatch(matcher::matches);
        return foundDetour ? null : label + " should route through the detour lane";
    }

    private static String requirePassedWithoutDetourBand(TopLevelExecutionObservation observation,
                                                         String label,
                                                         RelativeNodeMatcher matcher) {
        if (observation.status() != TopLevelExecutionObservationStatus.PASSED) {
            return label + " should pass but got " + observation.status();
        }
        List<RelativeNode> relativeNodes = parseRelativeNodes(observation.diagnostics().resolvedPathSignature());
        boolean foundDetour = relativeNodes.stream().anyMatch(matcher::matches);
        return foundDetour ? label + " should stay on the shortcut lane" : null;
    }

    private static String requireFailed(TopLevelExecutionObservation observation, String label) {
        return observation.status() == TopLevelExecutionObservationStatus.FAILED
                ? null
                : label + " should fail but got " + observation.status();
    }

    private static List<RelativeNode> parseRelativeNodes(String signature) {
        if (signature == null || signature.isBlank()) {
            return List.of();
        }

        String[] tokens = signature.split(" -> ");
        if (tokens.length == 0) {
            return List.of();
        }

        AbsoluteNode origin = parseAbsoluteNode(tokens[0]);
        List<RelativeNode> nodes = new ArrayList<>(tokens.length);
        for (String token : tokens) {
            AbsoluteNode absolute = parseAbsoluteNode(token);
            nodes.add(new RelativeNode(
                    absolute.x() - origin.x(),
                    absolute.y() - origin.y(),
                    absolute.z() - origin.z()
            ));
        }
        return List.copyOf(nodes);
    }

    private static AbsoluteNode parseAbsoluteNode(String token) {
        int open = token.indexOf('(');
        int close = token.indexOf(')');
        String[] coordinates = token.substring(open + 1, close).split(",");
        return new AbsoluteNode(
                Integer.parseInt(coordinates[0]),
                Integer.parseInt(coordinates[1]),
                Integer.parseInt(coordinates[2])
        );
    }

    private interface RelativeNodeMatcher {
        boolean matches(RelativeNode node);
    }

    private record AbsoluteNode(int x, int y, int z) {
    }

    private record RelativeNode(int relX, int relY, int relZ) {
    }
}
