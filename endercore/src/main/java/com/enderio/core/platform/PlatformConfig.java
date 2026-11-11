package com.enderio.core.platform;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Registers config files built with {@link ModConfigSpec}.
 * <p>
 * {@code ModConfigSpec} itself stays shared: on Fabric, Forge Config API Port provides it under the same name.
 * NeoForge: {@code ModContainer#registerConfig}. Fabric: {@code NeoForgeConfigRegistry.INSTANCE.register}.
 */
public interface PlatformConfig {

    /**
     * Registers a config with the loader's default file name ({@code <modid>-<type>.toml}).
     */
    void register(String modId, ConfigType type, ModConfigSpec spec);

    /**
     * @param fileName file name relative to the config directory (or the world's {@code serverconfig} directory for
     *                 {@link ConfigType#SYNCED}), e.g. {@code "enderio/machines-common.toml"}.
     */
    void register(String modId, ConfigType type, ModConfigSpec spec, String fileName);

    /**
     * Config kinds, named as in FML 12 ({@code COMMON} became {@code LOCAL}, {@code SERVER} became {@code SYNCED}).
     */
    enum ConfigType {
        /** Client only, never synced. */
        CLIENT,
        /** Loaded on both sides from the config directory, never synced (formerly COMMON). */
        LOCAL,
        /** Per world, synced from the server to clients (formerly SERVER). */
        SYNCED,
        /** Loaded before registration, never reloaded. */
        STARTUP
    }
}
