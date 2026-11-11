package com.enderio.enderio.screenshottests.harness;

import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.api.ScreenshotScenario;
import com.enderio.enderio.screenshottests.check.ScreenshotVerifier;
import com.enderio.enderio.screenshottests.scenarios.Scenarios;
import com.enderio.enderio.screenshottests.scene.Shots;
import com.mojang.logging.LogUtils;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Loader-agnostic run of all selected scenarios: writes the manifest, opens the test world, runs the scenarios,
 * collects screenshot and log findings and writes {@code result.txt}, {@code report.txt} and {@code junit.xml}.
 * The loader driver only provides the {@link ClientTestContext} and decides how to exit.
 */
public final class ScreenshotTestRunner {

    private static final Logger LOGGER = LogUtils.getLogger();

    private ScreenshotTestRunner() {
    }

    /** @return whether everything passed */
    public static boolean run(ClientTestContext context, HarnessSettings settings, ScreenshotRecorder recorder,
                              LogProblemCollector logProblems, Path gameDirectory) {
        List<ScreenshotScenario> scenarios;
        try {
            scenarios = Scenarios.select(settings.filter());
            writeManifest(settings.outputDir(), scenarios);
        } catch (Exception e) {
            recorder.fail("setup", stackTrace(e));
            return finish(settings, recorder, logProblems);
        }

        boolean worldOpen = false;
        try {
            TestWorld.open(context, gameDirectory);
            worldOpen = true;
            Shots.prepareWorld(context);

            for (ScreenshotScenario scenario : scenarios) {
                LOGGER.info("[screenshot] Running scenario {}", scenario.name());
                try {
                    scenario.run(context);
                    recorder.info(scenario.name(), "scenario finished");
                } catch (Throwable t) {
                    recorder.fail(scenario.name(), "scenario failed: " + stackTrace(t));
                    recover(context);
                }
            }
        } catch (Throwable t) {
            recorder.fail("setup", "could not prepare the test world: " + stackTrace(t));
        } finally {
            if (worldOpen) {
                try {
                    TestWorld.close(context);
                } catch (Throwable t) {
                    recorder.fail("teardown", "could not leave the test world: " + stackTrace(t));
                }
            }
        }

        return finish(settings, recorder, logProblems);
    }

    private static void recover(ClientTestContext context) {
        try {
            context.runOnClient(mc -> {
                if (mc.player != null && mc.gui.screen() instanceof AbstractContainerScreen<?>) {
                    mc.player.closeContainer();
                } else if (mc.gui.screen() != null) {
                    mc.gui.setScreen(null);
                }
            });
            context.waitTicks(5);
        } catch (Throwable t) {
            LOGGER.error("[screenshot] Could not recover after a failed scenario", t);
        }
    }

    private static void writeManifest(Path outputDir, List<ScreenshotScenario> scenarios) throws IOException {
        Files.createDirectories(outputDir);
        List<String> names = new ArrayList<>();
        scenarios.forEach(s -> names.addAll(s.screenshots()));
        Files.write(outputDir.resolve(ScreenshotVerifier.MANIFEST_FILE), names, StandardCharsets.UTF_8);
    }

    private static boolean finish(HarnessSettings settings, ScreenshotRecorder recorder, LogProblemCollector logProblems) {
        List<ScreenshotVerifier.Finding> findings = new ArrayList<>(recorder.findings());
        logProblems.problems().forEach(p -> findings.add(new ScreenshotVerifier.Finding("log", ScreenshotVerifier.Severity.FAIL, p)));

        boolean passed = !ScreenshotVerifier.hasFailures(findings);
        try {
            Files.createDirectories(settings.outputDir());
            ScreenshotVerifier.writeReport(settings.outputDir().resolve(ScreenshotVerifier.REPORT_FILE), findings);
            ScreenshotVerifier.writeJUnitXml(settings.outputDir().resolve("junit.xml"), "client-screenshots", findings);

            List<String> result = new ArrayList<>();
            result.add(passed ? "PASSED" : "FAILED");
            findings.stream().filter(f -> f.severity() == ScreenshotVerifier.Severity.FAIL).forEach(f -> result.add(f.toString()));
            Files.write(settings.outputDir().resolve(ScreenshotVerifier.RESULT_FILE), result, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.error("[screenshot] Could not write the results", e);
            passed = false;
        }

        findings.stream().filter(f -> f.severity() != ScreenshotVerifier.Severity.INFO)
            .forEach(f -> LOGGER.warn("[screenshot] {}", f));
        LOGGER.info("[screenshot] Screenshot tests {}; output in {}", passed ? "PASSED" : "FAILED", settings.outputDir().toAbsolutePath());
        return passed;
    }

    static String stackTrace(Throwable t) {
        var writer = new StringWriter();
        t.printStackTrace(new PrintWriter(writer));
        return writer.toString();
    }
}
