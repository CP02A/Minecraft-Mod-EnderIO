package com.enderio.enderio.platform.neoforge;

import com.enderio.core.platform.Services;
import com.enderio.enderio.api.components.GrindingBallData;
import com.enderio.enderio.content.conduits.bundle.ConduitBundleBlock;
import com.enderio.enderio.content.conduits.bundle.ConduitSpectatorOpenScreenEvent;
import com.enderio.enderio.content.conduits.network.ConduitNetworkSavedData;
import com.enderio.enderio.content.fire_crafting.FireCraftingManager;
import com.enderio.enderio.content.machines.capacitor_bank.CapacitorBankBlock;
import com.enderio.enderio.content.machines.obelisks.aversion.AversionObeliskManager;
import com.enderio.enderio.content.machines.obelisks.inhibitor.InhibitorObeliskManager;
import com.enderio.enderio.content.machines.obelisks.relocator.RelocatorObeliskManager;
import com.enderio.enderio.content.machines.powered_spawner.MobSpawnTask;
import com.enderio.enderio.content.machines.slicer.SlicerRecipeManager;
import com.enderio.enderio.content.tools.hang_glider.UseGliderAdvancementBenefit;
import com.enderio.enderio.content.tools.vials.SoulVialItem;
import com.enderio.enderio.content.tools.vials.VoidVialItem;
import com.enderio.enderio.content.travel.TravelTargetSavedData;
import com.enderio.enderio.foundation.block.WrenchableBlockHandler;
import com.enderio.enderio.foundation.datamap.RangeExtender;
import com.enderio.enderio.foundation.datamap.VatReagent;
import com.enderio.enderio.foundation.integrations.WrenchCompat;
import com.enderio.enderio.foundation.migration.LegacySavedDataMigration;
import com.enderio.enderio.foundation.recipe.MachineRecipeCaches;
import com.enderio.enderio.init.EIOCreativeTabs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.TriState;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * NeoForge event subscribers for shared code. Each listener only adapts the NeoForge event to a shared hook method,
 * so the Fabric project can call the same hooks from Fabric API callbacks or Ender IO mixins. Lifecycle and tick
 * callbacks go through {@code Services.EVENTS} instead ({@code init.EIOEvents}).
 */
public final class NeoForgeEnderIOEvents {
    private NeoForgeEnderIOEvents() {
    }

    static void register(IEventBus modEventBus) {
        IEventBus gameBus = NeoForge.EVENT_BUS;

        NeoForgeCapabilities.register(modEventBus);

        // region Mod bus

        modEventBus.addListener(BuildCreativeModeTabContentsEvent.class,
            event -> EIOCreativeTabs.addToExistingTabs(event.getTabKey(), event));

        // Data maps are NeoForge-only for now (plan section 2: an Ender IO reload listener on Fabric).
        modEventBus.addListener(RegisterDataMapTypesEvent.class, event -> {
            event.register(VatReagent.DATA_MAP);
            event.register(RangeExtender.DATA_MAP);
            event.register(GrindingBallData.DATA_MAP_TYPE);
        });

        // endregion

        // region Server lifecycle and data

        gameBus.addListener(ServerAboutToStartEvent.class,
            event -> LegacySavedDataMigration.onServerAboutToStart(event.getServer()));

        // Fired when a data reload starts (before the new recipes are applied).
        gameBus.addListener(AddServerReloadListenersEvent.class, event -> {
            SlicerRecipeManager.onDataReloadStarting();
            MachineRecipeCaches.onDataReloadStarting();
        });

        gameBus.addListener(ChunkEvent.Unload.class,
            event -> ConduitNetworkSavedData.onChunkUnloaded(event.getLevel(), event.getChunk()));

        gameBus.addListener(BlockEvent.NeighborNotifyEvent.class,
            event -> FireCraftingManager.onNeighborNotify(event.getLevel(), event.getPos()));

        // endregion

        // region Players

        gameBus.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer serverPlayer) {
                TravelTargetSavedData.syncToPlayer(serverPlayer);
            }
        });

        gameBus.addListener(PlayerXpEvent.PickupXp.class,
            event -> VoidVialItem.collectEXP(event.getEntity(), event.getOrb()));

        gameBus.addListener(AdvancementEvent.AdvancementEarnEvent.class,
            event -> UseGliderAdvancementBenefit.onEarnAdvancement(event.getEntity(), event.getAdvancement()));

        gameBus.addListener(PlayerInteractEvent.EntityInteract.class, event -> {
            InteractionResult result = SoulVialItem.onEntityInteract(event.getEntity(), event.getHand(),
                event.getItemStack(), event.getTarget());
            if (result != null) {
                event.setCancellationResult(result);
                event.setCanceled(true);
            }
        });

        // endregion

        // region Block interaction

        gameBus.addListener(PlayerInteractEvent.RightClickBlock.class, event -> {
            if (CapacitorBankBlock.rightClickBlock(event.getEntity(), event.getLevel(), event.getHitVec())) {
                event.setCanceled(true);
            }
        });

        gameBus.addListener(PlayerInteractEvent.RightClickBlock.class, event -> {
            if (WrenchCompat.onRightClickBlock(event.getEntity(), event.getHand(), event.getLevel(), event.getPos())) {
                event.setUseBlock(TriState.TRUE);
                event.setUseItem(TriState.FALSE);
            }
        });

        gameBus.addListener(PlayerInteractEvent.RightClickBlock.class, event -> {
            if (ConduitSpectatorOpenScreenEvent.onRightClick(event.getEntity(), event.getLevel(), event.getPos(),
                event.getHitVec(), event.getUseItem().isFalse())) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
        });

        gameBus.addListener(UseItemOnBlockEvent.class, event -> {
            InteractionResult result = WrenchableBlockHandler.onItemUse(event.getItemStack(), event.getUseOnContext());
            if (result != null) {
                event.cancelWithResult(result);
            }
        });

        gameBus.addListener(EventPriority.LOWEST, BreakBlockEvent.class, event -> {
            if (event.isCanceled()) {
                ConduitBundleBlock.handleCancelledBlockBreak(event.getPlayer(), event.getPos(), event.getState());
            }
        });

        // endregion

        // region Entities

        gameBus.addListener(EntityTickEvent.Pre.class, event -> MobSpawnTask.tickNoAIMobs(event.getEntity()));

        gameBus.addListener(FinalizeSpawnEvent.class, event -> {
            if (AversionObeliskManager.onFinalizeSpawn(event.getEntity(), event.getLevel().getLevel(),
                event.getSpawnType(), event.getX(), event.getY(), event.getZ())) {
                event.setSpawnCancelled(true);
            }
        });

        gameBus.addListener(FinalizeSpawnEvent.class,
            event -> RelocatorObeliskManager.onFinalizeSpawn(event.getEntity(), event.getLevel().getLevel(),
                event.getSpawnType(), event.getX(), event.getY(), event.getZ()));

        gameBus.addListener(EntityTeleportEvent.class, event -> {
            boolean command = event instanceof EntityTeleportEvent.TeleportCommand
                || event instanceof EntityTeleportEvent.SpreadPlayersCommand;
            if (InhibitorObeliskManager.shouldCancelTeleport(event.getEntity(), command, event.getPrevX(),
                event.getPrevY(), event.getPrevZ(), event.getTargetX(), event.getTargetY(), event.getTargetZ())) {
                event.setCanceled(true);
            }
        });

        // endregion

        if (Services.PLATFORM.isPhysicalClient()) {
            NeoForgeEnderIOClientEvents.register(gameBus);
        }
    }
}
