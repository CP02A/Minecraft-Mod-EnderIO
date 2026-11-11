package com.enderio.core.platform;

import java.nio.file.Path;
import java.util.Optional;

/**
 * Information about the mod loader and the environment.
 * <p>
 * Replaces {@code ModList}, {@code FMLEnvironment} and {@code FMLPaths} in shared code.
 * For the logical side, keep using {@code LogicalSide}/{@code EffectiveSide} (covered by the shim).
 */
public interface PlatformInfo {
    /**
     * @return the loader's name, {@code "neoforge"} or {@code "fabric"}.
     */
    String loaderName();

    boolean isModLoaded(String modId);

    /**
     * @return the version of a loaded mod, or empty if it is not loaded.
     */
    Optional<String> modVersion(String modId);

    /**
     * @return true on the physical client (the game client jar), false on a dedicated server.
     */
    boolean isPhysicalClient();

    /**
     * @return true when running from a development workspace rather than a released jar.
     */
    boolean isDevelopmentEnvironment();

    Path gameDirectory();

    Path configDirectory();
}
