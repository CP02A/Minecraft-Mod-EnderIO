package com.enderio.core.shim.neoforged.neoforge.fluids.crafting;

import com.enderio.core.shim.neoforged.neoforge.fluids.FluidStack;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Fabric shim of NeoForge's {@code FluidIngredient}. Written for Ender IO against the public NeoForge API shape.
 * <p>
 * {@link #CODEC} reads and writes NeoForge's JSON: a fluid id, a {@code #tag} or a list (simple ingredient), or an
 * object with {@code "neoforge:ingredient_type"} for the custom kinds in {@link FluidIngredientType}. Recipes generated
 * on NeoForge therefore load on Fabric unchanged. No recipe-viewer {@code display()} yet (JEI on Fabric, phase 9).
 */
public abstract class FluidIngredient implements Predicate<FluidStack> {
    public static final Codec<FluidIngredient> CODEC = Codec.xor(
            FluidIngredientType.CODEC.<FluidIngredient>dispatch("neoforge:ingredient_type", FluidIngredient::getType,
                FluidIngredientType::codec),
            // Lazy: SimpleFluidIngredient.CODEC is initialized after this class.
            Codec.lazyInitialized(() -> SimpleFluidIngredient.CODEC))
        .xmap(either -> either.map(i -> i, i -> i), ingredient -> ingredient instanceof SimpleFluidIngredient simple
            ? Either.right(simple)
            : Either.left(ingredient));

    public static final StreamCodec<RegistryFriendlyByteBuf, FluidIngredient> STREAM_CODEC = FluidIngredientType.STREAM_CODEC
        .dispatch(FluidIngredient::getType, FluidIngredientType::streamCodec);

    public static final StreamCodec<RegistryFriendlyByteBuf, Optional<FluidIngredient>> OPTIONAL_STREAM_CODEC =
        ByteBufCodecs.optional(STREAM_CODEC);

    private @Nullable List<Holder<Fluid>> fluids;

    public final List<Holder<Fluid>> fluids() {
        if (fluids == null) {
            fluids = generateFluids().toList();
        }

        return fluids;
    }

    @Override
    public abstract boolean test(FluidStack fluidStack);

    protected abstract Stream<Holder<Fluid>> generateFluids();

    public abstract boolean isSimple();

    public abstract FluidIngredientType<?> getType();

    @Override
    public abstract int hashCode();

    @Override
    public abstract boolean equals(@Nullable Object obj);

    public static FluidIngredient of(FluidStack... fluids) {
        return of(Arrays.stream(fluids).map(FluidStack::getFluid));
    }

    public static FluidIngredient of(Fluid... fluids) {
        return of(Arrays.stream(fluids));
    }

    public static FluidIngredient of(Stream<Fluid> fluids) {
        return of(HolderSet.direct(fluids.map(Fluid::builtInRegistryHolder).toList()));
    }

    public static FluidIngredient of(HolderSet<Fluid> fluids) {
        return new SimpleFluidIngredient(fluids);
    }
}
