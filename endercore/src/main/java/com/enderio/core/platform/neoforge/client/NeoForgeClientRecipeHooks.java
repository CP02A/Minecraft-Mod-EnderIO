package com.enderio.core.platform.neoforge.client;

import com.enderio.core.EnderCore;
import com.enderio.core.common.recipes.RecipeLookup;
import net.minecraft.world.item.crafting.RecipeMap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;

/**
 * Stores the recipes the server synced to this client, for {@link RecipeLookup}.
 */
@EventBusSubscriber(modid = EnderCore.MOD_ID, value = Dist.CLIENT)
public final class NeoForgeClientRecipeHooks {
    private NeoForgeClientRecipeHooks() {
    }

    /**
     * HIGHEST: recipe viewers read {@link RecipeLookup}'s client recipes from their own listeners of this event (JEI
     * 26.3 starts its plugins from a LOWEST listener, StartEventObserver), and listeners of the same priority run in
     * mod registration order, which is not defined. Storing the map first means no listener can see the old one.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRecipesReceived(RecipesReceivedEvent event) {
        RecipeLookup.setClientRecipes(event.getRecipeMap());
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        RecipeLookup.setClientRecipes(RecipeMap.EMPTY);
    }
}
