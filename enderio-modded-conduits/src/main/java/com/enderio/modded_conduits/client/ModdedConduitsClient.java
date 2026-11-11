package com.enderio.modded_conduits.client;

import com.enderio.modded_conduits.common.ModdedConduits;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;

import java.util.Map;
import java.util.function.Supplier;

@Mod(value = ModdedConduits.MOD_ID, dist = Dist.CLIENT)
public class ModdedConduitsClient {

    // TODO(26.3): Re-add the Mekanism client module once Mekanism publishes a 26.3 build.
    //  Map.entry(ModuleModIds.MEKANISM, () -> MekanismClientModule.INSTANCE)
    private static final Map<String, Supplier<ConduitClientModule>> CLIENT_MODULES = Map.of();

    public ModdedConduitsClient(IEventBus modEventBus) {
        for (var module : CLIENT_MODULES.entrySet()) {
            if (ModList.get().isLoaded(module.getKey())) {
                module.getValue().get().initialize(modEventBus);
            }
        }
    }
}
