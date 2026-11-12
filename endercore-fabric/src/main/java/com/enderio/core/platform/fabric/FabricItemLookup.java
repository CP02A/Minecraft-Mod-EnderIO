package com.enderio.core.platform.fabric;

import com.enderio.core.platform.BlockLookup;
import com.enderio.core.platform.ItemLookup;
import net.fabricmc.fabric.api.lookup.v1.item.ItemApiLookup;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

/**
 * An {@link ItemLookup} backed by a Fabric {@link ItemApiLookup}.
 */
public final class FabricItemLookup<T, C> implements ItemLookup<T, C> {
    private final ItemApiLookup<T, C> lookup;

    public FabricItemLookup(ItemApiLookup<T, C> lookup) {
        this.lookup = lookup;
    }

    public ItemApiLookup<T, C> lookup() {
        return lookup;
    }

    @Override
    public Identifier id() {
        return lookup.getId();
    }

    @Override
    public Class<T> type() {
        return lookup.apiClass();
    }

    @Override
    public @Nullable T find(ItemStack stack, C context) {
        return stack.isEmpty() ? null : lookup.find(stack, context);
    }

    @Override
    public void registerItems(BlockLookup.Provider<ItemStack, C, T> provider,
        List<? extends Supplier<? extends ItemLike>> items) {
        FabricRegistration.whenRegistered(items, () -> lookup.registerForItems(provider::get,
            items.stream().map(Supplier::get).toArray(ItemLike[]::new)));
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof FabricItemLookup<?, ?> other && other.lookup == lookup;
    }

    @Override
    public int hashCode() {
        return lookup.hashCode();
    }

    @Override
    public String toString() {
        return "FabricItemLookup[" + lookup.getId() + "]";
    }
}
