package com.enderio.core.shim.neoforged.neoforge.fluids;

import com.enderio.core.common.capability.EnderFluidUtil;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * Fabric shim of NeoForge's {@code FluidStackTemplate}: an immutable, non-empty fluid, amount and component patch,
 * used as a recipe output because recipes are decoded before components are bound. Written for Ender IO against the
 * public NeoForge API shape (isolation rule 1); the codecs read and write the same JSON as NeoForge
 * ({@code id}, {@code amount}, optional {@code components}, or a bare fluid id meaning one bucket).
 */
public record FluidStackTemplate(Holder<Fluid> fluid, int amount, DataComponentPatch components) {
    private static final Codec<Holder<Fluid>> FLUID_CODEC = BuiltInRegistries.FLUID.holderByNameCodec()
        .validate(holder -> holder.is(Fluids.EMPTY.builtInRegistryHolder())
            ? DataResult.error(() -> "Fluid must not be minecraft:empty")
            : DataResult.success(holder));

    public static final MapCodec<FluidStackTemplate> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        FLUID_CODEC.fieldOf("id").forGetter(FluidStackTemplate::fluid),
        ExtraCodecs.POSITIVE_INT.fieldOf("amount").forGetter(FluidStackTemplate::amount),
        DataComponentPatch.CODEC.optionalFieldOf("components", DataComponentPatch.EMPTY)
            .forGetter(FluidStackTemplate::components)
    ).apply(instance, FluidStackTemplate::new));

    public static final Codec<FluidStackTemplate> CODEC = Codec.withAlternative(MAP_CODEC.codec(), FLUID_CODEC,
        fluid -> new FluidStackTemplate(fluid, EnderFluidUtil.BUCKET_VOLUME));

    public static final StreamCodec<RegistryFriendlyByteBuf, FluidStackTemplate> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.holderRegistry(Registries.FLUID), FluidStackTemplate::fluid,
        ByteBufCodecs.VAR_INT, FluidStackTemplate::amount,
        DataComponentPatch.STREAM_CODEC, FluidStackTemplate::components,
        FluidStackTemplate::new);

    public FluidStackTemplate {
        if (fluid.is(Fluids.EMPTY.builtInRegistryHolder()) || amount <= 0) {
            throw new IllegalStateException("Fluid must be non-empty");
        }
    }

    public FluidStackTemplate(Holder<Fluid> fluid, int amount) {
        this(fluid, amount, DataComponentPatch.EMPTY);
    }

    public FluidStackTemplate(Fluid fluid, int amount, DataComponentPatch components) {
        this(fluid.builtInRegistryHolder(), amount, components);
    }

    public FluidStackTemplate(Fluid fluid, int amount) {
        this(fluid, amount, DataComponentPatch.EMPTY);
    }

    public static FluidStackTemplate fromNonEmptyStack(FluidStack stack) {
        if (stack.isEmpty()) {
            throw new IllegalStateException("Stack must be non-empty");
        }

        return new FluidStackTemplate(stack.typeHolder(), stack.getAmount(), stack.getComponentsPatch());
    }

    public Holder<Fluid> typeHolder() {
        return fluid;
    }

    public FluidStackTemplate withAmount(int newAmount) {
        return newAmount == amount ? this : new FluidStackTemplate(fluid, newAmount, components);
    }

    public FluidStack create() {
        return new FluidStack(fluid, amount, components);
    }

    public FluidStack apply(DataComponentPatch additionalPatch) {
        return apply(amount, additionalPatch);
    }

    public FluidStack apply(int newAmount, DataComponentPatch additionalPatch) {
        FluidStack stack = new FluidStack(fluid, newAmount, additionalPatch);
        stack.applyComponents(components);
        return stack;
    }
}
