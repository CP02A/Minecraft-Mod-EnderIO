package com.enderio.enderio.tests.recipes;

import com.enderio.core.common.recipes.WrappedShapedRecipe;
import com.enderio.enderio.EnderIO;
import com.google.gson.JsonElement;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Every loaded recipe with an Ender IO serializer (the generated data plus the converted smelting recipes) must survive
 * a round trip through its serializer's {@code CODEC} (datapacks) and {@code STREAM_CODEC} (recipe sync to clients).
 * Recipes have no equals, so the encoded JSON is compared.
 */
@ExtendWith(EphemeralTestServerProvider.class)
public class RecipeCodecRoundTripTests {

    private static boolean isEnderIOSerializer(RecipeSerializer<?> serializer) {
        Identifier key = BuiltInRegistries.RECIPE_SERIALIZER.getKey(serializer);
        return key != null && key.getNamespace().equals(EnderIO.MOD_ID);
    }

    private static List<RecipeHolder<?>> enderIORecipes(MinecraftServer server) {
        return server.getRecipeManager().recipeMap().values().stream()
            .filter(holder -> isEnderIOSerializer(holder.value().getSerializer()))
            .sorted(Comparator.comparing(holder -> holder.id().identifier().toString()))
            .toList();
    }

    @Test
    public void everyEnderIOSerializerHasLoadedRecipes(MinecraftServer server) {
        Set<String> serializers = BuiltInRegistries.RECIPE_SERIALIZER.keySet().stream()
            .filter(id -> id.getNamespace().equals(EnderIO.MOD_ID))
            .map(Identifier::toString)
            .collect(Collectors.toCollection(TreeSet::new));

        Set<String> withRecipes = enderIORecipes(server).stream()
            .map(holder -> BuiltInRegistries.RECIPE_SERIALIZER.getKey(holder.value().getSerializer()).toString())
            .collect(Collectors.toCollection(TreeSet::new));

        Assertions.assertFalse(serializers.isEmpty());
        // A serializer without any recipe means datagen output is missing or failed to parse (parse errors are only logged).
        Assertions.assertEquals(serializers, withRecipes);
    }

    @TestFactory
    public Stream<DynamicTest> recipesRoundTripThroughCodec(MinecraftServer server) {
        DynamicOps<JsonElement> ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);

        return enderIORecipes(server).stream().map(holder -> DynamicTest.dynamicTest(holder.id().identifier().toString(), () -> {
            JsonElement encoded = encode(ops, holder.value());
            Recipe<?> decoded = Recipe.DIRECT_CODEC.parse(ops, encoded).getOrThrow(error -> new AssertionError("Decoding failed: " + error));

            Assertions.assertSame(holder.value().getSerializer(), decoded.getSerializer());
            Assertions.assertEquals(encoded, encode(ops, decoded));
        }));
    }

    @TestFactory
    public Stream<DynamicTest> recipesRoundTripThroughStreamCodec(MinecraftServer server) {
        DynamicOps<JsonElement> ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);

        return enderIORecipes(server).stream().map(holder -> DynamicTest.dynamicTest(holder.id().identifier().toString(), () -> {
            byte[] encoded = encode(server, holder.value());
            RegistryFriendlyByteBuf buf = buffer(server);
            Recipe<?> decoded;
            try {
                buf.writeBytes(encoded);
                decoded = Recipe.STREAM_CODEC.decode(buf);
                Assertions.assertEquals(0, buf.readableBytes(), "Bytes left over after decoding");
            } finally {
                buf.release();
            }

            Assertions.assertSame(holder.value().getSerializer(), decoded.getSerializer());
            Assertions.assertArrayEquals(encoded, encode(server, decoded));

            // Vanilla's shaped pattern drops its key and rows on the network, so a synced shaped recipe can't be written
            // as JSON again. Everything else must carry over exactly.
            if (!(holder.value() instanceof WrappedShapedRecipe)) {
                Assertions.assertEquals(encode(ops, holder.value()), encode(ops, decoded));
            }
        }));
    }

    /**
     * Recipes are synced to clients over a NeoForge connection; custom ingredients are only written as such there.
     */
    private static RegistryFriendlyByteBuf buffer(MinecraftServer server) {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess(), ConnectionType.NEOFORGE);
    }

    private static byte[] encode(MinecraftServer server, Recipe<?> recipe) {
        RegistryFriendlyByteBuf buf = buffer(server);
        try {
            Recipe.STREAM_CODEC.encode(buf, recipe);
            byte[] bytes = new byte[buf.readableBytes()];
            buf.readBytes(bytes);
            return bytes;
        } finally {
            buf.release();
        }
    }

    private static JsonElement encode(DynamicOps<JsonElement> ops, Recipe<?> recipe) {
        return Recipe.DIRECT_CODEC.encodeStart(ops, recipe).getOrThrow(error -> new AssertionError("Encoding failed: " + error));
    }
}
