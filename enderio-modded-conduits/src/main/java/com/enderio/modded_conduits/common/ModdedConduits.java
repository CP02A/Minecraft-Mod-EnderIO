package com.enderio.modded_conduits.common;

import com.enderio.enderio.EnderIO;
import com.enderio.enderio.api.EnderIORegistries;
import com.enderio.modded_conduits.common.modules.ConduitCommonModule;
import com.enderio.modded_conduits.common.modules.appeng.AE2ConduitsModule;
import com.enderio.modded_conduits.config.ModdedConduitsConfig;
import com.enderio.modded_conduits.data.ModConduitRecipeProvider;
import net.minecraft.data.recipes.RecipeProvider;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.data.event.GatherDataRegistryEntriesEvent;

import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static java.util.Map.entry;

@Mod(value = ModdedConduits.MOD_ID)
@EventBusSubscriber(modid = ModdedConduits.MOD_ID)
public class ModdedConduits {
    public static final String MOD_ID = EnderIO.MOD_ID + "_modded_conduits";

    // TODO: 1.22 - our own mod id.

    // TODO(26.3): Re-add the Mekanism and Refined Storage modules once those mods publish 26.3 builds. Their sources
    //  are excluded from compilation in build.gradle.kts.
    //  entry(ModuleModIds.MEKANISM, () -> MekanismModule.INSTANCE),
    //  entry(ModuleModIds.REFINED_STORAGE, () -> RefinedStorageCommonModule.INSTANCE)
    private static final Map<String, Supplier<ConduitCommonModule>> CONDUIT_MODULES = Map.ofEntries(
            entry(ModuleModIds.APPLIED_ENERGISTICS, () -> AE2ConduitsModule.INSTANCE));

    public static IEventBus modEventBus;

    public ModdedConduits(IEventBus modEventBus, ModContainer modContainer) {
        ModdedConduits.modEventBus = modEventBus;
        
        // Register config files
        modContainer.registerConfig(ModConfig.Type.LOCAL, ModdedConduitsConfig.COMMON_SPEC, "enderio/modded-conduits-common.toml");
        
        executeOnLoadedModules(module -> module.initialize(modEventBus));
    }

    public static void executeOnLoadedModules(Consumer<ConduitCommonModule> action) {
        for (var module : CONDUIT_MODULES.entrySet()) {
            if (ModList.get().isLoaded(module.getKey())) {
                action.accept(module.getValue().get());
            }
        }
    }

    /**
     * Datagen: conduits and recipes of all loaded modules. Entries use the enderio namespace and carry a mod-loaded
     * condition, so they are generated for {@code enderio} and only load when the integrated mod is present.
     */
    @SubscribeEvent
    public static void onGatherRegistryEntries(GatherDataRegistryEntriesEvent event) {
        event.gatherFor(EnderIO.MOD_ID)
            .add(EnderIORegistries.Keys.CONDUIT, context -> executeOnLoadedModules(module -> module.bootstrapConduits(context)))
            .add(RecipeProvider.asBootstrap(ModConduitRecipeProvider::new));
    }
}
