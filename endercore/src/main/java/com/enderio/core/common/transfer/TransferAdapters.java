package com.enderio.core.common.transfer;

import com.enderio.core.platform.neoforge.transfer.NeoForgeTransferAdapters;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jetbrains.annotations.Nullable;

/**
 * Deprecated facade over {@link NeoForgeTransferAdapters}, kept so code that still uses NeoForge capabilities
 * directly keeps compiling. Every method delegates unchanged.
 * <p>
 * Shared code should use {@link com.enderio.core.platform.Services#TRANSFER} instead: {@code find*} for lookups,
 * {@code expose*} with {@link com.enderio.core.platform.Exposed} for block entities and {@code cache*} for cached
 * neighbour lookups. Remove this class once Ender IO no longer calls it (plan phase 3b); it must be gone before the
 * NeoForge code moves to its own project (phase 4).
 */
@Deprecated
public final class TransferAdapters {
    private TransferAdapters() {
    }

    // region Ender IO -> NeoForge

    public static ResourceHandler<ItemResource> toResourceHandler(IItemHandlerModifiable handler) {
        return NeoForgeTransferAdapters.toResourceHandler(handler);
    }

    public static ResourceHandler<ItemResource> toResourceHandler(IItemHandler view, IItemHandlerModifiable backing) {
        return NeoForgeTransferAdapters.toResourceHandler(view, backing);
    }

    public static <S> ResourceHandler<ItemResource> toResourceHandler(IItemHandler view, StateSnapshotter<S> state) {
        return NeoForgeTransferAdapters.toResourceHandler(view, state);
    }

    public static <S> ResourceHandler<FluidResource> toFluidResourceHandler(IFluidHandler view, StateSnapshotter<S> state) {
        return NeoForgeTransferAdapters.toFluidResourceHandler(view, state);
    }

    public static <S> EnergyHandler toEnergyHandler(IEnergyStorage view, StateSnapshotter<S> state) {
        return NeoForgeTransferAdapters.toEnergyHandler(view, state);
    }

    public static ResourceHandler<ItemResource> exposeItems(@Nullable IItemHandler view, IItemHandlerModifiable backing) {
        return NeoForgeTransferAdapters.exposeItems(view, backing);
    }

    public static ResourceHandler<ItemResource> exposeItems(@Nullable IItemHandler view, StateSnapshotter<?> state) {
        return NeoForgeTransferAdapters.exposeItems(view, state);
    }

    public static ResourceHandler<FluidResource> exposeFluids(@Nullable IFluidHandler view, StateSnapshotter<?> state) {
        return NeoForgeTransferAdapters.exposeFluids(view, state);
    }

    public static EnergyHandler exposeEnergy(@Nullable IEnergyStorage view, StateSnapshotter<?> state) {
        return NeoForgeTransferAdapters.exposeEnergy(view, state);
    }

    // endregion

    // region NeoForge -> Ender IO

    public static IItemHandler fromResourceHandler(ResourceHandler<ItemResource> handler) {
        return NeoForgeTransferAdapters.fromResourceHandler(handler);
    }

    public static IFluidHandler fromFluidResourceHandler(ResourceHandler<FluidResource> handler) {
        return NeoForgeTransferAdapters.fromFluidResourceHandler(handler);
    }

    public static IEnergyStorage fromEnergyHandler(EnergyHandler handler) {
        return NeoForgeTransferAdapters.fromEnergyHandler(handler);
    }

    @Nullable
    public static IItemHandler wrapItems(@Nullable ResourceHandler<ItemResource> handler) {
        return NeoForgeTransferAdapters.wrapItems(handler);
    }

    @Nullable
    public static IFluidHandler wrapFluids(@Nullable ResourceHandler<FluidResource> handler) {
        return NeoForgeTransferAdapters.wrapFluids(handler);
    }

    @Nullable
    public static IEnergyStorage wrapEnergy(@Nullable EnergyHandler handler) {
        return NeoForgeTransferAdapters.wrapEnergy(handler);
    }

    @Nullable
    public static IEnergyStorage unwrapEnergy(@Nullable EnergyHandler handler) {
        return NeoForgeTransferAdapters.unwrapEnergy(handler);
    }

    // endregion
}
