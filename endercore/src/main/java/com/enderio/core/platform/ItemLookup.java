package com.enderio.core.platform;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

/**
 * A loader lookup for one of Ender IO's own API types on item stacks (filters, capacitors, soul bindables, ...),
 * created with {@link PlatformLookups}.
 * <p>
 * NeoForge: an {@code ItemCapability} with the same id, type and context. Fabric: an {@code ItemApiLookup}.
 */
public interface ItemLookup<T, C> {
    Identifier id();

    Class<T> type();

    /**
     * @return the API object for {@code stack}, or null if the stack is empty or has none.
     */
    @Nullable
    T find(ItemStack stack, C context);

    /**
     * Exposes the API on the given items. Register during mod construction.
     */
    void registerItems(BlockLookup.Provider<ItemStack, C, T> provider, List<? extends Supplier<? extends ItemLike>> items);
}
