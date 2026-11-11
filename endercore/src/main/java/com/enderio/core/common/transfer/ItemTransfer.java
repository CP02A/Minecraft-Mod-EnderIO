package com.enderio.core.common.transfer;

import com.enderio.core.platform.Services;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Looks up the energy or fluid stored in an item stack through the loader's item transfer API
 * ({@link Services#TRANSFER}).
 */
public final class ItemTransfer {
    private ItemTransfer() {
    }

    /**
     * @return the stack's energy storage, operating directly on {@code stack}, or null if it has none.
     */
    @Nullable
    public static IEnergyStorage energy(ItemStack stack) {
        return Services.TRANSFER.findEnergy(stack);
    }

    /**
     * @return the stack's fluid handler, or null if it has none.
     * <p>
     * As with the old NeoForge handlers, changes are written to {@code stack} as long as the item stays the same.
     * If the item changes (e.g. bucket to water bucket), {@code stack} is left alone and
     * {@link IFluidHandlerItem#getContainer()} returns the new container.
     */
    @Nullable
    public static IFluidHandlerItem fluid(ItemStack stack) {
        return Services.TRANSFER.findFluids(stack);
    }

    /**
     * @return whether the stack exposes a fluid handler.
     */
    public static boolean hasFluidHandler(ItemStack stack) {
        return Services.TRANSFER.hasFluidHandler(stack);
    }
}
