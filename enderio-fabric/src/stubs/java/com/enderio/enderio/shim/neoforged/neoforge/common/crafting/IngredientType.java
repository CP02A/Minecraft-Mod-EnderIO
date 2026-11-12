package com.enderio.enderio.shim.neoforged.neoforge.common.crafting;

import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredientSerializer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * enderio-fabric compile stub for NeoForge's {@code IngredientType} (temporary, see {@link ICustomIngredient}): a
 * Fabric {@link CustomIngredientSerializer} whose id is bound when the Fabric entry point registers it
 * ({@code EnderIOFabricRegistration}).
 */
public final class IngredientType<T extends ICustomIngredient> implements CustomIngredientSerializer<T> {
    private final MapCodec<T> codec;
    private final StreamCodec<RegistryFriendlyByteBuf, T> streamCodec;
    private @Nullable Identifier id;

    public IngredientType(MapCodec<T> codec) {
        this(codec, ByteBufCodecs.fromCodecWithRegistries(codec.codec()));
    }

    public IngredientType(MapCodec<T> codec, StreamCodec<RegistryFriendlyByteBuf, T> streamCodec) {
        this.codec = codec;
        this.streamCodec = streamCodec;
    }

    public MapCodec<T> codec() {
        return codec;
    }

    public StreamCodec<RegistryFriendlyByteBuf, T> streamCodec() {
        return streamCodec;
    }

    /** Called once by the Fabric entry point before registering this type with Fabric API. */
    public void bindId(Identifier id) {
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("Ingredient type already registered as " + this.id);
        }

        this.id = id;
    }

    @Override
    public Identifier getIdentifier() {
        return Objects.requireNonNull(id, "Ingredient type not registered");
    }

    @Override
    public MapCodec<T> getCodec() {
        return codec;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, T> getStreamCodec() {
        return streamCodec;
    }
}
