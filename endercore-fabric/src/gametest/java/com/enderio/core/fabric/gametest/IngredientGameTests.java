package com.enderio.core.fabric.gametest;

import com.enderio.core.common.recipes.EnderIngredient;
import com.enderio.core.fabric.gametest.EnderCoreGameTestMod.MinCountIngredient;
import com.enderio.core.platform.Services;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;

/**
 * {@code Services.INGREDIENTS} on Fabric: custom ingredients in NeoForge's JSON format
 * ({@code "neoforge:ingredient_type"}), in a data pack recipe and through {@code Ingredient.CODEC}, and over the network
 * codec.
 */
public class IngredientGameTests {
    private static final String JSON =
        "{\"neoforge:ingredient_type\":\"endercore_gametest:min_count\",\"item\":\"minecraft:stick\",\"count\":2}";

    @GameTest
    public void recipeWithNeoForgeFormatIngredientLoads(GameTestHelper helper) {
        var key = ResourceKey.create(Registries.RECIPE,
            Identifier.fromNamespaceAndPath(EnderCoreGameTestMod.MOD_ID, "min_count_ingredient"));
        Recipe<?> recipe = helper.getLevel().getServer().getRecipeManager().byKey(key)
            .orElseThrow(() -> helper.assertionException(Component.literal("recipe " + key.identifier() + " did not load")))
            .value();
        var ingredients = recipe.placementInfo().ingredients();
        helper.assertValueEqual(ingredients.size(), 2, "ingredient count");
        EnderIngredient custom = Services.INGREDIENTS.unwrap(ingredients.getFirst());
        helper.assertValueEqual(custom, new MinCountIngredient(Items.STICK.builtInRegistryHolder(), 2),
            "decoded custom ingredient");
        helper.assertTrue(ingredients.getFirst().test(new ItemStack(Items.STICK, 2)), "two sticks match");
        helper.assertFalse(ingredients.getFirst().test(new ItemStack(Items.STICK, 1)), "one stick does not match");
        helper.assertTrue(Services.INGREDIENTS.unwrap(ingredients.get(1)) == null, "stone is a vanilla ingredient");
        helper.succeed();
    }

    @GameTest
    public void ingredientCodecReadsAndWritesNeoForgeFormat(GameTestHelper helper) {
        var ops = RegistryOps.create(JsonOps.INSTANCE, helper.getLevel().registryAccess());
        JsonElement json = JsonParser.parseString(JSON);
        Ingredient ingredient = Ingredient.CODEC.parse(ops, json).getOrThrow();
        var expected = new MinCountIngredient(Items.STICK.builtInRegistryHolder(), 2);
        helper.assertValueEqual(Services.INGREDIENTS.unwrap(ingredient), expected, "decoded");
        helper.assertValueEqual(ingredient, expected.toVanilla(), "equal to a new vanilla wrapper");

        // Written back in NeoForge's format, or Fabric's (depending on which codec wrapper is outermost); both read.
        JsonElement written = Ingredient.CODEC.encodeStart(ops, ingredient).getOrThrow();
        helper.assertValueEqual(Services.INGREDIENTS.unwrap(Ingredient.CODEC.parse(ops, written).getOrThrow()),
            expected, "decoded again from " + written);

        // Vanilla ingredients and unknown neoforge types are unaffected.
        helper.assertValueEqual(Ingredient.CODEC.parse(ops, JsonParser.parseString("\"minecraft:stone\"")).getOrThrow(),
            Ingredient.of(Items.STONE), "vanilla ingredient");
        helper.assertTrue(Ingredient.CODEC.parse(ops, JsonParser.parseString(
            "{\"neoforge:ingredient_type\":\"neoforge:compound\",\"children\":[\"minecraft:stone\"]}")).isError(),
            "unknown NeoForge ingredient types still fail");

        // Network codec (recipe sync to clients).
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        Ingredient.CONTENTS_STREAM_CODEC.encode(buf, ingredient);
        helper.assertValueEqual(Services.INGREDIENTS.unwrap(Ingredient.CONTENTS_STREAM_CODEC.decode(buf)), expected,
            "network round trip");
        helper.succeed();
    }
}
