package com.enderio.enderio.compat.laserio;

import com.direwolf20.laserio.common.items.cards.BaseCard;
import com.enderio.core.platform.BlockLookup;
import com.direwolf20.laserio.setup.Registration;
import com.enderio.enderio.api.EnderIOCapabilities;
import com.enderio.enderio.api.filter.FluidFilter;
import com.enderio.enderio.api.filter.ItemFilter;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class LaserIOCompat {
    public static final BlockLookup.Provider<ItemStack, @Nullable Void, ItemFilter> CARD_ITEM_FILTER_PROVIDER = (stack,
        v) -> new LaserItemFilter(BaseCard.getFilter(stack));

    public static final BlockLookup.Provider<ItemStack, @Nullable Void, ItemFilter> ITEM_FILTER_PROVIDER = (stack,
        v) -> new LaserItemFilter(stack);

    public static final BlockLookup.Provider<ItemStack, @Nullable Void, FluidFilter> CARD_FLUID_FILTER_PROVIDER = (stack,
        v) -> new LaserFluidFilter(BaseCard.getFilter(stack));

    public static final BlockLookup.Provider<ItemStack, @Nullable Void, FluidFilter> FLUID_FILTER_PROVIDER = (stack,
        v) -> new LaserFluidFilter(stack);

    /**
     * Registers the filter lookups. Call during mod construction (not compiled until LaserIO has a 26.3 build).
     */
    public static void init() {
        // Register cards
        EnderIOCapabilities.ITEM_FILTER.registerItems(CARD_ITEM_FILTER_PROVIDER, List.of(Registration.Card_Item));
        EnderIOCapabilities.FLUID_FILTER.registerItems(CARD_FLUID_FILTER_PROVIDER, List.of(Registration.Card_Fluid));

        // Register raw filters
        EnderIOCapabilities.ITEM_FILTER.registerItems(ITEM_FILTER_PROVIDER, List.of(Registration.Filter_Basic));
        EnderIOCapabilities.FLUID_FILTER.registerItems(FLUID_FILTER_PROVIDER, List.of(Registration.Filter_Basic));
    }
}
