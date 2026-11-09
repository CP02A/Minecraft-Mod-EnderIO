package com.enderio.core.common.capability;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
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
 */
public class StrictFluidHandlerItemStack extends ItemAccessFluidHandler {

    private final Predicate<Fluid> fluidPredicate;

    public StrictFluidHandlerItemStack(DataComponentType<SimpleFluidContent> componentType, ItemAccess itemAccess,
        int capacity, Fluid validFluid) {
        this(componentType, itemAccess, capacity, fluid -> fluid == validFluid);
    }

    public StrictFluidHandlerItemStack(DataComponentType<SimpleFluidContent> componentType, ItemAccess itemAccess,
        int capacity, TagKey<Fluid> validFluid) {
        this(componentType, itemAccess, capacity, fluid -> fluid.is(validFluid));
    }

    public StrictFluidHandlerItemStack(DataComponentType<SimpleFluidContent> componentType, ItemAccess itemAccess,
        int capacity, Predicate<Fluid> isFluidValid) {
        super(itemAccess, componentType, capacity);
        this.fluidPredicate = isFluidValid;
    }

    /**
     * Directly set the fluid held by a stack, e.g. to create pre-filled items for the creative tab.
     */
    public static void setFluid(ItemStack stack, DataComponentType<SimpleFluidContent> componentType, FluidStack fluid) {
        stack.set(componentType, SimpleFluidContent.copyOf(fluid));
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
