package com.enderio.enderio.platform.neoforge.client;

import com.enderio.enderio.client.content.travel.TravelClientEventHandler;
import com.enderio.enderio.content.conduits.ConduitSorter;
import com.enderio.enderio.content.decor.DarkSteelLadderHandler;
import com.enderio.enderio.content.machines.farming_station.FarmingStationBlockEntity;
import com.enderio.enderio.content.machines.slicer.SlicerRecipeManager;
import com.enderio.enderio.content.machines.soul_engine.SoulEngineBlockEntity;
import com.enderio.enderio.foundation.recipe.MachineRecipeCaches;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Game-bus subscribers for shared hooks that only run on the physical client (previously
 * {@code @EventBusSubscriber(value = Dist.CLIENT)} or client-only events in shared classes). Only loaded on the
 * physical client.
 */
public final class NeoForgeEnderIOClientEvents {
    private NeoForgeEnderIOClientEvents() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(PlayerTickEvent.Pre.class, event -> DarkSteelLadderHandler.onTick(event.getEntity()));
        gameBus.addListener(ItemTooltipEvent.class,
            event -> DarkSteelLadderHandler.onTooltip(event.getItemStack(), event.getToolTip()));

        gameBus.addListener(ClientPlayerNetworkEvent.LoggingIn.class,
            event -> ConduitSorter.clientSortTypes(event.getPlayer().registryAccess()));

        gameBus.addListener(RecipesReceivedEvent.class, event -> {
            SoulEngineBlockEntity.onRecipesReceived();
            FarmingStationBlockEntity.onRecipesReceived();
            SlicerRecipeManager.onRecipesUpdated(event.getRecipeMap());
            MachineRecipeCaches.onRecipesUpdated(event.getRecipeMap());
        });

        // Block teleports by right click (previously TravelClientEventHandler's subscribers; these events also fire
        // for the integrated server's player).
        gameBus.addListener(PlayerInteractEvent.RightClickEmpty.class,
            event -> TravelClientEventHandler.emptyClick(event.getEntity(), event.getLevel(), event.getHand(),
                event.getItemStack()));
        gameBus.addListener(PlayerInteractEvent.RightClickBlock.class, event -> {
            if (TravelClientEventHandler.blockOrItemClick(event.getEntity(), event.getLevel())) {
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
            }
        });
        gameBus.addListener(PlayerInteractEvent.RightClickItem.class, event -> {
            if (TravelClientEventHandler.blockOrItemClick(event.getEntity(), event.getLevel())) {
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
            }
        });
    }
}
