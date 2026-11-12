package com.enderio.enderio.fabric.clientgametest;

import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.check.ArgbImage;
import com.enderio.enderio.screenshottests.harness.ScreenshotRecorder;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * The shared screenshot scenarios' {@link ClientTestContext} on Fabric API's client game test API (the counterpart of
 * {@code NeoForgeClientTestDriver}; mapping in docs/testing.md, "Fabric client tests"). Every call blocks the test
 * thread, as the scenarios expect.
 */
final class FabricClientTestDriver implements ClientTestContext {
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final ScreenshotRecorder recorder;

    FabricClientTestDriver(ClientGameTestContext context, TestSingleplayerContext world, ScreenshotRecorder recorder) {
        this.context = context;
        this.world = world;
        this.recorder = recorder;
    }

    @Override
    public void waitTicks(int ticks) {
        context.waitTicks(ticks);
    }

    @Override
    public void waitFor(Predicate<Minecraft> condition, int timeoutTicks, String description) {
        try {
            context.waitFor(condition, timeoutTicks);
        } catch (Throwable t) {
            throw new IllegalStateException("Timed out after " + timeoutTicks + " ticks waiting for: " + description, t);
        }
    }

    @Override
    public void runOnClient(Consumer<Minecraft> action) {
        context.runOnClient(action::accept);
    }

    @Override
    public <T> T computeOnClient(Function<Minecraft, T> action) {
        return context.computeOnClient(action::apply);
    }

    @Override
    public void runOnServer(Consumer<MinecraftServer> action) {
        world.getServer().runOnServer(action::accept);
    }

    @Override
    public <T> T computeOnServer(Function<MinecraftServer, T> action) {
        return world.getServer().computeOnServer(action::apply);
    }

    @Override
    public void waitForChunksRendered() {
        world.getConnection().waitForChunksRender();
    }

    @Override
    public void takeScreenshot(String name) {
        // As the NeoForge driver: no toasts, then a few ticks so the frame is settled.
        runOnClient(mc -> mc.gui.toastManager().clear());
        waitTicks(5);
        CompletableFuture<ArgbImage> capture = computeOnClient(ScreenshotRecorder::capture);
        waitFor(mc -> capture.isDone(), DEFAULT_TIMEOUT_TICKS, "screenshot " + name);
        try {
            recorder.record(name, capture.get());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            recorder.fail(name, "interrupted while capturing");
        } catch (ExecutionException e) {
            recorder.fail(name, "capture failed: " + e.getCause());
        }
    }

    @Override
    public void check(String test, boolean passed, String message) {
        if (passed) {
            recorder.info(test, "OK: " + message);
        } else {
            recorder.fail(test, message);
        }
    }

    @Override
    public void info(String test, String message) {
        recorder.info(test, message);
    }
}
