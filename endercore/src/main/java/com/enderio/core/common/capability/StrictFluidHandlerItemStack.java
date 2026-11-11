package com.enderio.core.common.capability;

import com.enderio.core.platform.neoforge.transfer.NeoForgeStrictItemFluidHandler;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.transfer.access.ItemAccess;

import java.util.function.Predicate;

/**
 * Fluid handler for items which only accept specific fluids.
 * <p>
 * When the item already holds a fluid, any valid fluid inserted is converted to the held fluid.
 *
 * @deprecated NeoForge capability provider type kept for code that registers item capabilities directly. Use
 *             {@link com.enderio.core.platform.PlatformTransfer#exposeItemFluids(java.util.function.Supplier,
 *             java.util.function.ToIntFunction, Predicate, java.util.List)} instead. The implementation lives in
 *             {@link NeoForgeStrictItemFluidHandler}. {@link #setFluid} is loader-independent and stays.
 */
@Deprecated
public class StrictFluidHandlerItemStack extends NeoForgeStrictItemFluidHandler {

    public StrictFluidHandlerItemStack(DataComponentType<SimpleFluidContent> componentType, ItemAccess itemAccess,
        int capacity, Fluid validFluid) {
        super(componentType, itemAccess, capacity, validFluid);
    }

    public StrictFluidHandlerItemStack(DataComponentType<SimpleFluidContent> componentType, ItemAccess itemAccess,
        int capacity, TagKey<Fluid> validFluid) {
        super(componentType, itemAccess, capacity, validFluid);
    }

    public StrictFluidHandlerItemStack(DataComponentType<SimpleFluidContent> componentType, ItemAccess itemAccess,
        int capacity, Predicate<Fluid> isFluidValid) {
        super(componentType, itemAccess, capacity, isFluidValid);
    }

    /**
     * Directly set the fluid held by a stack, e.g. to create pre-filled items for the creative tab.
     */
    public static void setFluid(ItemStack stack, DataComponentType<SimpleFluidContent> componentType, FluidStack fluid) {
        stack.set(componentType, SimpleFluidContent.copyOf(fluid));
    }
}
