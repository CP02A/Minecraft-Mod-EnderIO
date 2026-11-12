package com.enderio.core.shim.neoforged.neoforge.fluids.crafting;

import com.enderio.core.shim.neoforged.neoforge.fluids.FluidStack;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.Stream;

/**
 * Fabric shim of NeoForge's {@code CompoundFluidIngredient}: matches if any child matches. JSON: {@code children}
 * (NeoForge also reads the old name {@code ingredients}).
 */
public final class CompoundFluidIngredient extends FluidIngredient {
    private static final Codec<List<FluidIngredient>> CHILDREN = Codec.lazyInitialized(
        () -> FluidIngredient.CODEC.listOf(1, Integer.MAX_VALUE));

    public static final MapCodec<CompoundFluidIngredient> CODEC = Codec.mapEither(CHILDREN.fieldOf("children"),
            CHILDREN.fieldOf("ingredients"))
        .xmap(either -> new CompoundFluidIngredient(either.map(list -> list, list -> list)),
            ingredient -> Either.left(ingredient.children()));

    static final FluidIngredientType<CompoundFluidIngredient> TYPE = new FluidIngredientType<>(CODEC);

    private final List<FluidIngredient> children;

    public CompoundFluidIngredient(List<? extends FluidIngredient> children) {
        if (children.isEmpty()) {
            throw new IllegalArgumentException("Compound fluid ingredient must have at least one child");
        }

        this.children = List.copyOf(children);
    }

    public static FluidIngredient of(FluidIngredient... children) {
        return of(List.of(children));
    }

    public static FluidIngredient of(List<FluidIngredient> children) {
        return children.size() == 1 ? children.getFirst() : new CompoundFluidIngredient(children);
    }

    @Override
    protected Stream<Holder<Fluid>> generateFluids() {
        return children.stream().flatMap(child -> child.fluids().stream()).distinct();
    }

    @Override
    public boolean test(FluidStack stack) {
        return children.stream().anyMatch(child -> child.test(stack));
    }

    @Override
    public boolean isSimple() {
        return children.stream().allMatch(FluidIngredient::isSimple);
    }

    @Override
    public FluidIngredientType<?> getType() {
        return TYPE;
    }

    public List<FluidIngredient> children() {
        return children;
    }

    @Override
    public int hashCode() {
        return children.hashCode();
    }

    @Override
    public boolean equals(@Nullable Object obj) {
        return this == obj || obj instanceof CompoundFluidIngredient other && other.children.equals(children);
    }
}
