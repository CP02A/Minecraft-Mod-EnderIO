package com.enderio.core.common.recipes;

import com.enderio.core.EnderCore;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;

/**
 * Sends the recipe types registered with {@link RecipeLookup#syncToClients} during datapack sync.
 */
@EventBusSubscriber(modid = EnderCore.MOD_ID)
public final class RecipeSyncEvents {
    private RecipeSyncEvents() {
    }

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        event.sendRecipes(RecipeLookup.clientSyncedTypes());
    }
}
