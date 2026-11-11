package com.enderio.core.platform.neoforge;

import com.enderio.core.common.transfer.IEnergyStorage;
import com.enderio.core.common.transfer.IFluidHandler;
import com.enderio.core.common.transfer.IFluidHandlerItem;
import com.enderio.core.common.transfer.IItemHandler;
import com.enderio.core.common.transfer.ItemTransfer;
import com.enderio.core.common.transfer.StateSnapshotter;
import com.enderio.core.common.transfer.TransferAdapters;
import com.enderio.core.common.transfer.TransferCapabilities;
import com.enderio.core.platform.Exposed;
import com.enderio.core.platform.PendingRegistrations;
import com.enderio.core.platform.PlatformTransfer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.transfer.energy.ItemAccessEnergyHandler;
import net.neoforged.neoforge.transfer.fluid.ItemAccessFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * Lookups delegate to {@link TransferCapabilities} and {@link ItemTransfer}; exposures are queued and registered in
 * {@link RegisterCapabilitiesEvent} (see {@link NeoForgeModBusHooks}) through {@link TransferAdapters}.
 */
public final class NeoForgePlatformTransfer implements PlatformTransfer {
    static final PendingRegistrations<Consumer<RegisterCapabilitiesEvent>> CAPABILITIES =
        new PendingRegistrations<>("transfer capabilities");

    @Override
    public @Nullable IItemHandler findItems(Level level, BlockPos pos, @Nullable Direction side) {
        return TransferCapabilities.items(level, pos, side);
    }

    @Override
    public @Nullable IFluidHandler findFluids(Level level, BlockPos pos, @Nullable Direction side) {
        return TransferCapabilities.fluids(level, pos, side);
    }

    @Override
    public @Nullable IEnergyStorage findEnergy(Level level, BlockPos pos, @Nullable Direction side) {
        return TransferCapabilities.energy(level, pos, side);
    }

    @Override
    public @Nullable IEnergyStorage findEnergy(ItemStack stack) {
        return ItemTransfer.energy(stack);
    }

    @Override
    public @Nullable IFluidHandlerItem findFluids(ItemStack stack) {
        return ItemTransfer.fluid(stack);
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
                ? TransferAdapters.exposeItems(exposed.view(), exposed.backing())
                : TransferAdapters.exposeItems(exposed.view(), exposed.state());
        }));
    }

    @Override
    public <BE extends BlockEntity> void exposeFluids(Supplier<? extends BlockEntityType<BE>> type,
        SidedExposure<? super BE, IFluidHandler> provider) {
        CAPABILITIES.add(event -> event.registerBlockEntity(Capabilities.Fluid.BLOCK, type.get(), (be, side) -> {
            Exposed<IFluidHandler> exposed = provider.get(be, side);
            return exposed != null ? TransferAdapters.exposeFluids(exposed.view(), requireState(exposed)) : null;
        }));
    }

    @Override
    public <BE extends BlockEntity> void exposeEnergy(Supplier<? extends BlockEntityType<BE>> type,
        SidedExposure<? super BE, IEnergyStorage> provider) {
        CAPABILITIES.add(event -> event.registerBlockEntity(Capabilities.Energy.BLOCK, type.get(), (be, side) -> {
            Exposed<IEnergyStorage> exposed = provider.get(be, side);
            return exposed != null ? TransferAdapters.exposeEnergy(exposed.view(), requireState(exposed)) : null;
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

    private static ItemLike[] resolve(List<? extends Supplier<? extends ItemLike>> items) {
        return items.stream().map(Supplier::get).toArray(ItemLike[]::new);
    }

    private static StateSnapshotter<?> requireState(Exposed<?> exposed) {
        if (exposed.state() == null) {
            throw new IllegalArgumentException("Fluid and energy exposures need a StateSnapshotter, not an inventory");
        }

        return exposed.state();
    }
}
