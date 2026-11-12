package com.enderio.enderio.init;

import com.enderio.core.platform.PlatformEvents.TickPhase;
import com.enderio.core.platform.Services;
import com.enderio.enderio.AlphaWarning;
import com.enderio.enderio.content.conduits.ConduitSorter;
import com.enderio.enderio.content.conduits.network.ConduitNetworkSavedData;
import com.enderio.enderio.content.fire_crafting.FireCraftingManager;
import com.enderio.enderio.content.machines.capacitor_bank.CapacitorBankSavedData;
import com.enderio.enderio.content.tools.hang_glider.PlayerMovementHandler;
import com.enderio.enderio.content.tools.vials.SoulVialItem;
import com.enderio.enderio.content.travel.TravelTargetSavedData;
import com.enderio.enderio.foundation.souldata.EngineSoul;
import com.enderio.enderio.foundation.souldata.FarmSoul;
import com.enderio.enderio.foundation.souldata.SolarSoul;
import com.enderio.enderio.foundation.souldata.SpawnerSoul;

/**
 * Lifecycle and tick callbacks through {@link Services#EVENTS}. Gameplay events without a platform service (block
 * interaction, spawning, teleports, ...) call shared hook methods from the loader's subscriber
 * (NeoForge: {@code platform.neoforge.NeoForgeEnderIOEvents}). Called once during mod construction.
 */
public final class EIOEvents {
    private EIOEvents() {
    }

    public static void register() {
        Services.EVENTS.onCommonSetup(SoulVialItem::registerDispenserBehavior);

        Services.EVENTS.onPlayerLoggedIn(TravelTargetSavedData::syncToPlayer);
        if (Services.PLATFORM.isPhysicalClient()) {
            Services.EVENTS.onPlayerLoggedIn(AlphaWarning::playerJoin);
        }

        Services.EVENTS.onPlayerTick(TickPhase.START, PlayerMovementHandler::onPlayerTick);
        Services.EVENTS.onServerLevelTick(TickPhase.START, FireCraftingManager::onServerLevelTick);
        Services.EVENTS.onServerLevelTick(TickPhase.END, CapacitorBankSavedData::onLevelTick);
        Services.EVENTS.onServerLevelTick(TickPhase.END, ConduitNetworkSavedData::onLevelTick);
        Services.EVENTS.onServerStarted(ConduitSorter::serverSortTypes);

        SpawnerSoul.register();
        EngineSoul.register();
        FarmSoul.register();
        SolarSoul.register();
    }
}
