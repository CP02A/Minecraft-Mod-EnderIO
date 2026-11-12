package com.enderio.core.shim.neoforged.neoforge.fluids.crafting;

import com.enderio.core.shim.neoforged.neoforge.fluids.FluidStack;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;

/**
 * Fabric shim of NeoForge's {@code SizedFluidIngredient}: a {@link FluidIngredient} with an amount in millibuckets.
 * <p>
 * Same JSON as NeoForge: {@code {"ingredient": <fluid ingredient>, "amount": <positive int>}}; {@code amount} defaults
 * to 1000 when reading and is always written.
 */
public final class SizedFluidIngredient {
    private static final int BUCKET_VOLUME = 1000;

    /** NeoForge's {@code NeoForgeExtraCodecs.optionalFieldAlwaysWrite}: optional when reading, always written. */
    private static final MapCodec<Integer> AMOUNT = ExtraCodecs.POSITIVE_INT.optionalFieldOf("amount")
        .xmap(amount -> amount.orElse(BUCKET_VOLUME), Optional::of);

    public static final Codec<SizedFluidIngredient> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            FluidIngredient.CODEC.fieldOf("ingredient").forGetter(SizedFluidIngredient::ingredient),
            AMOUNT.forGetter(SizedFluidIngredient::amount))
        .apply(instance, SizedFluidIngredient::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, SizedFluidIngredient> STREAM_CODEC = StreamCodec.composite(
        FluidIngredient.STREAM_CODEC, SizedFluidIngredient::ingredient,
        ByteBufCodecs.VAR_INT, SizedFluidIngredient::amount,
        SizedFluidIngredient::new);

    public static SizedFluidIngredient of(Fluid fluid, int amount) {
        return new SizedFluidIngredient(FluidIngredient.of(fluid), amount);
    }

    private final FluidIngredient ingredient;
    private final int amount;

    public SizedFluidIngredient(FluidIngredient ingredient, int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Size must be positive");
        }

        this.ingredient = ingredient;
        this.amount = amount;
    }

    public FluidIngredient ingredient() {
        return ingredient;
    }

    public int amount() {
        return amount;
    }

    public boolean test(FluidStack stack) {
        return ingredient.test(stack) && stack.getAmount() >= amount;
    }

    @Override
    public boolean equals(@Nullable Object o) {
        return this == o || o instanceof SizedFluidIngredient other && amount == other.amount
            && ingredient.equals(other.ingredient);
    }

    @Override
    public int hashCode() {
        return Objects.hash(ingredient, amount);
    }

    @Override
    public String toString() {
        return amount + "x " + ingredient;
    }
}
