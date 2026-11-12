package com.enderio.core.shim.neoforged.neoforge.fluids;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentHolder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.PatchedDataComponentMap;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Fabric shim of NeoForge's {@code FluidStack}: a fluid, an amount in millibuckets and data components. Written for
 * Ender IO against the public NeoForge API shape; codecs use the same field names ({@code id}, {@code amount},
 * {@code components}) so saved data and recipe JSON look the same on both loaders.
 * <p>
 * Converted to Fabric's {@code FluidVariant} + droplets (1 mB = 81 droplets) in the Fabric transfer adapters.
 * NeoForge's {@code FluidType} parts are not shimmed.
 */
public final class FluidStack implements DataComponentHolder {
    private static final Codec<Holder<Fluid>> FLUID_NON_EMPTY_CODEC = BuiltInRegistries.FLUID.holderByNameCodec()
        .validate(holder -> holder.is(Fluids.EMPTY.builtInRegistryHolder())
            ? DataResult.error(() -> "Fluid must not be minecraft:empty")
            : DataResult.success(holder));

    public static final MapCodec<FluidStack> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        FLUID_NON_EMPTY_CODEC.fieldOf("id").forGetter(FluidStack::typeHolder),
        ExtraCodecs.POSITIVE_INT.fieldOf("amount").forGetter(FluidStack::getAmount),
        DataComponentPatch.CODEC.optionalFieldOf("components", DataComponentPatch.EMPTY)
            .forGetter(stack -> stack.components.asPatch())
    ).apply(instance, FluidStack::new));

    public static final Codec<FluidStack> CODEC = MAP_CODEC.codec();

    public static final Codec<FluidStack> OPTIONAL_CODEC = ExtraCodecs.optionalEmptyMap(CODEC)
        .xmap(optional -> optional.orElse(FluidStack.EMPTY),
            stack -> stack.isEmpty() ? Optional.empty() : Optional.of(stack));

    public static final StreamCodec<RegistryFriendlyByteBuf, FluidStack> OPTIONAL_STREAM_CODEC = new StreamCodec<>() {
        private static final StreamCodec<RegistryFriendlyByteBuf, Holder<Fluid>> FLUID_STREAM_CODEC =
            ByteBufCodecs.holderRegistry(Registries.FLUID);

        @Override
        public FluidStack decode(RegistryFriendlyByteBuf buf) {
            int amount = buf.readVarInt();
            if (amount <= 0) {
                return FluidStack.EMPTY;
            }

            Holder<Fluid> fluid = FLUID_STREAM_CODEC.decode(buf);
            DataComponentPatch patch = DataComponentPatch.STREAM_CODEC.decode(buf);
            return new FluidStack(fluid, amount, patch);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, FluidStack stack) {
            if (stack.isEmpty()) {
                buf.writeVarInt(0);
                return;
            }

            buf.writeVarInt(stack.getAmount());
            FLUID_STREAM_CODEC.encode(buf, stack.typeHolder());
            DataComponentPatch.STREAM_CODEC.encode(buf, stack.components.asPatch());
        }
    };

    public static final StreamCodec<RegistryFriendlyByteBuf, FluidStack> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public FluidStack decode(RegistryFriendlyByteBuf buf) {
            FluidStack stack = OPTIONAL_STREAM_CODEC.decode(buf);
            if (stack.isEmpty()) {
                throw new DecoderException("Empty FluidStack not allowed");
            }

            return stack;
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, FluidStack stack) {
            if (stack.isEmpty()) {
                throw new EncoderException("Empty FluidStack not allowed");
            }

            OPTIONAL_STREAM_CODEC.encode(buf, stack);
        }
    };

    public static final FluidStack EMPTY = new FluidStack(Fluids.EMPTY.builtInRegistryHolder(), 0,
        new PatchedDataComponentMap(DataComponentMap.EMPTY));

    private final Holder<Fluid> fluid;
    private int amount;
    private final PatchedDataComponentMap components;

    public static Codec<FluidStack> fixedAmountCodec(int amount) {
        return RecordCodecBuilder.create(instance -> instance.group(
            FLUID_NON_EMPTY_CODEC.fieldOf("id").forGetter(FluidStack::typeHolder),
            DataComponentPatch.CODEC.optionalFieldOf("components", DataComponentPatch.EMPTY)
                .forGetter(stack -> stack.components.asPatch())
        ).apply(instance, (holder, patch) -> new FluidStack(holder, amount, patch)));
    }

    public static MapCodec<FluidStack> lenientOptionalFieldOf(String name) {
        return CODEC.lenientOptionalFieldOf(name).xmap(optional -> optional.orElse(EMPTY),
            stack -> stack.isEmpty() ? Optional.empty() : Optional.of(stack));
    }

    public FluidStack(Fluid fluid, int amount) {
        this(fluid.builtInRegistryHolder(), amount);
    }

    public FluidStack(Fluid fluid, int amount, DataComponentPatch patch) {
        this(fluid.builtInRegistryHolder(), amount, patch);
    }

    public FluidStack(Holder<Fluid> fluid, int amount) {
        this(fluid, amount, new PatchedDataComponentMap(DataComponentMap.EMPTY));
    }

    public FluidStack(Holder<Fluid> fluid, int amount, DataComponentPatch patch) {
        this(fluid, amount, PatchedDataComponentMap.fromPatch(DataComponentMap.EMPTY, patch));
    }

    private FluidStack(Holder<Fluid> fluid, int amount, PatchedDataComponentMap components) {
        this.fluid = Objects.requireNonNull(fluid);
        this.amount = amount;
        this.components = components;
    }

    public boolean isEmpty() {
        return this == EMPTY || fluid.value() == Fluids.EMPTY || amount <= 0;
    }

    public Fluid getFluid() {
        return isEmpty() ? Fluids.EMPTY : fluid.value();
    }

    public Holder<Fluid> typeHolder() {
        return isEmpty() ? Fluids.EMPTY.builtInRegistryHolder() : fluid;
    }

    /**
     * Alias kept from older NeoForge versions.
     */
    public Holder<Fluid> getFluidHolder() {
        return typeHolder();
    }

    public boolean is(Fluid other) {
        return getFluid() == other;
    }

    public boolean is(TagKey<Fluid> tag) {
        return typeHolder().is(tag);
    }

    public boolean is(Holder<Fluid> holder) {
        return is(holder.value());
    }

    public boolean is(Predicate<Holder<Fluid>> predicate) {
        return predicate.test(typeHolder());
    }

    public int amount() {
        return getAmount();
    }

    public int getAmount() {
        return isEmpty() ? 0 : amount;
    }

    public void setAmount(int amount) {
        if (this == EMPTY) {
            throw new UnsupportedOperationException("Cannot modify FluidStack.EMPTY");
        }

        this.amount = amount;
    }

    public void limitSize(int max) {
        if (!isEmpty() && getAmount() > max) {
            setAmount(max);
        }
    }

    public void grow(int add) {
        setAmount(amount + add);
    }

    public void shrink(int remove) {
        grow(-remove);
    }

    public FluidStack split(int amount) {
        int taken = Math.min(amount, getAmount());
        FluidStack copy = copyWithAmount(taken);
        shrink(taken);
        return copy;
    }

    public FluidStack copyAndClear() {
        if (isEmpty()) {
            return EMPTY;
        }

        FluidStack copy = copy();
        setAmount(0);
        return copy;
    }

    public FluidStack copy() {
        return isEmpty() ? EMPTY : new FluidStack(fluid, amount, components.copy());
    }

    public FluidStack copyWithAmount(int amount) {
        if (isEmpty()) {
            return EMPTY;
        }

        FluidStack copy = copy();
        copy.setAmount(amount);
        return copy;
    }

    public FluidStack transmuteCopy(Fluid newFluid) {
        return transmuteCopy(newFluid, getAmount());
    }

    public FluidStack transmuteCopy(Fluid newFluid, int newAmount) {
        return isEmpty() ? EMPTY : new FluidStack(newFluid.builtInRegistryHolder(), newAmount, components.asPatch());
    }

    // region Components

    @Override
    public DataComponentMap getComponents() {
        return components;
    }

    public DataComponentMap getPrototype() {
        return DataComponentMap.EMPTY;
    }

    public DataComponentPatch getComponentsPatch() {
        return isEmpty() ? DataComponentPatch.EMPTY : components.asPatch();
    }

    public DataComponentMap immutableComponents() {
        return components.toImmutableMap();
    }

    public boolean hasNonDefault(DataComponentType<?> type) {
        return components.hasNonDefault(type);
    }

    public boolean isComponentsPatchEmpty() {
        return components.asPatch().isEmpty();
    }

    @Nullable
    public <T> T set(DataComponentType<T> type, @Nullable T value) {
        return components.set(type, value);
    }

    @Nullable
    public <T> T set(TypedDataComponent<T> component) {
        return components.set(component);
    }

    @Nullable
    public <T> T remove(DataComponentType<? extends T> type) {
        return components.remove(type);
    }

    public void applyComponents(DataComponentPatch patch) {
        components.applyPatch(patch);
    }

    public void applyComponents(DataComponentMap map) {
        components.setAll(map);
    }

    // endregion

    public static boolean matches(FluidStack first, FluidStack second) {
        return first == second || first.getAmount() == second.getAmount() && isSameFluidSameComponents(first, second);
    }

    public static boolean isSameFluid(FluidStack first, FluidStack second) {
        return first.getFluid() == second.getFluid();
    }

    public static boolean isSameFluidSameComponents(FluidStack first, FluidStack second) {
        if (!isSameFluid(first, second)) {
            return false;
        }

        return first.isEmpty() && second.isEmpty() || Objects.equals(first.components, second.components);
    }

    public static int hashFluidAndComponents(@Nullable FluidStack stack) {
        if (stack == null) {
            return 0;
        }

        int hash = 31 + stack.getFluid().hashCode();
        return 31 * hash + stack.getComponents().hashCode();
    }

    /**
     * @return the translation key of the fluid's legacy block ({@code block.minecraft.water}), as Fabric's fluid
     *         names use; NeoForge reads it from the fluid type.
     */
    public String getDescriptionId() {
        return getFluid().defaultFluidState().createLegacyBlock().getBlock().getDescriptionId();
    }

    public Component getHoverName() {
        return FluidVariantAttributes.getName(FluidVariant.of(getFluid(), getComponentsPatch()));
    }

    @Override
    public String toString() {
        return getAmount() + " " + typeHolder().getRegisteredName();
    }
}
