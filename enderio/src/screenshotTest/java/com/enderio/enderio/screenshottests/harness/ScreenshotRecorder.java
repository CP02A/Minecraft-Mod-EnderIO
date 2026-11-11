package com.enderio.enderio.screenshottests.harness;

import com.enderio.enderio.screenshottests.check.ArgbImage;
import com.enderio.enderio.screenshottests.check.ScreenshotVerifier;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.slf4j.Logger;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Captures the main render target with vanilla's {@link Screenshot#takeScreenshot}, writes it to the output directory
 * and checks it with {@link ScreenshotVerifier}. Findings are collected for the final report.
 */
public final class ScreenshotRecorder {

    private static final Logger LOGGER = LogUtils.getLogger();

    private final HarnessSettings settings;
    private final ScreenshotVerifier verifier;
    private final List<ScreenshotVerifier.Finding> findings = new ArrayList<>();

    public ScreenshotRecorder(HarnessSettings settings) {
        this.settings = settings;
        this.verifier = new ScreenshotVerifier(ScreenshotVerifier.Settings
            .defaults(settings.referencesDir(), settings.outputDir().resolve(ScreenshotVerifier.DIFF_DIR))
            .withUpdateReferences(settings.updateReferences()));
    }

    /**
     * Starts a capture. Must be called on the render thread; the future completes on the render thread once the GPU
     * copy is done (the copy is asynchronous in 26.x).
     */
    public static CompletableFuture<ArgbImage> capture(Minecraft minecraft) {
        var future = new CompletableFuture<ArgbImage>();
        try {
            Screenshot.takeScreenshot(minecraft.gameRenderer.mainRenderTarget(), (NativeImage image) -> {
                try (image) {
                    future.complete(new ArgbImage(image.getWidth(), image.getHeight(), image.getPixels()));
                } catch (Throwable t) {
                    future.completeExceptionally(t);
                }
            });
        } catch (Throwable t) {
            future.completeExceptionally(t);
        }

        return future;
    }

    /** Writes and checks a captured screenshot. Thread-safe enough for one test thread. */
    public synchronized void record(String name, ArgbImage image) {
        try {
            image.write(settings.outputDir().resolve(name + ".png"));
        } catch (IOException e) {
            findings.add(new ScreenshotVerifier.Finding(name, ScreenshotVerifier.Severity.FAIL, "could not write screenshot: " + e));
            return;
        }

        var result = verifier.checkScreenshot(name, image);
        result.forEach(f -> LOGGER.info("[screenshot] {}", f));
        findings.addAll(result);
    }

    public synchronized void fail(String test, String message) {
        LOGGER.error("[screenshot] {}: {}", test, message);
        findings.add(new ScreenshotVerifier.Finding(test, ScreenshotVerifier.Severity.FAIL, message));
    }

    public synchronized void info(String test, String message) {
        findings.add(new ScreenshotVerifier.Finding(test, ScreenshotVerifier.Severity.INFO, message));
    }

    public synchronized List<ScreenshotVerifier.Finding> findings() {
        return List.copyOf(findings);
    }
}
