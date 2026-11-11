package com.enderio.core.platform.neoforge;

import com.enderio.core.EnderCore;
import com.enderio.core.common.recipes.RecipeLookup;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;

/**
 * Sends the recipe types registered with {@link RecipeLookup#syncToClients} during datapack sync.
 * <p>
 * The shared state lives in {@link RecipeLookup}; this subscriber is only the NeoForge hook for it.
 */
@EventBusSubscriber(modid = EnderCore.MOD_ID)
public final class NeoForgeRecipeSyncHooks {
    private NeoForgeRecipeSyncHooks() {
    }

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        event.sendRecipes(RecipeLookup.clientSyncedTypes());
    }
}
