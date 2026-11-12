package com.enderio.core.shim.neoforged.neoforge.fluids.crafting;

import com.enderio.core.shim.neoforged.neoforge.fluids.FluidStack;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.Stream;

/**
 * Fabric shim of NeoForge's {@code IntersectionFluidIngredient}: fluids matched by every child.
 */
public final class IntersectionFluidIngredient extends FluidIngredient {
    public static final MapCodec<IntersectionFluidIngredient> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            FluidIngredient.CODEC.listOf(1, Integer.MAX_VALUE).fieldOf("children")
                .forGetter(IntersectionFluidIngredient::children))
        .apply(instance, IntersectionFluidIngredient::new));

    static final FluidIngredientType<IntersectionFluidIngredient> TYPE = new FluidIngredientType<>(CODEC);

    private final List<FluidIngredient> children;

    public IntersectionFluidIngredient(List<FluidIngredient> children) {
        if (children.isEmpty()) {
            throw new IllegalArgumentException("Cannot create an IntersectionFluidIngredient with no children");
        }

        this.children = List.copyOf(children);
    }

    public static FluidIngredient of(FluidIngredient... ingredients) {
        return ingredients.length == 1 ? ingredients[0] : new IntersectionFluidIngredient(List.of(ingredients));
    }

    @Override
    public boolean test(FluidStack stack) {
        return children.stream().allMatch(child -> child.test(stack));
    }

    @Override
    protected Stream<Holder<Fluid>> generateFluids() {
        return children.getFirst().fluids().stream()
            .filter(fluid -> children.stream().allMatch(child -> child.test(new FluidStack(fluid, 1))));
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
        return this == obj || obj instanceof IntersectionFluidIngredient other && other.children.equals(children);
    }
}
