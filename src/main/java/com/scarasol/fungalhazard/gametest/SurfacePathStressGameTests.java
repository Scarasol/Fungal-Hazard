package com.scarasol.fungalhazard.gametest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;

/** Test-only server-tick stress profile. Production pathing has no dependency on this harness. */
@GameTestHolder("fungal_hazard")
@PrefixGameTestTemplate(false)
public final class SurfacePathStressGameTests {

    private static final String EMPTY_TEMPLATE = "bastion/treasure/big_air_full";
    private static final String ENABLE_PROPERTY = "fh.gametest.pathStress";
    private static final String ENABLE_ENVIRONMENT = "FH_GAMETEST_PATH_STRESS";
    private static final long FAILSAFE_TICK = 1_050L;

    private SurfacePathStressGameTests() {
    }

    @GameTest(
            templateNamespace = "minecraft",
            template = EMPTY_TEMPLATE,
            batch = "surface_path_stress",
            timeoutTicks = 1_100
    )
    public static void profilePathfindingShare(GameTestHelper helper) {
        if (!enabled()) {
            helper.succeed();
            return;
        }

        SurfacePathStressHarness harness;
        try {
            harness = SurfacePathStressHarness.create(helper);
        } catch (RuntimeException exception) {
            helper.fail("failed to set up path stress profile: " + exception.getMessage());
            return;
        }

        AtomicBoolean finalized = new AtomicBoolean();
        MinecraftForge.EVENT_BUS.register(harness);
        helper.onEachTick(() -> {
            if (!harness.finished() || !finalized.compareAndSet(false, true)) {
                return;
            }
            finish(helper, harness);
        });
        helper.runAtTickTime(FAILSAFE_TICK, () -> {
            if (!finalized.compareAndSet(false, true)) {
                return;
            }
            MinecraftForge.EVENT_BUS.unregister(harness);
            harness.close();
            helper.fail("path stress profile timed out before all phases completed");
        });
    }

    private static void finish(GameTestHelper helper, SurfacePathStressHarness harness) {
        Throwable failure = harness.failure();
        Path report = null;
        try {
            if (failure == null) {
                report = harness.writeReport(Path.of("logs", "surface-path-stress-gametest.json"));
            }
        } catch (RuntimeException exception) {
            failure = exception;
        } finally {
            MinecraftForge.EVENT_BUS.unregister(harness);
            harness.close();
        }

        if (failure != null) {
            helper.fail("path stress profile failed: " + failure.getMessage());
            return;
        }
        System.out.println("[GameTest] path stress report=" + report.toAbsolutePath());
        helper.succeed();
    }

    private static boolean enabled() {
        return Boolean.getBoolean(ENABLE_PROPERTY)
                || Boolean.parseBoolean(System.getenv(ENABLE_ENVIRONMENT));
    }
}
