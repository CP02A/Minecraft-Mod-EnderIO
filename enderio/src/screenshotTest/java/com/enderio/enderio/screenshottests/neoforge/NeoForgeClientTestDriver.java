package com.enderio.enderio.screenshottests.neoforge;

import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.check.ArgbImage;
import com.enderio.enderio.screenshottests.check.ScreenshotVerifier;
import com.enderio.enderio.screenshottests.harness.HarnessSettings;
import com.enderio.enderio.screenshottests.harness.LogProblemCollector;
import com.enderio.enderio.screenshottests.harness.ScreenshotRecorder;
import com.enderio.enderio.screenshottests.harness.ScreenshotTestRunner;
import com.enderio.enderio.screenshottests.scene.Shots;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * NeoForge implementation of {@link ClientTestContext}: NeoForge 26.3 has no client gametest facility, so a test thread
 * is synchronised with the client through {@link ClientTickEvent} / {@link RenderFrameEvent} and
 * {@code Minecraft#submit}. Starts once the title screen is up, runs {@link ScreenshotTestRunner} and then exits the
 * JVM with 0 (passed) or 1 (failed). A watchdog halts with 2 if the run hangs.
 */
public final class NeoForgeClientTestDriver implements ClientTestContext {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long CALL_TIMEOUT_SECONDS = 120;

    private final HarnessSettings settings;
    private final LogProblemCollector logProblems;
    private final ScreenshotRecorder recorder;

    private final Object lock = new Object();
    private long ticks;
    private long frames;
    private boolean started;

    public NeoForgeClientTestDriver(HarnessSettings settings, LogProblemCollector logProblems) {
        this.settings = settings;
        this.logProblems = logProblems;
        this.recorder = new ScreenshotRecorder(settings);
    }

    public void register() {
        NeoForge.EVENT_BUS.addListener(this::onClientTick);
        NeoForge.EVENT_BUS.addListener(this::onRenderFrame);
    }

    // region Events (render thread)

    private void onClientTick(ClientTickEvent.Post event) {
        synchronized (lock) {
            ticks++;
            lock.notifyAll();
        }

        Minecraft mc = Minecraft.getInstance();
        // Start once loading is done and the first menu screen is up (title screen or a first-launch screen).
        if (!started && ticks > 20 && mc.gui.overlay() == null && mc.gui.screen() != null && mc.level == null) {
            started = true;
            start(mc);
        }
    }

    private void onRenderFrame(RenderFrameEvent.Post event) {
        synchronized (lock) {
            frames++;
            lock.notifyAll();
        }
    }

    // endregion

    private void start(Minecraft mc) {
        LOGGER.info("[screenshot] Starting screenshot tests, output: {}", settings.outputDir().toAbsolutePath());
        Shots.applyClientOptions(mc);

        Thread testThread = new Thread(() -> {
            boolean passed;
            try {
                passed = ScreenshotTestRunner.run(this, settings, recorder, logProblems, mc.gameDirectory.toPath());
            } catch (Throwable t) {
                LOGGER.error("[screenshot] Screenshot test run crashed", t);
                passed = false;
            }

            LOGGER.info("[screenshot] Exiting with code {}", passed ? 0 : 1);
            System.exit(passed ? 0 : 1);
        }, "EnderIO screenshot tests");
        testThread.setDaemon(true);
        testThread.start();

        Thread watchdog = new Thread(() -> {
            try {
                testThread.join(TimeUnit.SECONDS.toMillis(settings.timeoutSeconds()));
            } catch (InterruptedException e) {
                return;
            }

            if (testThread.isAlive()) {
                LOGGER.error("[screenshot] Timed out after {} s, thread dump:\n{}", settings.timeoutSeconds(), threadDump());
                try {
                    Files.createDirectories(settings.outputDir());
                    Files.write(settings.outputDir().resolve(ScreenshotVerifier.RESULT_FILE),
                        List.of("FAILED", "FAIL [client-run] timed out after " + settings.timeoutSeconds() + " s"), StandardCharsets.UTF_8);
                } catch (Exception e) {
                    LOGGER.error("[screenshot] Could not write the result", e);
                }

                Runtime.getRuntime().halt(2);
            }
        }, "EnderIO screenshot tests watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
    }

    // region ClientTestContext

    @Override
    public void waitTicks(int count) {
        waitCounter(count, true);
    }

    private void waitFrames(int count) {
        waitCounter(count, false);
    }

    private void waitCounter(int count, boolean tickCounter) {
        assertTestThread();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(CALL_TIMEOUT_SECONDS + count / 20);
        synchronized (lock) {
            long target = (tickCounter ? ticks : frames) + count;
            while ((tickCounter ? ticks : frames) < target) {
                if (System.nanoTime() > deadline) {
                    throw new AssertionError("Client stopped " + (tickCounter ? "ticking" : "rendering"));
                }

                try {
                    lock.wait(1000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError("Interrupted", e);
                }
            }
        }
    }

    @Override
    public void waitFor(Predicate<Minecraft> condition, int timeoutTicks, String description) {
        for (int waited = 0; ; waited++) {
            if (computeOnClient(condition::test)) {
                return;
            }

            if (waited >= timeoutTicks) {
                throw new AssertionError("Timed out after " + timeoutTicks + " ticks waiting for " + description);
            }

            waitTicks(1);
        }
    }

    @Override
    public void runOnClient(Consumer<Minecraft> action) {
        computeOnClient(mc -> {
            action.accept(mc);
            return null;
        });
    }

    @Override
    public <T> T computeOnClient(Function<Minecraft, T> action) {
        assertTestThread();
        Minecraft mc = Minecraft.getInstance();
        return join(mc.submit(() -> action.apply(mc)), "client task");
    }

    @Override
    public void runOnServer(Consumer<MinecraftServer> action) {
        computeOnServer(server -> {
            action.accept(server);
            return null;
        });
    }

    @Override
    public <T> T computeOnServer(Function<MinecraftServer, T> action) {
        MinecraftServer server = computeOnClient(Minecraft::getSingleplayerServer);
        if (server == null) {
            throw new IllegalStateException("No integrated server, open a world first");
        }

        return join(server.submit(() -> action.apply(server)), "server task");
    }

    @Override
    public void waitForChunksRendered() {
        waitFor(mc -> mc.levelRenderer.hasRenderedAllSections(), 20 * 60, "chunk sections compiled");
        waitTicks(10);
        waitFor(mc -> mc.levelRenderer.hasRenderedAllSections(), 20 * 60, "chunk sections compiled");
    }

    @Override
    public void takeScreenshot(String name) {
        // Toasts (e.g. "New Recipe(s) Unlocked!" when items are given) come and go with timing; never capture them.
        runOnClient(mc -> mc.gui.toastManager().clear());
        waitTicks(2);
        waitFrames(3);
        CompletableFuture<ArgbImage> capture = computeOnClient(ScreenshotRecorder::capture);
        recorder.record(name, join(capture, "screenshot " + name));
    }

    @Override
    public void check(String test, boolean passed, String message) {
        if (passed) {
            LOGGER.info("[screenshot] {}: OK: {}", test, message);
            recorder.info(test, "OK: " + message);
        } else {
            recorder.fail(test, message);
        }
    }

    @Override
    public void info(String test, String message) {
        LOGGER.info("[screenshot] {}: {}", test, message);
        recorder.info(test, message);
    }

    // endregion

    private static void assertTestThread() {
        if (Minecraft.getInstance().isSameThread()) {
            throw new IllegalStateException("ClientTestContext methods must not be called on the render thread");
        }
    }

    private static <T> T join(CompletableFuture<T> future, String what) {
        try {
            return future.get(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }

            if (cause instanceof Error error) {
                throw error;
            }

            throw new RuntimeException(what + " failed", cause);
        } catch (TimeoutException e) {
            throw new AssertionError(what + " did not finish within " + CALL_TIMEOUT_SECONDS + " s", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrupted while waiting for " + what, e);
        }
    }

    private static String threadDump() {
        StringBuilder dump = new StringBuilder();
        for (ThreadInfo info : ManagementFactory.getThreadMXBean().dumpAllThreads(false, false)) {
            dump.append(info);
        }

        return dump.toString();
    }
}
