package com.enderio.enderio.platform.fabric;

import com.enderio.core.platform.BlockLookup;
import com.enderio.core.platform.Services;
import com.enderio.enderio.api.EnderIOCapabilities;
import com.enderio.enderio.api.EnderIORegistries;
import com.enderio.enderio.compat.vanilla.VanillaCompat;
import com.enderio.enderio.content.conduits.bundle.ConduitBundleBlockEntity;
import com.enderio.enderio.init.EIOBlockEntities;
import net.minecraft.world.item.Item;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Fabric counterpart of {@code platform.neoforge.NeoForgeCapabilities}: the lookups without a platform service.
 * <ul>
 *     <li>The conduit bundle exposes every lookup a conduit type proxies ({@code ConduitType#exposedCapabilities()}).
 *     Registered in common setup, after every mod's entry point has registered its conduit types (Fabric lookups
 *     accept registrations at any time). Energy goes through {@code Services.TRANSFER} ({@code EIOBlockEntities}).</li>
 *     <li>Spawn eggs are soul bindable / soul handlers.</li>
 * </ul>
 * NeoForge's proxyable capabilities ({@code RegisterCapabilitiesEvent#setProxyable}) have no Fabric equivalent and
 * are not needed: Fabric lookups are never "proxied" by the loader.
 */
final class FabricEnderIOLookups {
    private FabricEnderIOLookups() {
    }

    static void register() {
        Services.EVENTS.onCommonSetup(FabricEnderIOLookups::registerConduitLookups);
        Services.EVENTS.onCommonSetup(FabricEnderIOLookups::registerSpawnEggs);
    }

    private static void registerConduitLookups() {
        Set<BlockLookup<?, ?>> lookups = new HashSet<>();
        EnderIORegistries.CONDUIT_TYPE.forEach(type -> lookups.addAll(type.exposedCapabilities()));
        lookups.forEach(FabricEnderIOLookups::registerConduitLookup);
    }

    private static <T, C> void registerConduitLookup(BlockLookup<T, C> lookup) {
        lookup.registerBlockEntity(EIOBlockEntities.CONDUIT, ConduitBundleBlockEntity.createLookupProvider(lookup));
    }

    private static void registerSpawnEggs() {
        List<Supplier<Item>> eggs = VanillaCompat.spawnEggs().stream().map(egg -> (Supplier<Item>) () -> egg).toList();
        EnderIOCapabilities.SOUL_BINDABLE_ITEM.registerItems(VanillaCompat.SPAWN_EGG_BINDABLE_PROVIDER, eggs);
        EnderIOCapabilities.SOUL_HANDLER_ITEM.registerItems(VanillaCompat.SPAWN_EGG_HANDLER_PROVIDER, eggs);
    }
}
