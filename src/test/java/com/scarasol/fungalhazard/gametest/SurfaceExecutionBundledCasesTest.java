package com.scarasol.fungalhazard.gametest;

import com.scarasol.fungalhazard.entity.ai.surface.casefile.SurfaceExecutionCaseStore;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SurfaceExecutionBundledCasesTest {

    @Test
    void cleanCheckoutContainsTheCanonicalUserCases() {
        assertEquals(
                java.util.List.of(
                        "case1", "case2", "case3", "case4", "case5", "case6", "case7",
                        "case8", "case9", "case10", "case11", "case12", "case13", "case14",
                        "case15", "case16", "case17", "case18", "case19", "case20", "case21"
                ),
                SurfaceExecutionCaseStore.bundledCaseNames()
        );
    }
}
