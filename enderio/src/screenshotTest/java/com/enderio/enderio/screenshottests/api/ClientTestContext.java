package com.enderio.enderio.screenshottests.api;

import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * What a screenshot scenario may do, independent of the mod loader.
 * <p>
 * All methods are called from a dedicated test thread and block until done, the same model as Fabric API's
 * {@code ClientGameTestContext}. The NeoForge implementation drives it from client tick events
 * ({@code NeoForgeClientTestDriver}); a Fabric implementation can delegate almost 1:1 to
 * {@code ClientGameTestContext} / {@code TestSingleplayerContext} (see docs/testing.md).
 * <p>
 * Never call these from the render or server thread: they would wait for themselves.
 */
public interface ClientTestContext {

    int DEFAULT_TIMEOUT_TICKS = 20 * 60;

    /** Waits for {@code ticks} client ticks. */
    void waitTicks(int ticks);

    default void waitTick() {
        waitTicks(1);
    }

    /** Waits until {@code condition} holds (checked on the client thread once per tick), failing after {@code timeoutTicks}. */
    void waitFor(Predicate<Minecraft> condition, int timeoutTicks, String description);

    /** Runs on the client (render) thread and waits for it. Exceptions are rethrown on the test thread. */
    void runOnClient(Consumer<Minecraft> action);

    <T> T computeOnClient(Function<Minecraft, T> action);

    /** Runs on the integrated server thread and waits for it. Requires an open world. */
    void runOnServer(Consumer<MinecraftServer> action);

    <T> T computeOnServer(Function<MinecraftServer, T> action);

    /** Runs a command as the server (permission level 4). */
    default void runCommand(String command) {
        runOnServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command));
    }

    /** Waits until every chunk section around the camera is compiled and has faded in. */
    void waitForChunksRendered();

    /**
     * Waits a few frames, captures the main render target, writes {@code <name>.png} to the output directory and checks
     * it (missing textures, blank frame, reference image). Failed checks are recorded and fail the run at the end; they do
     * not stop the scenario, so one run shows every broken screenshot.
     */
    void takeScreenshot(String name);

    /**
     * Records the result of a non-visual assertion (e.g. recipe counts). A failed check fails the run at the end but does
     * not stop the scenario, like a failed screenshot check.
     */
    void check(String test, boolean passed, String message);

    /** Records an informational finding in the report. */
    void info(String test, String message);
}
