package com.enderio.core.platform.neoforge;

import com.enderio.core.common.transfer.IEnergyStorage;
import com.enderio.core.common.transfer.IFluidHandler;
import com.enderio.core.common.transfer.IFluidHandlerItem;
import com.enderio.core.common.transfer.IItemHandler;
import com.enderio.core.common.transfer.StateSnapshotter;
import com.enderio.core.platform.BlockLookupCache;
import com.enderio.core.platform.Exposed;
import com.enderio.core.platform.PendingRegistrations;
import com.enderio.core.platform.PlatformTransfer;
import com.enderio.core.platform.neoforge.transfer.NeoForgeItemTransfer;
import com.enderio.core.platform.neoforge.transfer.NeoForgeStrictItemFluidHandler;
import com.enderio.core.platform.neoforge.transfer.NeoForgeTransferAdapters;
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
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.transfer.energy.ItemAccessEnergyHandler;
import net.neoforged.neoforge.transfer.fluid.ItemAccessFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * Lookups query NeoForge capabilities and wrap the result with {@link NeoForgeTransferAdapters}; item lookups use
 * {@link NeoForgeItemTransfer}. Exposures are queued and registered in {@link RegisterCapabilitiesEvent} (see
 * {@link NeoForgeModBusHooks}).
 */
public final class NeoForgePlatformTransfer implements PlatformTransfer {
    /**
     * Every capability registration made through the platform services (transfer exposures, {@code BlockLookup}s,
     * {@code ItemLookup}s and the block entity type builder).
     */
    public static final PendingRegistrations<Consumer<RegisterCapabilitiesEvent>> CAPABILITIES =
        new PendingRegistrations<>("capabilities");

    @Override
    public @Nullable IItemHandler findItems(Level level, BlockPos pos, @Nullable Direction side) {
        return NeoForgeTransferAdapters.wrapItems(level.getCapability(Capabilities.Item.BLOCK, pos, side));
    }

    @Override
    public @Nullable IFluidHandler findFluids(Level level, BlockPos pos, @Nullable Direction side) {
        return NeoForgeTransferAdapters.wrapFluids(level.getCapability(Capabilities.Fluid.BLOCK, pos, side));
    }

    @Override
    public @Nullable IEnergyStorage findEnergy(Level level, BlockPos pos, @Nullable Direction side) {
        return NeoForgeTransferAdapters.wrapEnergy(level.getCapability(Capabilities.Energy.BLOCK, pos, side));
    }

    @Override
    public @Nullable IEnergyStorage unwrapEnergy(IEnergyStorage found) {
        return NeoForgeTransferAdapters.unwrapEnergyStorage(found);
    }

    @Override
    public @Nullable IEnergyStorage findEnergy(ItemStack stack) {
        return NeoForgeItemTransfer.energy(stack);
    }

    @Override
    public @Nullable IFluidHandlerItem findFluids(ItemStack stack) {
        return NeoForgeItemTransfer.fluid(stack);
    }

    @Override
    public boolean hasFluidHandler(ItemStack stack) {
        return NeoForgeItemTransfer.hasFluidHandler(stack);
    }

    @Override
    public BlockLookupCache<IItemHandler> cacheItems(ServerLevel level, BlockPos pos, @Nullable Direction side,
        BooleanSupplier isValid, Runnable invalidationListener) {
        return new NeoForgeBlockLookupCache<>(
            BlockCapabilityCache.create(Capabilities.Item.BLOCK, level, pos, side, isValid, invalidationListener),
            NeoForgeTransferAdapters::fromResourceHandler);
    }

    @Override
    public BlockLookupCache<IFluidHandler> cacheFluids(ServerLevel level, BlockPos pos, @Nullable Direction side,
        BooleanSupplier isValid, Runnable invalidationListener) {
        return new NeoForgeBlockLookupCache<>(
            BlockCapabilityCache.create(Capabilities.Fluid.BLOCK, level, pos, side, isValid, invalidationListener),
            NeoForgeTransferAdapters::fromFluidResourceHandler);
    }

    @Override
    public BlockLookupCache<IEnergyStorage> cacheEnergy(ServerLevel level, BlockPos pos, @Nullable Direction side,
        BooleanSupplier isValid, Runnable invalidationListener) {
        return new NeoForgeBlockLookupCache<>(
            BlockCapabilityCache.create(Capabilities.Energy.BLOCK, level, pos, side, isValid, invalidationListener),
            NeoForgeTransferAdapters::fromEnergyHandler);
    }

    @Override
    public <BE extends BlockEntity> void exposeItems(Supplier<? extends BlockEntityType<BE>> type,
        SidedExposure<? super BE, IItemHandler> provider) {
        CAPABILITIES.add(event -> event.registerBlockEntity(Capabilities.Item.BLOCK, type.get(), (be, side) -> {
            Exposed<IItemHandler> exposed = provider.get(be, side);
            if (exposed == null) {
                return null;
            }

            return exposed.backing() != null
                ? NeoForgeTransferAdapters.exposeItems(exposed.view(), exposed.backing())
                : NeoForgeTransferAdapters.exposeItems(exposed.view(), exposed.state());
        }));
    }

    @Override
    public <BE extends BlockEntity> void exposeFluids(Supplier<? extends BlockEntityType<BE>> type,
        SidedExposure<? super BE, IFluidHandler> provider) {
        CAPABILITIES.add(event -> event.registerBlockEntity(Capabilities.Fluid.BLOCK, type.get(), (be, side) -> {
            Exposed<IFluidHandler> exposed = provider.get(be, side);
            return exposed != null ? NeoForgeTransferAdapters.exposeFluids(exposed.view(), requireState(exposed)) : null;
        }));
    }

    @Override
    public <BE extends BlockEntity> void exposeEnergy(Supplier<? extends BlockEntityType<BE>> type,
        SidedExposure<? super BE, IEnergyStorage> provider) {
        CAPABILITIES.add(event -> event.registerBlockEntity(Capabilities.Energy.BLOCK, type.get(), (be, side) -> {
            Exposed<IEnergyStorage> exposed = provider.get(be, side);
            return exposed != null ? NeoForgeTransferAdapters.exposeEnergy(exposed.view(), requireState(exposed)) : null;
        }));
    }

    @Override
    public void exposeItemEnergy(Supplier<? extends DataComponentType<Integer>> component,
        ToIntFunction<ItemStack> capacity, List<? extends Supplier<? extends ItemLike>> items) {
        CAPABILITIES.add(event -> event.registerItem(Capabilities.Energy.ITEM,
            (stack, access) -> new ItemAccessEnergyHandler(access, component.get(), capacity.applyAsInt(stack)),
            resolve(items)));
    }

    @Override
    public void exposeItemFluids(Supplier<? extends DataComponentType<SimpleFluidContent>> component,
        ToIntFunction<ItemStack> capacity, List<? extends Supplier<? extends ItemLike>> items) {
        CAPABILITIES.add(event -> event.registerItem(Capabilities.Fluid.ITEM,
            (stack, access) -> new ItemAccessFluidHandler(access, component.get(), capacity.applyAsInt(stack)),
            resolve(items)));
    }

    @Override
    public void exposeItemFluids(Supplier<? extends DataComponentType<SimpleFluidContent>> component,
        ToIntFunction<ItemStack> capacity, Predicate<Fluid> validFluid,
        List<? extends Supplier<? extends ItemLike>> items) {
        CAPABILITIES.add(event -> event.registerItem(Capabilities.Fluid.ITEM,
            (stack, access) -> new NeoForgeStrictItemFluidHandler(component.get(), access, capacity.applyAsInt(stack),
                validFluid),
            resolve(items)));
    }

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
