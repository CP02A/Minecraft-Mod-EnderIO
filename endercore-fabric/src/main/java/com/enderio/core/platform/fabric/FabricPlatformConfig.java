package com.enderio.core.platform.fabric;

import com.enderio.core.platform.PlatformConfig;
import fuzs.forgeconfigapiport.fabric.api.v5.ConfigRegistry;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Config files through Forge Config API Port, which provides {@link ModConfigSpec} under its NeoForge name. FCAP
 * still uses the pre-FML-12 type names: {@code LOCAL} maps to {@code COMMON}, {@code SYNCED} to {@code SERVER}.
 */
public final class FabricPlatformConfig implements PlatformConfig {
    @Override
    public void register(String modId, ConfigType type, ModConfigSpec spec) {
        ConfigRegistry.INSTANCE.register(modId, toFcap(type), spec);
    }

    @Override
    public void register(String modId, ConfigType type, ModConfigSpec spec, String fileName) {
        ConfigRegistry.INSTANCE.register(modId, toFcap(type), spec, fileName);
    }

    static ModConfig.Type toFcap(ConfigType type) {
        return switch (type) {
        case CLIENT -> ModConfig.Type.CLIENT;
        case LOCAL -> ModConfig.Type.COMMON;
        case SYNCED -> ModConfig.Type.SERVER;
        case STARTUP -> ModConfig.Type.STARTUP;
        };
    }
}
