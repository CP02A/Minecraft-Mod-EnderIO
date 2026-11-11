package com.enderio.core.platform.neoforge;

import com.enderio.core.platform.PlatformConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class NeoForgePlatformConfig implements PlatformConfig {
    @Override
    public void register(String modId, ConfigType type, ModConfigSpec spec) {
        container(modId).registerConfig(toNeoForge(type), spec);
    }

    @Override
    public void register(String modId, ConfigType type, ModConfigSpec spec, String fileName) {
        container(modId).registerConfig(toNeoForge(type), spec, fileName);
    }

    static ModConfig.Type toNeoForge(ConfigType type) {
        return switch (type) {
        case CLIENT -> ModConfig.Type.CLIENT;
        case LOCAL -> ModConfig.Type.LOCAL;
        case SYNCED -> ModConfig.Type.SYNCED;
        case STARTUP -> ModConfig.Type.STARTUP;
        };
    }

    private static ModContainer container(String modId) {
        return ModList.get().getModContainerById(modId)
            .orElseThrow(() -> new IllegalArgumentException("Mod " + modId + " is not loaded"));
    }
}
