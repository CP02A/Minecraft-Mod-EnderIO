package com.enderio.core.shim.neoforged.neoforge.fluids.crafting;

import com.enderio.core.shim.neoforged.neoforge.fluids.FluidStack;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * Fabric shim of NeoForge's {@code DifferenceFluidIngredient}: fluids in {@code base} but not in {@code subtracted}.
 */
public final class DifferenceFluidIngredient extends FluidIngredient {
    public static final MapCodec<DifferenceFluidIngredient> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            FluidIngredient.CODEC.fieldOf("base").forGetter(DifferenceFluidIngredient::base),
            FluidIngredient.CODEC.fieldOf("subtracted").forGetter(DifferenceFluidIngredient::subtracted))
        .apply(instance, DifferenceFluidIngredient::new));

    static final FluidIngredientType<DifferenceFluidIngredient> TYPE = new FluidIngredientType<>(CODEC);

    private final FluidIngredient base;
    private final FluidIngredient subtracted;

    public DifferenceFluidIngredient(FluidIngredient base, FluidIngredient subtracted) {
        this.base = base;
        this.subtracted = subtracted;
    }

    public static FluidIngredient of(FluidIngredient base, FluidIngredient subtracted) {
        return new DifferenceFluidIngredient(base, subtracted);
    }

    @Override
    protected Stream<Holder<Fluid>> generateFluids() {
        return base.fluids().stream().filter(fluid -> !subtracted.test(new FluidStack(fluid, 1)));
    }

    @Override
    public boolean test(FluidStack stack) {
        return base.test(stack) && !subtracted.test(stack);
    }

    @Override
    public boolean isSimple() {
        return base.isSimple() && subtracted.isSimple();
    }

    @Override
    public FluidIngredientType<?> getType() {
        return TYPE;
    }

    public FluidIngredient base() {
        return base;
    }

    public FluidIngredient subtracted() {
        return subtracted;
    }

    @Override
    public int hashCode() {
        return Objects.hash(base, subtracted);
    }

    @Override
    public boolean equals(@Nullable Object obj) {
        return this == obj || obj instanceof DifferenceFluidIngredient other && other.base.equals(base)
            && other.subtracted.equals(subtracted);
    }
}
