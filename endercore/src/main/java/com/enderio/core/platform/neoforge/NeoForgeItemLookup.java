package com.enderio.core.platform.neoforge;

import com.enderio.core.platform.BlockLookup;
import com.enderio.core.platform.ItemLookup;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.capabilities.ItemCapability;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

/**
 * An {@link ItemLookup} backed by an {@link ItemCapability}.
 */
public final class NeoForgeItemLookup<T, C> implements ItemLookup<T, C> {
    private final ItemCapability<T, C> capability;

    public NeoForgeItemLookup(ItemCapability<T, C> capability) {
        this.capability = capability;
    }

    /**
     * @return the NeoForge capability behind this lookup, for NeoForge-only code.
     */
    public ItemCapability<T, C> capability() {
        return capability;
    }

    @Override
    public Identifier id() {
        return capability.name();
    }

    @Override
    public Class<T> type() {
        return capability.typeClass();
    }

    @Override
    public @Nullable T find(ItemStack stack, C context) {
        return stack.getCapability(capability, context);
    }

    @Override
    public void registerItems(BlockLookup.Provider<ItemStack, C, T> provider,
        List<? extends Supplier<? extends ItemLike>> items) {
        NeoForgePlatformTransfer.CAPABILITIES.add(event -> event.registerItem(capability, provider::get,
            NeoForgePlatformTransfer.resolve(items)));
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof NeoForgeItemLookup<?, ?> other && other.capability == capability;
    }

    @Override
    public int hashCode() {
        return capability.hashCode();
    }

    @Override
    public String toString() {
        return "NeoForgeItemLookup[" + capability.name() + "]";
    }
}
