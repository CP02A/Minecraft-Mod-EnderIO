package com.enderio.enderio.fabric.clientgametest;

import com.enderio.enderio.screenshottests.api.ScreenshotScenario;
import com.enderio.enderio.screenshottests.check.ScreenshotVerifier;
import com.enderio.enderio.screenshottests.harness.HarnessSettings;
import com.enderio.enderio.screenshottests.harness.ScreenshotRecorder;
import com.enderio.enderio.screenshottests.scenarios.AllMachineGuisScenario;
import com.enderio.enderio.screenshottests.scenarios.ConduitGuisScenario;
import com.enderio.enderio.screenshottests.scenarios.ConduitProbeScenario;
import com.enderio.enderio.screenshottests.scenarios.ConduitsScenario;
import com.enderio.enderio.screenshottests.scenarios.DecorationScenario;
import com.enderio.enderio.screenshottests.scenarios.FilterGuisScenario;
import com.enderio.enderio.screenshottests.scenarios.GliderScenario;
import com.enderio.enderio.screenshottests.scenarios.ItemBarsScenario;
import com.enderio.enderio.screenshottests.scenarios.ItemsScenario;
import com.enderio.enderio.screenshottests.scenarios.JeiScenario;
import com.enderio.enderio.screenshottests.scenarios.MachineGuisScenario;
import com.enderio.enderio.screenshottests.scenarios.MachinesScenario;
import com.enderio.enderio.screenshottests.scenarios.PowerScenario;
import com.enderio.enderio.screenshottests.scenarios.SpecialItemsScenario;
import com.enderio.enderio.screenshottests.scenarios.WorldInGuiScenario;
import com.enderio.enderio.screenshottests.scenarios.WorldRenderScenario;
import com.enderio.enderio.screenshottests.scenarios.WrenchIoConfigScenario;
import com.enderio.enderio.screenshottests.scene.Shots;
import com.mojang.logging.LogUtils;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Runs the shared screenshot scenarios ({@code enderio/src/screenshotTest}) in a Fabric client: the first Fabric
 * client run of Ender IO. Every screenshot is written and checked (not blank, no missing textures) by the shared
 * {@link ScreenshotRecorder}; there are no Fabric reference images yet, so nothing is compared pixel by pixel.
 * <p>
 * Output: {@code runs/clientGametest/screenshots/enderio/} (PNGs, {@code report.txt}, {@code result.txt},
 * {@code junit.xml}). Scenarios: {@link #DEFAULT_SCENARIOS}, or {@code -Denderio.screenshots.filter=a,b} (any name of
 * {@link #ALL}; {@code all} for every one). The {@code jei} scenario needs JEI on the classpath
 * ({@code -PwithIntegrations}).
 */
public class EnderIOScreenshotClientGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** Every scenario of {@link #NON_JEI}, plus the JEI scenario when JEI is loaded ({@code -PwithIntegrations}). */
    static final List<ScreenshotScenario> ALL;

    static final List<ScreenshotScenario> NON_JEI = List.of(
        new MachinesScenario(),
        new ConduitsScenario(),
        new DecorationScenario(),
        new PowerScenario(),
        new ItemsScenario(),
        new MachineGuisScenario(),
        new WorldRenderScenario(),
        new SpecialItemsScenario(),
        new WorldInGuiScenario(),
        new GliderScenario(),
        new ConduitGuisScenario(),
        new AllMachineGuisScenario(),
        new FilterGuisScenario(),
        new WrenchIoConfigScenario(),
        new ConduitProbeScenario(),
        new ItemBarsScenario(),
        new FabricModelsScenario());

    static {
        List<ScreenshotScenario> all = new ArrayList<>(NON_JEI);
        if (FabricLoader.getInstance().isModLoaded("jei")) {
            all.add(new JeiScenario());
        }
        if (FabricIntegrationsScenario.available()) {
            all.add(new FabricIntegrationsScenario());
        }
        ALL = List.copyOf(all);
    }

    /**
     * The first run's subset: block models (machines with IO overlays, conduit bundles with model data, painted and
     * decoration blocks, capacitor bank BER), items, machine GUIs, the world render features (facades, fluids, travel
     * anchors, range particles) and the block scene PiP.
     */
    static final String DEFAULT_SCENARIOS = "machines,conduits,decoration,power,items,guis,world,world_in_gui";

    @Override
    public void runTest(ClientGameTestContext context) {
        Path outputDir = FabricLoader.getInstance().getGameDir().resolve("screenshots").resolve("enderio");
        String filter = System.getProperty("enderio.screenshots.filter", DEFAULT_SCENARIOS);
        // References and their update mode come from the Gradle run (as on NeoForge, HarnessSettings).
        String references = System.getProperty("enderio.screenshots.references");
        HarnessSettings settings = new HarnessSettings(true, outputDir,
            references == null || references.isBlank() ? null : Path.of(references),
            Boolean.getBoolean("enderio.screenshots.update_references"), filter, 25 * 60);
        ScreenshotRecorder recorder = new ScreenshotRecorder(settings);

        List<ScreenshotScenario> scenarios = select(filter);
        try {
            Files.createDirectories(outputDir);
            List<String> names = new ArrayList<>();
            scenarios.forEach(s -> names.addAll(s.screenshots()));
            Files.write(outputDir.resolve(ScreenshotVerifier.MANIFEST_FILE), names, StandardCharsets.UTF_8);
        } catch (IOException e) {
            recorder.fail("setup", "could not write the manifest: " + e);
        }

        // Consistent settings, and the NeoForge harness's world (TestWorld): vanilla's test world dimensions (the
        // "flat, all dimensions" preset, not Fabric's default plains superflat, whose grass horizon and biome tint
        // differ in every world screenshot) and the same seed.
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(true)
            .adjustSettings(creation -> {
                creation.setSeed(Long.toString(HarnessSettings.WORLD_SEED));
                creation.updateDimensions((registries, dimensions) -> WorldPresets.createTestWorldDimensions(registries));
            })
            .create()) {
            var driver = new FabricClientTestDriver(context, world, recorder);
            Shots.prepareWorld(driver);
            world.getConnection().waitForChunksRender();

            for (ScreenshotScenario scenario : scenarios) {
                LOGGER.info("[screenshot] Running scenario {}", scenario.name());
                try {
                    scenario.run(driver);
                    recorder.info(scenario.name(), "scenario finished");
                } catch (Throwable t) {
                    recorder.fail(scenario.name(), "scenario failed: " + stackTrace(t));
                    recover(driver);
                }
            }

            // Leave no screen open, so the world closes cleanly.
            recover(driver);
        }

        finish(outputDir, recorder);
    }

    static List<ScreenshotScenario> select(String filter) {
        if (filter.isBlank() || filter.strip().equalsIgnoreCase("all")) {
            return ALL;
        }

        Set<String> names = Arrays.stream(filter.split(",")).map(s -> s.strip().toLowerCase(Locale.ROOT))
            .collect(Collectors.toSet());
        var selected = ALL.stream().filter(s -> names.contains(s.name())).toList();
        if (selected.size() != names.size()) {
            throw new IllegalArgumentException("Unknown screenshot scenario in '" + filter + "', known: "
                + ALL.stream().map(ScreenshotScenario::name).toList());
        }
        return selected;
    }

    private static void recover(FabricClientTestDriver driver) {
        try {
            driver.runOnClient(mc -> {
                if (mc.player != null && mc.gui.screen() instanceof AbstractContainerScreen<?>) {
                    mc.player.closeContainer();
                } else if (mc.gui.screen() != null) {
                    mc.gui.setScreen(null);
                }
            });
            driver.waitTicks(5);
        } catch (Throwable t) {
            LOGGER.error("[screenshot] Could not recover after a scenario", t);
        }
    }

    private static void finish(Path outputDir, ScreenshotRecorder recorder) {
        List<ScreenshotVerifier.Finding> findings = recorder.findings();
        boolean passed = !ScreenshotVerifier.hasFailures(findings);
        try {
            ScreenshotVerifier.writeReport(outputDir.resolve(ScreenshotVerifier.REPORT_FILE), findings);
            ScreenshotVerifier.writeJUnitXml(outputDir.resolve("junit.xml"), "fabric-client-screenshots", findings);
            List<String> result = new ArrayList<>();
            result.add(passed ? "PASSED" : "FAILED");
            findings.stream().filter(f -> f.severity() == ScreenshotVerifier.Severity.FAIL).forEach(f -> result.add(f.toString()));
            Files.write(outputDir.resolve(ScreenshotVerifier.RESULT_FILE), result, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new AssertionError("Could not write the screenshot results to " + outputDir, e);
        }

        findings.stream().filter(f -> f.severity() != ScreenshotVerifier.Severity.INFO)
            .forEach(f -> LOGGER.warn("[screenshot] {}", f));
        if (!passed) {
            throw new AssertionError("Ender IO Fabric screenshot checks failed, see " + outputDir.resolve(ScreenshotVerifier.REPORT_FILE));
        }
    }

    private static String stackTrace(Throwable t) {
        var writer = new StringWriter();
        t.printStackTrace(new PrintWriter(writer));
        return writer.toString();
    }
}
