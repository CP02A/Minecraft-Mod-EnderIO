package com.enderio.core.shim.neoforged.neoforge.fluids.crafting;

import com.enderio.core.shim.neoforged.neoforge.fluids.FluidStack;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.codec.HolderSetCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;

import java.util.stream.Stream;

/**
 * Fabric shim of NeoForge's {@code SimpleFluidIngredient}: a non-empty set of fluids (ids, a list or a {@code #tag}),
 * never containing {@code minecraft:empty}. Same JSON as NeoForge.
 */
public class SimpleFluidIngredient extends FluidIngredient {
    private static final Codec<Holder<Fluid>> FLUID_HOLDER_CODEC = BuiltInRegistries.FLUID.holderByNameCodec()
        .validate(fluid -> fluid.is(Fluids.EMPTY.builtInRegistryHolder())
            ? DataResult.error(() -> "Fluid must not be minecraft:empty")
            : DataResult.success(fluid));

    private static final Codec<HolderSet<Fluid>> HOLDER_SET_NO_EMPTY_FLUID = HolderSetCodec.create(Registries.FLUID,
        FLUID_HOLDER_CODEC, false);

    static final Codec<SimpleFluidIngredient> CODEC = ExtraCodecs.nonEmptyHolderSet(HOLDER_SET_NO_EMPTY_FLUID)
        .xmap(SimpleFluidIngredient::new, SimpleFluidIngredient::fluidSet);

    static final StreamCodec<RegistryFriendlyByteBuf, SimpleFluidIngredient> CONTENTS_STREAM_CODEC =
        ByteBufCodecs.holderSet(Registries.FLUID).map(SimpleFluidIngredient::new, SimpleFluidIngredient::fluidSet);

    /** Simple ingredients only have the plain JSON forms; NeoForge's map codec refuses them the same way. */
    static final FluidIngredientType<SimpleFluidIngredient> TYPE = new FluidIngredientType<>(new MapCodec<>() {
        @Override
        public <T> Stream<T> keys(DynamicOps<T> ops) {
            return Stream.empty();
        }

        @Override
        public <T> DataResult<SimpleFluidIngredient> decode(DynamicOps<T> ops, MapLike<T> input) {
            return DataResult.error(() -> "Simple fluid ingredients cannot be decoded using map syntax!");
        }

        @Override
        public <T> RecordBuilder<T> encode(SimpleFluidIngredient input, DynamicOps<T> ops, RecordBuilder<T> prefix) {
            return prefix.withErrorsFrom(DataResult.error(() -> "Simple fluid ingredients cannot be encoded using map syntax!"));
        }
    }, CONTENTS_STREAM_CODEC);

    private final HolderSet<Fluid> values;

    public SimpleFluidIngredient(HolderSet<Fluid> values) {
        // Direct sets only (NeoForge: isImmediatelyResolvable); tags resolve later.
        values.unwrap().ifRight(list -> {
            if (list.isEmpty()) {
                throw new UnsupportedOperationException("Fluid ingredients can't be empty!");
            } else if (list.contains(Fluids.EMPTY.builtInRegistryHolder())) {
                throw new UnsupportedOperationException("Fluid ingredients can't contain the empty fluid");
            }
        });

        this.values = values;
    }

    @Override
    public boolean test(FluidStack fluidStack) {
        return values.contains(fluidStack.typeHolder());
    }

    @Override
    protected Stream<Holder<Fluid>> generateFluids() {
        return values.stream();
    }

    @Override
    public boolean isSimple() {
        return true;
    }

    @Override
    public FluidIngredientType<?> getType() {
        return TYPE;
    }

    public HolderSet<Fluid> fluidSet() {
        return values;
    }

    @Override
    public int hashCode() {
        return values.hashCode();
    }

    @Override
    public boolean equals(@Nullable Object obj) {
        return this == obj || obj instanceof SimpleFluidIngredient other && other.values.equals(values);
    }

    @Override
    public String toString() {
        return "SimpleFluidIngredient[" + values + "]";
    }
}
