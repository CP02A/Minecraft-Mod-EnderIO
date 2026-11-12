package com.enderio.enderio.platform.fabric.client;

import com.enderio.core.platform.PlatformEvents;
import com.enderio.core.platform.Services;
import com.enderio.core.platform.client.ClientServices;
import com.enderio.core.platform.fabric.client.SyncedRecipeLookup;
import com.enderio.enderio.client.content.travel.TravelClientEventHandler;
import com.enderio.enderio.content.conduits.ConduitSorter;
import com.enderio.enderio.content.decor.DarkSteelLadderHandler;
import com.enderio.enderio.content.machines.farming_station.FarmingStationBlockEntity;
import com.enderio.enderio.content.machines.slicer.SlicerRecipeManager;
import com.enderio.enderio.content.machines.soul_engine.SoulEngineBlockEntity;
import com.enderio.enderio.foundation.recipe.MachineRecipeCaches;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.recipe.v1.sync.ClientRecipeSynchronizedEvent;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.crafting.RecipeMap;

/**
 * Fabric counterpart of {@code NeoForgeEnderIOClientEvents}: shared hooks that only run on the physical client.
 * Like there, the player tick and the right-click hooks also run for the integrated server's players (Fabric's
 * {@code UseBlockCallback}/{@code UseItemCallback} fire on both logical sides). The empty-hand right click
 * ({@code RightClickEmpty}) is {@code MinecraftEmptyClickMixin}.
 */
public final class FabricEnderIOClientEvents {
    private FabricEnderIOClientEvents() {
    }

    public static void register() {
        Services.EVENTS.onPlayerTick(PlatformEvents.TickPhase.START, DarkSteelLadderHandler::onTick);
        ClientServices.CLIENT.onItemTooltip((stack, context, player, lines) -> DarkSteelLadderHandler.onTooltip(stack, lines));

        // NeoForge: ClientPlayerNetworkEvent.LoggingIn.
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
            ConduitSorter.clientSortTypes(handler.registryAccess()));

        // NeoForge: RecipesReceivedEvent. Fabric syncs the recipes whose serializers endercore registered for sync.
        ClientRecipeSynchronizedEvent.EVENT.register((client, recipes) -> {
            RecipeMap recipeMap = SyncedRecipeLookup.recipeMap(recipes.recipes());
            SoulEngineBlockEntity.onRecipesReceived();
            FarmingStationBlockEntity.onRecipesReceived();
            SlicerRecipeManager.onRecipesUpdated(recipeMap);
            MachineRecipeCaches.onRecipesUpdated(recipeMap);
        });

        // Block teleports by right click (NeoForge: PlayerInteractEvent.RightClickBlock/RightClickItem, cancelled
        // with SUCCESS). Registered after the main entry point's UseBlockCallback, as NeoForge adds these last.
        UseBlockCallback.EVENT.register((player, level, hand, hitResult) ->
            TravelClientEventHandler.blockOrItemClick(player, level) ? InteractionResult.SUCCESS : InteractionResult.PASS);
        UseItemCallback.EVENT.register((player, level, hand) ->
            TravelClientEventHandler.blockOrItemClick(player, level) ? InteractionResult.SUCCESS : InteractionResult.PASS);
    }
}
