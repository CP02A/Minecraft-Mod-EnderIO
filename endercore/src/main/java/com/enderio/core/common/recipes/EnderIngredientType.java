package com.enderio.core.common.recipes;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * The serializer of an {@link EnderIngredient}: its id (the value of {@code "neoforge:ingredient_type"} in JSON), its
 * codec (the other JSON fields) and its network codec. Register it with {@code Services.INGREDIENTS.register(type)}
 * during mod construction.
 */
public record EnderIngredientType<T extends EnderIngredient>(Identifier id, MapCodec<T> codec,
    StreamCodec<? super RegistryFriendlyByteBuf, T> streamCodec) {

    /**
     * A type whose network codec writes the {@code codec} with registries (as NeoForge's {@code IngredientType(codec)}).
     */
    public static <T extends EnderIngredient> EnderIngredientType<T> of(Identifier id, MapCodec<T> codec) {
        return new EnderIngredientType<>(id, codec, ByteBufCodecs.fromCodecWithRegistries(codec.codec()));
    }
}
