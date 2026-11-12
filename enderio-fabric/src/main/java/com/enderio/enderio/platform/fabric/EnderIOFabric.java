package com.enderio.enderio.platform.fabric;

import com.enderio.core.shim.neoforged.neoforge.registries.DeferredRegister;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.api.EnderIORegistries;
import com.enderio.enderio.api.conduits.Conduit;
import com.mojang.logging.LogUtils;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.registries.BuiltInRegistries;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * enderio's Fabric entry point ({@code main}); the counterpart of {@code platform.neoforge.NeoForgeEnderIO}. Shared
 * construction work is in {@link EnderIO#init}; this class registers the deferred registers with the shim, the
 * datapack registry, and wires the shared hooks to Fabric API events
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

        // NeoForge also registers three built-in "feature packs" (AddPackFindersEvent) that only enable Ender IO's
        // custom feature flags (pack.mcmeta "features", no data). Fabric has no custom feature flags (the flagged
        // content is always enabled, FabricExtensions#customFeatureFlag) and Fabric API refuses packs without data
        // (ModNioPackResources#create), in dev and from the jar alike, so they are not registered.
        FabricExtensions.init();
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
}
