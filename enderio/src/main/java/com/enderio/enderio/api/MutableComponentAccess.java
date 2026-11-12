package com.enderio.enderio.api;

import org.jetbrains.annotations.ApiStatus;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Reads and writes data components of something that holds them, usually an {@link ItemStack}
 * ({@link #of(ItemStack)}). Loader-neutral replacement for NeoForge's {@code MutableDataComponentHolder}, which
 * NeoForge adds to {@code ItemStack} and which does not exist on other loaders.
 */
@ApiStatus.AvailableSince("8.3.0")
public interface MutableComponentAccess {

    @Nullable
    <T> T get(DataComponentType<? extends T> type);

    default <T> T getOrDefault(DataComponentType<? extends T> type, T defaultValue) {
        T value = get(type);
        return value != null ? value : defaultValue;
    }

    /**
     * Sets (or, with null, removes) a component.
     *
     * @return the previous value.
     */
    @Nullable
    <T> T set(DataComponentType<T> type, @Nullable T value);

    /**
     * @return access to the components of {@code stack} (writes go to the stack).
     */
    static MutableComponentAccess of(ItemStack stack) {
        return new MutableComponentAccess() {
            @Override
            public <T> @Nullable T get(DataComponentType<? extends T> type) {
                return stack.get(type);
            }

            @Override
            public <T> @Nullable T set(DataComponentType<T> type, @Nullable T value) {
                return stack.set(type, value);
            }
        };
    }
}
