package com.enderio.enderio.platform.neoforge;

import com.enderio.core.platform.Services;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.api.EnderIORegistries;
import com.enderio.enderio.api.conduits.Conduit;
import com.enderio.enderio.content.machines.MachinesLang;
import com.enderio.enderio.foundation.lang.EIOCommonLang;
import com.enderio.enderio.platform.neoforge.compat.InventorySorterCompat;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import com.enderio.enderio.platform.neoforge.client.NeoForgeEnderIOClient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.registries.NewDatapackRegistryEvent;
import net.neoforged.neoforge.registries.NewRegistryEvent;

/**
 * enderio's NeoForge entry point. Shared construction work is in {@link EnderIO#init}.
 */
@Mod(EnderIO.MOD_ID)
public final class NeoForgeEnderIO {

    public NeoForgeEnderIO(ModContainer modContainer, IEventBus modEventBus) {
        EnderIO.init(register -> register.register(modEventBus));
        NeoForgeLootModifiers.register(modEventBus);

        // NeoForge-only mod compat (IMC).
        if (Services.PLATFORM.isModLoaded("inventorysorter")) {
            InventorySorterCompat.init(modEventBus);
        }

        modEventBus.addListener(NeoForgeEnderIO::registerRegistries);
        modEventBus.addListener(NeoForgeEnderIO::registerDatapackRegistries);
        modEventBus.addListener(NeoForgeEnderIO::addBuiltInPacks);

        NeoForgeEnderIOEvents.register(modEventBus);

        if (Services.PLATFORM.isPhysicalClient()) {
            NeoForgeEnderIOClient.init(modContainer, modEventBus);
        }
    }

    private static void registerRegistries(NewRegistryEvent event) {
        event.register(EnderIORegistries.TRAVEL_TARGET_TYPES);
        event.register(EnderIORegistries.TRAVEL_TARGET_SERIALIZERS);
        event.register(EnderIORegistries.CONDUIT_TYPE);
        event.register(EnderIORegistries.CONDUIT_DATA_TYPE);
        event.register(EnderIORegistries.CONDUIT_CONNECTION_CONFIG_TYPE);
        event.register(EnderIORegistries.CONDUIT_NODE_DATA_TYPE);
        event.register(EnderIORegistries.CONDUIT_NETWORK_CONTEXT_TYPE);
    }

    private static void registerDatapackRegistries(NewDatapackRegistryEvent event) {
        event.worldRegistry(EnderIORegistries.Keys.CONDUIT, Conduit.DIRECT_CODEC, Conduit.DIRECT_CODEC);
    }

    private static void addBuiltInPacks(final AddPackFindersEvent event) {
        if (event.getPackType() == PackType.CLIENT_RESOURCES && Services.PLATFORM.isModLoaded("athena")) {
            event.addPackFinders(EnderIO.rl(EnderIO.ATHENA_RESOURCE_PACK_PATH), PackType.CLIENT_RESOURCES,
                EIOCommonLang.RESOURCE_PACK_ATHENA, PackSource.BUILT_IN, false, Pack.Position.TOP);
        }

        event.addPackFinders(
            Identifier.fromNamespaceAndPath(EnderIO.MOD_ID, "data/enderio/datapacks/farming_station"),
            PackType.SERVER_DATA, MachinesLang.FARMING_STATION_EXPERIMENT, PackSource.FEATURE, false,
            Pack.Position.TOP);

        event.addPackFinders(
            Identifier.fromNamespaceAndPath(EnderIO.MOD_ID, "data/enderio/datapacks/enderface"),
            PackType.SERVER_DATA, MachinesLang.ENDERFACE_EXPERIMENT, PackSource.FEATURE, false, Pack.Position.TOP);

        event.addPackFinders(
            Identifier.fromNamespaceAndPath(EnderIO.MOD_ID, "data/enderio/datapacks/niard"),
            PackType.SERVER_DATA, MachinesLang.NIARD_EXPERIMENT, PackSource.FEATURE, false, Pack.Position.TOP);
    }
}
