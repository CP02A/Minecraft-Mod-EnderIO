package com.enderio.core.client.recipes;

import com.enderio.core.EnderCore;
import com.enderio.core.common.recipes.RecipeLookup;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;
import net.minecraft.world.item.crafting.RecipeMap;

/**
 * Stores the recipes the server synced to this client, for {@link RecipeLookup}.
 */
@EventBusSubscriber(modid = EnderCore.MOD_ID, value = Dist.CLIENT)
public final class ClientRecipeEvents {
    private ClientRecipeEvents() {
    }

    @SubscribeEvent
    public static void onRecipesReceived(RecipesReceivedEvent event) {
        RecipeLookup.setClientRecipes(event.getRecipeMap());
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        RecipeLookup.setClientRecipes(RecipeMap.EMPTY);
    }
}
