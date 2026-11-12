package com.enderio.enderio;

import com.enderio.enderio.init.EIOFarmTasks;
import com.enderio.enderio.init.EIODataMaps;
import com.enderio.enderio.api.EnderIOAPI;
import com.enderio.enderio.compat.cctweaked.ComputerCraftCompat;
import com.enderio.enderio.config.base.BaseConfig;
import com.enderio.enderio.config.conduits.ConduitsConfig;
import com.enderio.enderio.config.machines.MachinesConfig;
import com.enderio.enderio.foundation.integrations.Integrations;
import com.enderio.enderio.init.EIOAttachments;
import com.enderio.enderio.init.EIOBlockEntities;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOCapabilityProviders;
import com.enderio.enderio.init.EIOEvents;
import com.enderio.enderio.foundation.network.EIONetwork;
import com.enderio.enderio.init.EIOConduitTypes;
import com.enderio.enderio.init.EIOCreativeTabs;
import com.enderio.enderio.init.EIOCriterions;
import com.enderio.enderio.init.EIODataComponents;
import com.enderio.enderio.init.EIOEntities;
import com.enderio.enderio.init.EIOFluids;
import com.enderio.enderio.init.EIOIngredientTypes;
import com.enderio.enderio.init.EIOItems;
import com.enderio.enderio.init.EIOLootModifiers;
import com.enderio.enderio.init.EIOMenus;
import com.enderio.enderio.init.EIOParticles;
import com.enderio.enderio.init.EIORecipes;
import com.enderio.enderio.init.EIOSounds;
import com.enderio.enderio.init.EIOTravelTargets;
import com.enderio.core.platform.PlatformConfig.ConfigType;
import com.enderio.core.platform.Services;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Shared entry point. The loader entry point (NeoForge: {@code platform.neoforge.NeoForgeEnderIO}) calls
 * {@link #init} during mod construction.
 */
public final class EnderIO {
    public static final String MOD_ID = EnderIOAPI.MOD_ID;
    public static final String ATHENA_RESOURCE_PACK_PATH = "resourcepacks/athena";

    public static Identifier rl(String path) {
        return EnderIOAPI.rl(path);
    }

    private static final Map<String, Runnable> MOD_INTEGRATIONS = Map.ofEntries(
        // TODO(26.3): Re-enable ftbultimine and laserio once they release for 26.3.
        // inventorysorter is NeoForge only (IMC) and activated by NeoForgeEnderIO.
        // A lambda, not a method reference: the compat class must only load when the mod is present.
        Map.entry("computercraft", () -> ComputerCraftCompat.init())
    );

    private static final Logger LOGGER = LogUtils.getLogger();

    private EnderIO() {
    }

    /**
     * @param registrar registers a deferred register with the loader (NeoForge: {@code register(modEventBus)}).
     *                  Called in the same order as before the platform split.
     */
    public static void init(Consumer<DeferredRegister<?>> registrar) {
        // Ensure the enderio config subdirectory is present.
        try {
            Files.createDirectories(Services.PLATFORM.configDirectory().resolve(EnderIO.MOD_ID));
        } catch (IOException e) {
            e.printStackTrace();
        }

        // Register config files
        Services.CONFIG.register(MOD_ID, ConfigType.LOCAL, BaseConfig.COMMON_SPEC, "enderio/base-common.toml");
        Services.CONFIG.register(MOD_ID, ConfigType.CLIENT, BaseConfig.CLIENT_SPEC, "enderio/base-client.toml");
        Services.CONFIG.register(MOD_ID, ConfigType.LOCAL, MachinesConfig.COMMON_SPEC, "enderio/machines-common.toml");
        Services.CONFIG.register(MOD_ID, ConfigType.CLIENT, MachinesConfig.CLIENT_SPEC, "enderio/machines-client.toml");
        Services.CONFIG.register(MOD_ID, ConfigType.LOCAL, ConduitsConfig.COMMON_SPEC, "enderio/conduits-common.toml");

        // Perform initialization and registration for everything so things are
        // registered.
        EIODataComponents.register(registrar);
        EIOCreativeTabs.register(registrar);
        EIOItems.register(registrar);
        EIOBlocks.register(registrar);
        EIOBlockEntities.register(registrar);
        EIOFluids.register(registrar);
        EIOMenus.register(registrar);
        EIORecipes.register(registrar);
        EIOLootModifiers.register(registrar);
        EIOParticles.register(registrar);
        EIOEntities.register(registrar);
        EIOAttachments.register(registrar);
        EIOCriterions.register(registrar);
        EIOIngredientTypes.register(registrar);
        EIOConduitTypes.register(registrar);
        EIOTravelTargets.register(registrar);
        EIOSounds.register(registrar);
        EIOCapabilityProviders.register();
        EIODataMaps.register();
        EIOFarmTasks.register();
        EIOEvents.register();
        EIONetwork.register();

        // Handle mod compat
        for (Map.Entry<String, Runnable> entry : MOD_INTEGRATIONS.entrySet()) {
            LOGGER.debug("Activating mod integration for {}", entry.getKey());
            if (Services.PLATFORM.isModLoaded(entry.getKey())) {
                entry.getValue().run();
            }
        }

        Integrations.register();
    }
}
