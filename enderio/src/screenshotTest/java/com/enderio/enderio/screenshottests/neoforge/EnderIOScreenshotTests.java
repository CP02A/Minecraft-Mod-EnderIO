package com.enderio.enderio.screenshottests.neoforge;

import com.enderio.enderio.screenshottests.check.LogScanner;
import com.enderio.enderio.screenshottests.harness.HarnessSettings;
import com.enderio.enderio.screenshottests.harness.LogProblemCollector;
import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

/**
 * Test-only client mod that runs the screenshot scenarios. Inactive unless {@code -Denderio.screenshots.run=true}
 * (set by the {@code clientScreenshotTests} run), so it is harmless in a normal dev client.
 */
@Mod(value = EnderIOScreenshotTests.MOD_ID, dist = Dist.CLIENT)
public final class EnderIOScreenshotTests {

    public static final String MOD_ID = "enderio_screenshot_tests";

    private static final Logger LOGGER = LogUtils.getLogger();

    public EnderIOScreenshotTests() {
        var settings = HarnessSettings.fromSystemProperties(FMLPaths.GAMEDIR.get());
        if (!settings.enabled()) {
            LOGGER.info("[screenshot] Screenshot tests are loaded but disabled (-Denderio.screenshots.run=true to enable)");
            return;
        }

        // Install before the first resource reload so model/texture errors during baking are caught.
        var logProblems = LogProblemCollector.install(LogScanner.forNamespaces("enderio"));
        new NeoForgeClientTestDriver(settings, logProblems).register();
    }
}
