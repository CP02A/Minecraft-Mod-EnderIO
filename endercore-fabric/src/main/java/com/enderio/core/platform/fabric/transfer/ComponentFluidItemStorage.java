package com.enderio.core.platform.fabric.transfer;

import com.enderio.core.shim.neoforged.neoforge.fluids.FluidStack;
import com.enderio.core.shim.neoforged.neoforge.fluids.SimpleFluidContent;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/**
 * A single fluid tank stored as a {@link SimpleFluidContent} data component on one item (what
 * {@code PlatformTransfer#exposeItemFluids} exposes; NeoForge: {@code ItemAccessFluidHandler}). Whole millibuckets
 * only. With a {@code validFluid} predicate, only matching fluids are accepted, and a valid fluid inserted into a
 * non-empty tank is converted to the held fluid (the behaviour of {@code StrictFluidHandlerItemStack}).
 * The component is removed when the tank is emptied.
 */
public final class ComponentFluidItemStorage implements SingleSlotStorage<FluidVariant> {
    private final ContainerItemContext context;
    private final DataComponentType<SimpleFluidContent> component;
    private final int capacity;
    @Nullable
    private final Predicate<Fluid> validFluid;

    public ComponentFluidItemStorage(ContainerItemContext context, DataComponentType<SimpleFluidContent> component,
        int capacity, @Nullable Predicate<Fluid> validFluid) {
        this.context = context;
        this.component = component;
        this.capacity = capacity;
        this.validFluid = validFluid;
    }

    @Override
    public long insert(FluidVariant resource, long maxAmount, TransactionContext transaction) {
        if (resource.isBlank() || context.getAmount() <= 0) {
            return 0;
        }

        FluidStack current = content().copy();
        FluidVariant target = resource;
        if (validFluid != null) {
            if (!validFluid.test(resource.getFluid())) {
                return 0;
            }

            if (!current.isEmpty()) {
                target = FabricTransferAdapters.variant(current);
            }
        } else if (!current.isEmpty() && !FabricTransferAdapters.variant(current).equals(resource)) {
            return 0;
        }

        int inserted = (int) Math.min(FabricTransferAdapters.toMillibuckets(maxAmount),
            Math.max(0, capacity - current.getAmount()));
        if (inserted <= 0) {
            return 0;
        }

        FluidStack updated = new FluidStack(target.getFluid(), current.getAmount() + inserted, target.getComponentsPatch());
        return exchange(updated, transaction) ? FabricTransferAdapters.toDroplets(inserted) : 0;
    }

    @Override
    public long extract(FluidVariant resource, long maxAmount, TransactionContext transaction) {
        FluidStack current = content().copy();
        if (resource.isBlank() || current.isEmpty() || !FabricTransferAdapters.variant(current).equals(resource)) {
            return 0;
        }

        int extracted = Math.min(FabricTransferAdapters.toMillibuckets(maxAmount), current.getAmount());
        if (extracted <= 0) {
            return 0;
        }

        return exchange(current.copyWithAmount(current.getAmount() - extracted), transaction)
            ? FabricTransferAdapters.toDroplets(extracted) : 0;
    }

    @Override
    public boolean isResourceBlank() {
        return content().isEmpty();
    }

    @Override
    public FluidVariant getResource() {
        return FabricTransferAdapters.variant(content().copy());
    }

    @Override
    public long getAmount() {
        return FabricTransferAdapters.toDroplets(content().getAmount());
    }

    @Override
    public long getCapacity() {
        return FabricTransferAdapters.toDroplets(capacity);
    }

    private SimpleFluidContent content() {
        if (context.getAmount() <= 0) {
            return SimpleFluidContent.EMPTY;
        }

        return context.getItemVariant().getComponents().getOrDefault(component, SimpleFluidContent.EMPTY);
    }

    private boolean exchange(FluidStack contents, TransactionContext transaction) {
        ItemStack stack = context.getItemVariant().toStack();
        if (contents.isEmpty()) {
            stack.remove(component);
        } else {
            stack.set(component, SimpleFluidContent.copyOf(contents));
        }

        return context.exchange(ItemVariant.of(stack), 1, transaction) == 1;
    }
}
