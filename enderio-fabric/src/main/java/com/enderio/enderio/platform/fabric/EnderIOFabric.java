package com.enderio.enderio.platform.fabric;

import com.enderio.core.shim.neoforged.neoforge.registries.DeferredRegister;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.api.EnderIORegistries;
import com.enderio.enderio.api.conduits.Conduit;
import com.enderio.enderio.content.machines.MachinesLang;
import com.mojang.logging.LogUtils;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * enderio's Fabric entry point ({@code main}); the counterpart of {@code platform.neoforge.NeoForgeEnderIO}. Shared
 * construction work is in {@link EnderIO#init}; this class registers the deferred registers with the shim, the
 * datapack registry and the built-in packs, and wires the shared hooks to Fabric API events
 * ({@link FabricEnderIOEvents}), lookups ({@link FabricEnderIOLookups}) and loot ({@link FabricEnderIOLoot}).
 */
public final class EnderIOFabric implements ModInitializer {
    private static final Logger LOGGER = LogUtils.getLogger();

    @Override
    public void onInitialize() {
        // NeoForge registers deferred registers per registry, in the order of the registries; the shim registers
        // immediately. Collect them and register in vanilla registry order (blocks before items, ...), keeping
        // EnderIO.init's order within a registry.
        List<DeferredRegister<?>> registers = new ArrayList<>();
        EnderIO.init(registers::add);
        registers.stream()
            .sorted(Comparator.comparingInt(EnderIOFabric::registryOrder))
            .forEach(EnderIOFabric::register);

        // NeoForge: NewDatapackRegistryEvent#worldRegistry (synced, same codec on both sides).
        DynamicRegistries.registerSynced(EnderIORegistries.Keys.CONDUIT, Conduit.DIRECT_CODEC, Conduit.DIRECT_CODEC);

        registerBuiltinPacks();
        FabricEnderIOEvents.register();
        FabricEnderIOLookups.register();
        FabricEnderIOLoot.register();
    }

    private static int registryOrder(DeferredRegister<?> register) {
        @SuppressWarnings("unchecked")
        var registries = (net.minecraft.core.Registry<Object>) (Object) BuiltInRegistries.REGISTRY;
        Object registry = registries.getValue(register.getRegistryKey().identifier());
        return registry == null ? Integer.MAX_VALUE : registries.getId(registry);
    }

    /**
     * The registrar passed to {@link EnderIO#init}: registers each deferred register with the vanilla registries
     * (shim).
     */
    private static void register(DeferredRegister<?> register) {
        register.register();
    }

    /**
     * NeoForge: {@code AddPackFindersEvent} (feature packs, off by default). The athena resource pack is client-only
     * and comes with the Fabric client.
     */
    private static void registerBuiltinPacks() {
        ModContainer container = FabricLoader.getInstance().getModContainer(EnderIO.MOD_ID).orElseThrow();
        registerFeaturePack(container, "farming_station", MachinesLang.FARMING_STATION_EXPERIMENT);
        registerFeaturePack(container, "enderface", MachinesLang.ENDERFACE_EXPERIMENT);
        registerFeaturePack(container, "niard", MachinesLang.NIARD_EXPERIMENT);
    }

    private static void registerFeaturePack(ModContainer container, String name, Component title) {
        if (!ResourceLoader.registerBuiltinPack(EnderIO.rl(name), "data/enderio/datapacks/" + name, container, title,
            PackActivationType.NORMAL)) {
            LOGGER.warn("Ender IO: could not register the built-in data pack {}", name);
        }
    }
}
