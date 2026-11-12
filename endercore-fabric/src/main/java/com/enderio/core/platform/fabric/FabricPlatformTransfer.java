package com.enderio.core.platform.fabric;

import com.enderio.core.common.transfer.IEnergyStorage;
import com.enderio.core.common.transfer.IFluidHandler;
import com.enderio.core.common.transfer.IFluidHandlerItem;
import com.enderio.core.common.transfer.IItemHandler;
import com.enderio.core.common.transfer.StateSnapshotter;
import com.enderio.core.platform.BlockLookupCache;
import com.enderio.core.platform.Exposed;
import com.enderio.core.platform.PlatformTransfer;
import com.enderio.core.platform.fabric.transfer.ComponentEnergyItemStorage;
import com.enderio.core.platform.fabric.transfer.ComponentFluidItemStorage;
import com.enderio.core.platform.fabric.transfer.FabricItemTransfer;
import com.enderio.core.platform.fabric.transfer.FabricTransferAdapters;
import com.enderio.core.shim.neoforged.neoforge.fluids.SimpleFluidContent;
import net.fabricmc.fabric.api.lookup.v1.block.BlockApiCache;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;
import team.reborn.energy.api.EnergyStorage;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * Items and fluids through the Fabric Transfer API ({@link ItemStorage#SIDED}, {@link FluidStorage#SIDED} /
 * {@link FluidStorage#ITEM}), energy through Team Reborn Energy ({@link EnergyStorage#SIDED} / {@code ITEM}), bridged
 * by {@link FabricTransferAdapters}. Exposures register as soon as the block entity type or item is registered
 * ({@link FabricRegistration}).
 * <p>
 * Caches: Fabric's {@link BlockApiCache} revalidates on its own, so {@code isValid} and the invalidation listener are
 * not used (callers re-query {@code get()} each time anyway).
 */
public final class FabricPlatformTransfer implements PlatformTransfer {

    // region Lookup

    @Override
    public @Nullable IItemHandler findItems(Level level, BlockPos pos, @Nullable Direction side) {
        return FabricTransferAdapters.wrapItems(ItemStorage.SIDED.find(level, pos, side));
    }

    @Override
    public @Nullable IFluidHandler findFluids(Level level, BlockPos pos, @Nullable Direction side) {
        return FabricTransferAdapters.wrapFluids(FluidStorage.SIDED.find(level, pos, side));
    }

    @Override
    public @Nullable IEnergyStorage findEnergy(Level level, BlockPos pos, @Nullable Direction side) {
        return FabricTransferAdapters.wrapEnergy(EnergyStorage.SIDED.find(level, pos, side));
    }

    @Override
    public @Nullable IEnergyStorage findEnergy(ItemStack stack) {
        return FabricItemTransfer.energy(stack);
    }

    @Override
    public @Nullable IFluidHandlerItem findFluids(ItemStack stack) {
        return FabricItemTransfer.fluid(stack);
    }

    @Override
    public boolean hasFluidHandler(ItemStack stack) {
        return FabricItemTransfer.hasFluidHandler(stack);
    }

    @Override
    public @Nullable IEnergyStorage unwrapEnergy(IEnergyStorage found) {
        return FabricTransferAdapters.unwrapEnergyStorage(found);
    }

    // endregion

    // region Cached lookup

    // The overloads without a listener register nothing; the others notify through FabricLookupInvalidation.

    @Override
    public BlockLookupCache<IItemHandler> cacheItems(ServerLevel level, BlockPos pos, @Nullable Direction side) {
        return new FabricBlockLookupCache<>(BlockApiCache.create(ItemStorage.SIDED, level, pos), side,
            FabricTransferAdapters::fromStorage);
    }

    @Override
    public BlockLookupCache<IItemHandler> cacheItems(ServerLevel level, BlockPos pos, @Nullable Direction side,
        BooleanSupplier isValid, Runnable invalidationListener) {
        return FabricBlockLookupCache.withListener(BlockApiCache.create(ItemStorage.SIDED, level, pos), side,
            FabricTransferAdapters::fromStorage, isValid, invalidationListener);
    }

    @Override
    public BlockLookupCache<IFluidHandler> cacheFluids(ServerLevel level, BlockPos pos, @Nullable Direction side) {
        return new FabricBlockLookupCache<>(BlockApiCache.create(FluidStorage.SIDED, level, pos), side,
            FabricTransferAdapters::fromFluidStorage);
    }

    @Override
    public BlockLookupCache<IFluidHandler> cacheFluids(ServerLevel level, BlockPos pos, @Nullable Direction side,
        BooleanSupplier isValid, Runnable invalidationListener) {
        return FabricBlockLookupCache.withListener(BlockApiCache.create(FluidStorage.SIDED, level, pos), side,
            FabricTransferAdapters::fromFluidStorage, isValid, invalidationListener);
    }

    @Override
    public BlockLookupCache<IEnergyStorage> cacheEnergy(ServerLevel level, BlockPos pos, @Nullable Direction side) {
        return new FabricBlockLookupCache<>(BlockApiCache.create(EnergyStorage.SIDED, level, pos), side,
            FabricTransferAdapters::fromEnergyStorage);
    }

    @Override
    public BlockLookupCache<IEnergyStorage> cacheEnergy(ServerLevel level, BlockPos pos, @Nullable Direction side,
        BooleanSupplier isValid, Runnable invalidationListener) {
        return FabricBlockLookupCache.withListener(BlockApiCache.create(EnergyStorage.SIDED, level, pos), side,
            FabricTransferAdapters::fromEnergyStorage, isValid, invalidationListener);
    }

    // endregion

    // region Exposure

    @Override
    public <BE extends BlockEntity> void exposeItems(Supplier<? extends BlockEntityType<BE>> type,
        SidedExposure<? super BE, IItemHandler> provider) {
        FabricRegistration.whenRegistered(type, () -> ItemStorage.SIDED.registerForBlockEntity((be, side) -> {
            Exposed<IItemHandler> exposed = provider.get(be, side);
            if (exposed == null) {
                return null;
            }

            return exposed.backing() != null
                ? FabricTransferAdapters.toStorage(exposed.view(), exposed.backing())
                : FabricTransferAdapters.toStorage(exposed.view(), requireState(exposed));
        }, type.get()));
    }

    @Override
    public <BE extends BlockEntity> void exposeFluids(Supplier<? extends BlockEntityType<BE>> type,
        SidedExposure<? super BE, IFluidHandler> provider) {
        FabricRegistration.whenRegistered(type, () -> FluidStorage.SIDED.registerForBlockEntity((be, side) -> {
            Exposed<IFluidHandler> exposed = provider.get(be, side);
            return exposed != null ? FabricTransferAdapters.toFluidStorage(exposed.view(), requireState(exposed)) : null;
        }, type.get()));
    }

    @Override
    public <BE extends BlockEntity> void exposeEnergy(Supplier<? extends BlockEntityType<BE>> type,
        SidedExposure<? super BE, IEnergyStorage> provider) {
        FabricRegistration.whenRegistered(type, () -> EnergyStorage.SIDED.registerForBlockEntity((be, side) -> {
            Exposed<IEnergyStorage> exposed = provider.get(be, side);
            return exposed != null ? FabricTransferAdapters.toEnergyStorage(exposed.view(), requireState(exposed)) : null;
        }, type.get()));
    }

    @Override
    public void exposeItemEnergy(Supplier<? extends DataComponentType<Integer>> component,
        ToIntFunction<ItemStack> capacity, List<? extends Supplier<? extends ItemLike>> items) {
        FabricRegistration.whenRegistered(items, () -> EnergyStorage.ITEM.registerForItems(
            (stack, context) -> new ComponentEnergyItemStorage(context, component.get(), capacity.applyAsInt(stack)),
            resolve(items)));
    }

    @Override
    public void exposeItemFluids(Supplier<? extends DataComponentType<SimpleFluidContent>> component,
        ToIntFunction<ItemStack> capacity, List<? extends Supplier<? extends ItemLike>> items) {
        exposeItemFluids(component, capacity, null, items);
    }

    @Override
    public void exposeItemFluids(Supplier<? extends DataComponentType<SimpleFluidContent>> component,
        ToIntFunction<ItemStack> capacity, @Nullable Predicate<Fluid> validFluid,
        List<? extends Supplier<? extends ItemLike>> items) {
        FabricRegistration.whenRegistered(items, () -> FluidStorage.ITEM.registerForItems(
            (stack, context) -> new ComponentFluidItemStorage(context, component.get(), capacity.applyAsInt(stack),
                validFluid),
            resolve(items)));
    }

    // endregion

    static ItemLike[] resolve(List<? extends Supplier<? extends ItemLike>> items) {
        return items.stream().map(Supplier::get).toArray(ItemLike[]::new);
    }

    private static StateSnapshotter<?> requireState(Exposed<?> exposed) {
        if (exposed.state() == null) {
            throw new IllegalArgumentException("Fluid and energy exposures need a StateSnapshotter, not an inventory");
        }

        return exposed.state();
    }
}
