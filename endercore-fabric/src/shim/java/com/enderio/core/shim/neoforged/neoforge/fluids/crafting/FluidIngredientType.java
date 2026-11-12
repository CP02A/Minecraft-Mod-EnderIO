package com.enderio.core.shim.neoforged.neoforge.fluids.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fabric shim of NeoForge's {@code FluidIngredientType}: the codecs of one kind of custom fluid ingredient.
 * <p>
 * NeoForge keeps these in a registry; the shim registers nothing (isolation rule 3). The built-in kinds are a fixed
 * table keyed by the ids NeoForge writes into recipe JSON ({@code "neoforge:ingredient_type": "neoforge:compound"}),
 * so data generated on NeoForge decodes unchanged. {@code neoforge:components} and {@code neoforge:custom_display}
 * are not supported yet (Ender IO's recipes do not use them) and fail to decode with a clear error.
 */
public record FluidIngredientType<T extends FluidIngredient>(MapCodec<T> codec,
    StreamCodec<? super RegistryFriendlyByteBuf, T> streamCodec) {

    public FluidIngredientType(MapCodec<T> mapCodec) {
        this(mapCodec, ByteBufCodecs.fromCodecWithRegistries(mapCodec.codec()));
    }

    // Built-in kinds, by the ids NeoForge uses. Initialized lazily: the codecs refer back to FluidIngredient.CODEC.
    private static Map<Identifier, FluidIngredientType<?>> types;

    static synchronized Map<Identifier, FluidIngredientType<?>> types() {
        if (types == null) {
            Map<Identifier, FluidIngredientType<?>> map = new LinkedHashMap<>();
            map.put(neoforge("simple"), SimpleFluidIngredient.TYPE);
            map.put(neoforge("compound"), CompoundFluidIngredient.TYPE);
            map.put(neoforge("difference"), DifferenceFluidIngredient.TYPE);
            map.put(neoforge("intersection"), IntersectionFluidIngredient.TYPE);
            types = Map.copyOf(map);
            order = List.copyOf(map.values());
        }

        return types;
    }

    private static List<FluidIngredientType<?>> order;

    static final Codec<FluidIngredientType<?>> CODEC = Identifier.CODEC.comapFlatMap(id -> {
        FluidIngredientType<?> type = types().get(id);
        return type != null ? DataResult.success(type)
            : DataResult.error(() -> "Unknown or unsupported fluid ingredient type " + id);
    }, type -> types().entrySet().stream()
        .filter(entry -> entry.getValue() == type)
        .map(Map.Entry::getKey)
        .findFirst()
        .orElseThrow(() -> new IllegalStateException("Unregistered fluid ingredient type")));

    /** Network ids: the index in the fixed table (Fabric clients and servers use the same table). */
    static final StreamCodec<RegistryFriendlyByteBuf, FluidIngredientType<?>> STREAM_CODEC = ByteBufCodecs.VAR_INT
        .<RegistryFriendlyByteBuf>cast()
        .map(index -> {
            types();
            return order.get(index);
        }, type -> {
            types();
            return order.indexOf(type);
        });

    private static Identifier neoforge(String path) {
        return Identifier.fromNamespaceAndPath("neoforge", path);
    }
}
