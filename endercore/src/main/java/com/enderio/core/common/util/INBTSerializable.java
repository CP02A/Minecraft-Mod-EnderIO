package com.enderio.core.common.util;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.Tag;

/**
 * An object that can be written to and read from NBT.
 * <p>
 * NeoForge removed its interface of the same name in favour of {@code ValueIOSerializable}. Ender IO keeps this one so
 * existing save formats stay compatible.
 */
public interface INBTSerializable<T extends Tag> {
    T serializeNBT(HolderLookup.Provider provider);

    void deserializeNBT(HolderLookup.Provider provider, T nbt);
}
