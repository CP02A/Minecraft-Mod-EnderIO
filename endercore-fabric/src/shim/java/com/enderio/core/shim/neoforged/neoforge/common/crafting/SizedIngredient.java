package com.enderio.core.shim.neoforged.neoforge.common.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;

import java.util.Objects;
import java.util.Optional;

/**
 * Fabric shim of NeoForge's {@code SizedIngredient}: an {@link Ingredient} with a count. Written for Ender IO against
 * the public NeoForge API shape; {@link #NESTED_CODEC} uses NeoForge's field names ({@code ingredient},
 * {@code count}) so recipe JSON is shared between loaders.
 */
public final class SizedIngredient {
    public static final Codec<SizedIngredient> NESTED_CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Ingredient.CODEC.fieldOf("ingredient").forGetter(SizedIngredient::ingredient),
        // Optional when reading, always written (NeoForge's optionalFieldAlwaysWrite).
        ExtraCodecs.POSITIVE_INT.optionalFieldOf("count").xmap(count -> count.orElse(1), Optional::of)
            .forGetter(SizedIngredient::count)
    ).apply(instance, SizedIngredient::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, SizedIngredient> STREAM_CODEC = StreamCodec.composite(
        Ingredient.CONTENTS_STREAM_CODEC, SizedIngredient::ingredient,
        ByteBufCodecs.VAR_INT, SizedIngredient::count,
        SizedIngredient::new);

    private final Ingredient ingredient;
    private final int count;

    public static SizedIngredient of(ItemLike item, int count) {
        return new SizedIngredient(Ingredient.of(item), count);
    }

    public SizedIngredient(Ingredient ingredient, int count) {
        if (count <= 0) {
            throw new IllegalArgumentException("Size must be positive");
        }

        this.ingredient = Objects.requireNonNull(ingredient);
        this.count = count;
    }

    public Ingredient ingredient() {
        return ingredient;
    }

    public int count() {
        return count;
    }

    /**
     * @return whether the stack matches the ingredient and has at least {@link #count()} items.
     */
    public boolean test(ItemStack stack) {
        return ingredient.test(stack) && stack.getCount() >= count;
    }

    @Override
    public boolean equals(Object obj) {
        return this == obj || obj instanceof SizedIngredient other && count == other.count
            && ingredient.equals(other.ingredient);
    }

    @Override
    public int hashCode() {
        return Objects.hash(ingredient, count);
    }

    @Override
    public String toString() {
        return count + "x " + ingredient;
    }
}
