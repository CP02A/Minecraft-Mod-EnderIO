package com.enderio.core.common.util;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * NBT read/write for item and fluid stacks, replacing the removed {@code save}/{@code parse} stack methods.
 * The format matches what those methods produced.
 */
public final class StackNBT {
    private StackNBT() {
    }

    public static Tag save(HolderLookup.Provider registries, ItemStack stack) {
        return ItemStack.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), stack).getOrThrow();
    }

    /**
     * Save a stack, merging it into an existing tag (the old {@code ItemStack#save(Provider, Tag)}).
     */
    public static Tag save(HolderLookup.Provider registries, ItemStack stack, Tag prefix) {
        Tag saved = save(registries, stack);
        if (prefix instanceof CompoundTag prefixTag && saved instanceof CompoundTag savedTag) {
            return prefixTag.merge(savedTag);
        }

        return saved;
    }

    public static Tag saveOptional(HolderLookup.Provider registries, ItemStack stack) {
        return stack.isEmpty() ? new CompoundTag() : save(registries, stack);
    }

    public static Optional<ItemStack> parseItem(HolderLookup.Provider registries, @Nullable Tag tag) {
        if (tag == null) {
            return Optional.empty();
        }

        return ItemStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag).result();
    }

    public static ItemStack parseItemOptional(HolderLookup.Provider registries, @Nullable Tag tag) {
        if (tag == null || tag instanceof CompoundTag compound && compound.isEmpty()) {
            return ItemStack.EMPTY;
        }

        return parseItem(registries, tag).orElse(ItemStack.EMPTY);
    }

    public static Tag save(HolderLookup.Provider registries, FluidStack stack) {
        return FluidStack.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), stack).getOrThrow();
    }

    public static Tag saveOptional(HolderLookup.Provider registries, FluidStack stack) {
        return stack.isEmpty() ? new CompoundTag() : save(registries, stack);
    }

    public static Optional<FluidStack> parseFluid(HolderLookup.Provider registries, @Nullable Tag tag) {
        if (tag == null) {
            return Optional.empty();
        }

        return FluidStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag).result();
    }

    public static FluidStack parseFluidOptional(HolderLookup.Provider registries, @Nullable Tag tag) {
        if (tag == null || tag instanceof CompoundTag compound && compound.isEmpty()) {
            return FluidStack.EMPTY;
        }

        return parseFluid(registries, tag).orElse(FluidStack.EMPTY);
    }
}
