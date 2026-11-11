package com.enderio.modded_conduits.datagen;

import com.enderio.modded_conduits.common.ModdedConduits;
import com.enderio.modded_conduits.datagen.client.ModdedConduitsLanguageProvider;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.data.event.GatherDataEvent;

@EventBusSubscriber(modid = ModdedConduits.MOD_ID)
public class ModdedConduitsDataGen {

    // TODO: Modular datagen so missing mods don't matter too much.
    // Conduits and recipes are gathered in ModdedConduits#onGatherRegistryEntries.
    @SubscribeEvent
    public static void onGatherData(GatherDataEvent.Client event) {
        event.createProvider(ModdedConduitsLanguageProvider::new);

        // TODO(26.3): ModdedConduitsItemModelProvider only generated the Mekanism chemical filter model. Port it to
        //  the vanilla ModelProvider when the Mekanism module comes back.
    }
}
