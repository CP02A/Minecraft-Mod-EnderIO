package com.enderio.core.platform.neoforge;

import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.ICapabilityProvider;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Registers NeoForge capability providers handed to the deprecated, NeoForge-typed endercore APIs
 * ({@code BlockEntityTypeDeferredRegister.Builder#capability}). Queued with the platform service registrations and
 * replayed in endercore's {@code RegisterCapabilitiesEvent} listener.
 * <p>
 * Remove together with those APIs once Ender IO registers through {@code PlatformTransfer} and {@code BlockLookup}.
 */
public final class NeoForgeCapabilityBridge {
    private NeoForgeCapabilityBridge() {
    }

    /**
     * Registers {@code provider} for the block entity type in {@code holder}, if the holder was registered.
     */
    public static <BE extends BlockEntity, T, C> void registerBlockEntity(
        DeferredHolder<BlockEntityType<?>, BlockEntityType<BE>> holder, BlockCapability<T, C> capability,
        ICapabilityProvider<? super BE, C, T> provider) {
        NeoForgePlatformTransfer.CAPABILITIES.add(event -> {
            // Before: registered by a listener the deferred register added in register(IEventBus). An unregistered
            // deferred register leaves its holders unbound; skip them as before.
            if (holder.isBound()) {
                event.registerBlockEntity(capability, holder.value(), provider);
            }
        });
    }
}
