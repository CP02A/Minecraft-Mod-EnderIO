package com.enderio.core.platform.fabric.transfer;

import com.enderio.core.common.transfer.IEnergyStorage;
import com.enderio.core.common.transfer.IFluidHandler;
import com.enderio.core.common.transfer.IFluidHandlerItem;
import com.enderio.core.shim.neoforged.neoforge.fluids.FluidStack;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.base.SingleStackStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import team.reborn.energy.api.EnergyStorage;

import java.util.List;

/**
 * Energy and fluids stored in item stacks, through Team Reborn Energy's {@link EnergyStorage#ITEM} and the Transfer
 * API's {@link FluidStorage#ITEM}. The Fabric counterpart of {@code NeoForgeItemTransfer}.
 * <p>
 * The item context is a single slot over a copy of the stack. As with the NeoForge handlers, changes are written
 * through to the original stack as long as the item stays the same; if it changes (bucket to water bucket), the
 * original is left alone and {@link IFluidHandlerItem#getContainer()} returns the new container.
 */
public final class FabricItemTransfer {
    private FabricItemTransfer() {
    }

    @Nullable
    public static IEnergyStorage energy(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }

        EnergyStorage storage = ContainerItemContext.ofSingleSlot(new StackSlot(stack)).find(EnergyStorage.ITEM);
        return storage != null ? FabricTransferAdapters.fromEnergyStorage(storage) : null;
    }

    @Nullable
    public static IFluidHandlerItem fluid(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }

        StackSlot slot = new StackSlot(stack);
        Storage<FluidVariant> storage = ContainerItemContext.ofSingleSlot(slot).find(FluidStorage.ITEM);
        return storage != null ? new FluidHandlerItem(FabricTransferAdapters.fromFluidStorage(storage), slot) : null;
    }

    public static boolean hasFluidHandler(ItemStack stack) {
        return !stack.isEmpty() && ContainerItemContext.withConstant(stack.copy()).find(FluidStorage.ITEM) != null;
    }

    private record FluidHandlerItem(IFluidHandler delegate, StackSlot slot) implements IFluidHandlerItem {
        @Override
        public ItemStack getContainer() {
            return slot.container;
        }

        @Override
        public int getTanks() {
            return delegate.getTanks();
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return delegate.getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            return delegate.getTankCapacity(tank);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return delegate.isFluidValid(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return delegate.fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return delegate.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return delegate.drain(maxDrain, action);
        }
    }

    /**
     * A single slot over a copy of a stack, writing changes through to the original while the item is unchanged.
     * Transaction support comes from {@link SingleStackStorage} (snapshots of the container).
     */
    static final class StackSlot extends SingleStackStorage {
        private final ItemStack original;
        private ItemStack container;

        StackSlot(ItemStack original) {
            this.original = original;
            this.container = original.copy();
        }

        @Override
        protected ItemStack getStack() {
            return container;
        }

        @Override
        protected void setStack(ItemStack stack) {
            container = stack;
            if (!stack.isEmpty() && stack.is(original.getItem())) {
                writeThrough(stack, original);
            }
        }

        /**
         * Make {@code target} hold the same count and components as {@code source}, which is the same item.
         */
        private static void writeThrough(ItemStack source, ItemStack target) {
            target.setCount(source.getCount());
            DataComponentMap sourceComponents = source.getComponents();
            for (DataComponentType<?> type : List.copyOf(target.getComponents().keySet())) {
                if (!sourceComponents.has(type)) {
                    target.remove(type);
                }
            }

            // Values equal to the item's defaults end up unpatched again.
            target.applyComponents(sourceComponents);
        }
    }
}
