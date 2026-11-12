package com.enderio.core.platform.fabric;

import com.enderio.core.common.recipes.EnderIngredient;
import com.enderio.core.common.recipes.EnderIngredientType;
import com.enderio.core.platform.PlatformIngredients;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredient;
import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredientSerializer;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * A Fabric {@link CustomIngredientSerializer} per {@link EnderIngredientType} (same id, codec and network codec) and
 * an {@link Adapter} per ingredient. Fabric API reads custom ingredients from {@code "fabric:type"};
 * {@link #wrapCodec} (applied to {@code Ingredient.CODEC} by {@code IngredientCodecMixin}) additionally reads and
 * writes the registered Ender IO types with NeoForge's {@code "neoforge:ingredient_type"} key, so the recipes Ender
 * IO's datagen writes load unchanged. Only Ender IO's own types are read this way (isolation rule 3); other
 * {@code neoforge:} ingredient types still fail to decode as before.
 */
public final class FabricPlatformIngredients implements PlatformIngredients {
    /**
     * NeoForge's key for the custom ingredient type in JSON.
     */
    public static final String NEOFORGE_TYPE_KEY = "neoforge:ingredient_type";

    private static final Map<Identifier, EnderIngredientType<?>> TYPES = new ConcurrentHashMap<>();
    private static final Map<EnderIngredientType<?>, Serializer<?>> SERIALIZERS = new ConcurrentHashMap<>();

    private static final Codec<EnderIngredientType<?>> TYPE_CODEC = Identifier.CODEC.comapFlatMap(
        id -> {
            EnderIngredientType<?> type = TYPES.get(id);
            return type != null ? DataResult.success(type)
                : DataResult.error(() -> "Unknown Ender IO ingredient type " + id);
        }, EnderIngredientType::id);

    private static final Codec<EnderIngredient> NEOFORGE_FORMAT_CODEC = TYPE_CODEC.dispatch(NEOFORGE_TYPE_KEY,
        EnderIngredient::type, FabricPlatformIngredients::codecOf);

    @Override
    public void register(EnderIngredientType<?> type) {
        if (TYPES.putIfAbsent(type.id(), type) != null) {
            throw new IllegalStateException("Ingredient type " + type.id() + " is already registered");
        }

        var serializer = new Serializer<>(type);
        SERIALIZERS.put(type, serializer);
        CustomIngredientSerializer.register(serializer);
    }

    @Override
    public Ingredient toVanilla(EnderIngredient ingredient) {
        return new Adapter(ingredient).toVanilla();
    }

    @Override
    public @Nullable EnderIngredient unwrap(Ingredient ingredient) {
        return ingredient.getCustomIngredient() instanceof Adapter adapter ? adapter.ingredient() : null;
    }

    /**
     * Wraps the ingredient codec so it also reads the registered Ender IO types in NeoForge's format, and writes them
     * in it.
     */
    public static Codec<Ingredient> wrapCodec(Codec<Ingredient> codec) {
        return Codec.either(NEOFORGE_FORMAT_CODEC, codec).xmap(
            either -> either.map(ingredient -> ingredient.toVanilla(), ingredient -> ingredient),
            ingredient -> {
                EnderIngredient custom = ingredient.getCustomIngredient() instanceof Adapter adapter
                    ? adapter.ingredient() : null;
                return custom != null ? Either.left(custom) : Either.right(ingredient);
            });
    }

    @SuppressWarnings("unchecked")
    private static MapCodec<EnderIngredient> codecOf(EnderIngredientType<?> type) {
        return (MapCodec<EnderIngredient>) type.codec();
    }

    private static Serializer<?> serializer(EnderIngredientType<?> type) {
        return Objects.requireNonNull(SERIALIZERS.get(type), () -> "Ingredient type " + type.id()
            + " is not registered");
    }

    /**
     * The Fabric serializer of one Ender IO ingredient type.
     */
    private static final class Serializer<T extends EnderIngredient> implements CustomIngredientSerializer<Adapter> {
        private final EnderIngredientType<T> type;
        private final MapCodec<Adapter> codec;
        private final StreamCodec<RegistryFriendlyByteBuf, Adapter> streamCodec;

        @SuppressWarnings("unchecked")
        private Serializer(EnderIngredientType<T> type) {
            this.type = type;
            codec = type.codec().xmap(Adapter::new, adapter -> (T) adapter.ingredient());
            streamCodec = ((StreamCodec<RegistryFriendlyByteBuf, T>) type.streamCodec())
                .map(Adapter::new, adapter -> (T) adapter.ingredient());
        }

        @Override
        public Identifier getIdentifier() {
            return type.id();
        }

        @Override
        public MapCodec<Adapter> getCodec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, Adapter> getStreamCodec() {
            return streamCodec;
        }
    }

    /**
     * The Fabric custom ingredient for an {@link EnderIngredient}. Equal when the wrapped ingredients are.
     */
    public record Adapter(EnderIngredient ingredient) implements CustomIngredient {
        @Override
        public boolean test(ItemStack stack) {
            return ingredient.test(stack);
        }

        @Override
        public Stream<Holder<Item>> items() {
            return ingredient.items();
        }

        @Override
        public boolean requiresTesting() {
            return !ingredient.isSimple();
        }

        @Override
        public CustomIngredientSerializer<?> getSerializer() {
            return serializer(ingredient.type());
        }

        @Override
        public SlotDisplay display() {
            return ingredient.display();
        }
    }
}
