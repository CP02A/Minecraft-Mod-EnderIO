package com.enderio.enderio.shim.neoforged.neoforge.common;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * enderio-fabric compile stub for NeoForge's {@code MutableDataComponentHolder} (NeoForge injects it into
 * {@code ItemStack}; Fabric does not). Only the members the soul binding API uses; {@link #of(ItemStack)} adapts a
 * stack (see the {@code SoulCapabilityProviders} patch in the build script). Remove once the soul API uses an Ender
 * IO accessor interface.
 */
public interface MutableDataComponentHolder {
    <T> T getOrDefault(DataComponentType<? extends T> type, T defaultValue);

    @Nullable
    <T> T set(DataComponentType<T> type, @Nullable T value);

    static MutableDataComponentHolder of(ItemStack stack) {
        return new MutableDataComponentHolder() {
            @Override
            public <T> T getOrDefault(DataComponentType<? extends T> type, T defaultValue) {
                return stack.getOrDefault(type, defaultValue);
            }

            @Override
            public <T> @Nullable T set(DataComponentType<T> type, @Nullable T value) {
                return stack.set(type, value);
            }
        };
    }
}
