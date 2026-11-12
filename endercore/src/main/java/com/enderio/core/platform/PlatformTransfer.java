package com.enderio.core.platform;

import com.enderio.core.common.transfer.IEnergyStorage;
import com.enderio.core.common.transfer.IFluidHandler;
import com.enderio.core.common.transfer.IFluidHandlerItem;
import com.enderio.core.common.transfer.IItemHandler;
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
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * Finds and exposes item, fluid and energy handlers through the loader's transfer API, always as Ender IO's own
 * transfer interfaces ({@code com.enderio.core.common.transfer}).
 * <p>
 * NeoForge: capabilities over {@code ResourceHandler}/{@code EnergyHandler}, bridged by {@code TransferAdapters}.
 * Fabric: {@code ItemStorage.SIDED}, {@code FluidStorage.SIDED}/{@code FluidStorage.ITEM} and Team Reborn Energy
 * {@code EnergyStorage.SIDED}/{@code ITEM}, bridged by a Fabric {@code TransferAdapters}.
 */
public interface PlatformTransfer {

    // region Lookup

    @Nullable
    IItemHandler findItems(Level level, BlockPos pos, @Nullable Direction side);

    @Nullable
    IFluidHandler findFluids(Level level, BlockPos pos, @Nullable Direction side);

    @Nullable
    IEnergyStorage findEnergy(Level level, BlockPos pos, @Nullable Direction side);

    /**
     * @return the stack's energy storage, operating on {@code stack}, or null if it has none.
     */
    @Nullable
    IEnergyStorage findEnergy(ItemStack stack);

    /**
     * @return the stack's fluid handler, or null if it has none. If the item changes (bucket to water bucket), the
     *         new item is in {@link IFluidHandlerItem#getContainer()}.
     */
    @Nullable
    IFluidHandlerItem findFluids(ItemStack stack);

    /**
     * @return whether the stack exposes a fluid handler. Does not modify {@code stack}.
     */
    boolean hasFluidHandler(ItemStack stack);

    /**
     * @param found a storage returned by {@link #findEnergy(Level, BlockPos, Direction)} or {@link #cacheEnergy}.
     * @return the Ender IO energy storage behind {@code found} if Ender IO exposed it (through
     *         {@link #exposeEnergy}), otherwise null. Lets machines recognise their own kind on a neighbouring block.
     */
    @Nullable
    IEnergyStorage unwrapEnergy(IEnergyStorage found);

    // endregion

    // region Cached lookup (server levels only)

    /**
     * A cached item handler lookup at {@code pos}, queried from {@code side}.
     *
     * @param isValid              whether the cache is still wanted; once false, the listener is dropped.
     * @param invalidationListener called when the handler at the position may have changed.
     */
    BlockLookupCache<IItemHandler> cacheItems(ServerLevel level, BlockPos pos, @Nullable Direction side,
        BooleanSupplier isValid, Runnable invalidationListener);

    BlockLookupCache<IFluidHandler> cacheFluids(ServerLevel level, BlockPos pos, @Nullable Direction side,
        BooleanSupplier isValid, Runnable invalidationListener);

    BlockLookupCache<IEnergyStorage> cacheEnergy(ServerLevel level, BlockPos pos, @Nullable Direction side,
        BooleanSupplier isValid, Runnable invalidationListener);

    default BlockLookupCache<IItemHandler> cacheItems(ServerLevel level, BlockPos pos, @Nullable Direction side) {
        return cacheItems(level, pos, side, () -> true, () -> {
        });
    }

    default BlockLookupCache<IFluidHandler> cacheFluids(ServerLevel level, BlockPos pos, @Nullable Direction side) {
        return cacheFluids(level, pos, side, () -> true, () -> {
        });
    }

    default BlockLookupCache<IEnergyStorage> cacheEnergy(ServerLevel level, BlockPos pos, @Nullable Direction side) {
        return cacheEnergy(level, pos, side, () -> true, () -> {
        });
    }

    // endregion

    // region Exposure (register during mod construction)

    <BE extends BlockEntity> void exposeItems(Supplier<? extends BlockEntityType<BE>> type,
        SidedExposure<? super BE, IItemHandler> provider);

    <BE extends BlockEntity> void exposeFluids(Supplier<? extends BlockEntityType<BE>> type,
        SidedExposure<? super BE, IFluidHandler> provider);

    <BE extends BlockEntity> void exposeEnergy(Supplier<? extends BlockEntityType<BE>> type,
        SidedExposure<? super BE, IEnergyStorage> provider);

    /**
     * Exposes energy stored as an integer data component on the stack (capacity per stack, insert and extract
     * limited to the capacity).
     */
    void exposeItemEnergy(Supplier<? extends DataComponentType<Integer>> component, ToIntFunction<ItemStack> capacity,
        List<? extends Supplier<? extends ItemLike>> items);

    /**
     * Exposes a single fluid tank stored as a {@link SimpleFluidContent} data component on the stack.
     */
    void exposeItemFluids(Supplier<? extends DataComponentType<SimpleFluidContent>> component,
        ToIntFunction<ItemStack> capacity, List<? extends Supplier<? extends ItemLike>> items);

    /**
     * As {@link #exposeItemFluids(Supplier, ToIntFunction, List)}, but the tank only accepts fluids matching
     * {@code validFluid}. When the tank already holds a fluid, any valid fluid inserted is converted to the held one
     * (the behaviour of {@code StrictFluidHandlerItemStack}).
     */
    void exposeItemFluids(Supplier<? extends DataComponentType<SimpleFluidContent>> component,
        ToIntFunction<ItemStack> capacity, Predicate<Fluid> validFluid, List<? extends Supplier<? extends ItemLike>> items);

    // endregion

    /**
     * Returns the handler a block entity exposes on a side, or null for none.
     */
    @FunctionalInterface
    interface SidedExposure<BE, H> {
        @Nullable
        Exposed<H> get(BE blockEntity, @Nullable Direction side);
    }
}
