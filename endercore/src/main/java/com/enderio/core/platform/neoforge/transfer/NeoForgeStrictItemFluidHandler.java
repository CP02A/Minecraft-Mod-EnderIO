package com.enderio.core.platform.neoforge.transfer;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.ItemAccessFluidHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.function.Predicate;

/**
 * Fluid handler for items which only accept specific fluids.
 * <p>
 * When the item already holds a fluid, any valid fluid inserted is converted to the held fluid.
 * Shared code exposes it with {@link com.enderio.core.platform.PlatformTransfer#exposeItemFluids(java.util.function.Supplier,
 * java.util.function.ToIntFunction, Predicate, java.util.List)}.
 */
public class NeoForgeStrictItemFluidHandler extends ItemAccessFluidHandler {

    private final Predicate<Fluid> fluidPredicate;

    public NeoForgeStrictItemFluidHandler(DataComponentType<SimpleFluidContent> componentType, ItemAccess itemAccess,
        int capacity, Fluid validFluid) {
        this(componentType, itemAccess, capacity, fluid -> fluid == validFluid);
    }

    public NeoForgeStrictItemFluidHandler(DataComponentType<SimpleFluidContent> componentType, ItemAccess itemAccess,
        int capacity, TagKey<Fluid> validFluid) {
        this(componentType, itemAccess, capacity, fluid -> fluid.is(validFluid));
    }

    public NeoForgeStrictItemFluidHandler(DataComponentType<SimpleFluidContent> componentType, ItemAccess itemAccess,
        int capacity, Predicate<Fluid> isFluidValid) {
        super(itemAccess, componentType, capacity);
        this.fluidPredicate = isFluidValid;
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        return fluidPredicate.test(resource.getFluid()) && super.isValid(index, resource);
    }

    @Override
    public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
        FluidResource current = getResource(index);
        if (!current.isEmpty() && !resource.isEmpty() && fluidPredicate.test(resource.getFluid())) {
            resource = current;
        }

        return super.insert(index, resource, amount, transaction);
    }
}
