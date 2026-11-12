package com.enderio.enderio.platform.neoforge;

import com.enderio.core.platform.BlockLookup;
import com.enderio.core.platform.ItemLookup;
import com.enderio.core.platform.neoforge.NeoForgeBlockLookup;
import com.enderio.core.platform.neoforge.NeoForgeItemLookup;
import com.enderio.enderio.api.EnderIOCapabilities;
import com.enderio.enderio.api.EnderIORegistries;
import com.enderio.enderio.compat.vanilla.VanillaCompat;
import com.enderio.enderio.content.conduits.bundle.ConduitBundleBlockEntity;
import com.enderio.enderio.init.EIOBlockEntities;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.ItemCapability;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * Capability registrations that have no platform service: proxyable capabilities (NeoForge only), the conduit
 * bundle's exposure of every capability a conduit type proxies, and the spawn egg providers, which need the item
 * registry to be populated.
 */
final class NeoForgeCapabilities {
    private NeoForgeCapabilities() {
    }

    static void register(IEventBus modEventBus) {
        modEventBus.addListener(EventPriority.HIGHEST, NeoForgeCapabilities::markProxyableCapabilities);
        modEventBus.addListener(NeoForgeCapabilities::registerCapabilities);
    }

    static <T, C> BlockCapability<T, C> capability(BlockLookup<T, C> lookup) {
        return ((NeoForgeBlockLookup<T, C>) lookup).capability();
    }

    static <T, C> ItemCapability<T, C> capability(ItemLookup<T, C> lookup) {
        return ((NeoForgeItemLookup<T, C>) lookup).capability();
    }

    private static void markProxyableCapabilities(RegisterCapabilitiesEvent event) {
        // TODO: Review these
        event.setProxyable(capability(EnderIOCapabilities.SIDE_CONFIG));
        event.setProxyable(capability(EnderIOCapabilities.SOUL_BINDABLE_BLOCK));
        event.setProxyable(capability(EnderIOCapabilities.SOUL_HANDLER_BLOCK));
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        registerConduitCapabilities(event);

        for (var spawnEgg : VanillaCompat.spawnEggs()) {
            event.registerItem(capability(EnderIOCapabilities.SOUL_BINDABLE_ITEM),
                VanillaCompat.SPAWN_EGG_BINDABLE_PROVIDER::get, spawnEgg);
            event.registerItem(capability(EnderIOCapabilities.SOUL_HANDLER_ITEM),
                VanillaCompat.SPAWN_EGG_HANDLER_PROVIDER::get, spawnEgg);
        }
    }

    // region Conduits

    private static void registerConduitCapabilities(RegisterCapabilitiesEvent event) {
        EnderIORegistries.CONDUIT_TYPE.entrySet()
            .stream()
            .flatMap(e -> e.getValue().exposedCapabilities().stream())
            .forEach(e -> registerConduitCapability(event, e));
    }

    // Lookups exposed by conduit types; registered here because the conduit type registry is only populated now.
    // Conduit energy goes through Services.TRANSFER (EIOBlockEntities.CONDUIT).
    private static <TCap, TContext> void registerConduitCapability(RegisterCapabilitiesEvent event,
        BlockLookup<TCap, TContext> lookup) {
        event.registerBlockEntity(capability(lookup), EIOBlockEntities.CONDUIT.get(),
            ConduitBundleBlockEntity.createLookupProvider(lookup)::get);
    }

    // endregion
}
