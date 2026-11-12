package com.enderio.enderio.gametests.content;

import com.enderio.core.platform.Services;
import com.enderio.enderio.api.conduits.ConduitIngredient;
import com.enderio.enderio.api.soul.binding.ingredients.EmptySoulBindableIngredient;
import com.enderio.enderio.gametests.util.EnderGameTestHelper;
import com.enderio.enderio.init.EIOItems;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.StructureTemplateBuilder;
import net.neoforged.testframework.gametest.GameTest;

@ForEachTest(groups = "content.ingredients")
public class IngredientTests {

    @GameTest
    @TestHolder(description = "Ender IO's custom ingredients decode from and encode to the JSON datagen writes "
        + "(\"neoforge:ingredient_type\"), through Services.INGREDIENTS.")
    public static void customIngredientsKeepTheirJson(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 1, 1));

        test.onGameTest(EnderGameTestHelper.class, helper -> {
            var ops = RegistryOps.create(JsonOps.INSTANCE, helper.getLevel().registryAccess());

            // Same JSON as data/enderio/recipe/soul_binder.json, key "V".
            JsonElement soulJson = JsonParser.parseString(
                "{\"neoforge:ingredient_type\":\"enderio:empty_soul_storage\",\"item\":\"enderio:soul_vial\"}");
            Ingredient soul = Ingredient.CODEC.parse(ops, soulJson).getOrThrow();
            helper.assertTrue(Services.INGREDIENTS.unwrap(soul) instanceof EmptySoulBindableIngredient,
                "decodes to EmptySoulBindableIngredient: " + Services.INGREDIENTS.unwrap(soul));
            helper.assertTrue(soul.test(new ItemStack(EIOItems.SOUL_VIAL.get())), "an empty soul vial matches");
            helper.assertFalse(soul.test(new ItemStack(Items.GLASS_BOTTLE)), "another item does not match");
            helper.assertValueEqual(Ingredient.CODEC.encodeStart(ops, soul).getOrThrow(), soulJson, "encoded JSON");

            // Same JSON as data/enderio/recipe/ender_energy_conduit_upgrade.json, key "C".
            JsonElement conduitJson = JsonParser.parseString(
                "{\"neoforge:ingredient_type\":\"enderio:conduit\",\"conduit_type\":\"enderio:enhanced_energy\"}");
            Ingredient conduit = Ingredient.CODEC.parse(ops, conduitJson).getOrThrow();
            helper.assertTrue(Services.INGREDIENTS.unwrap(conduit) instanceof ConduitIngredient,
                "decodes to ConduitIngredient");
            helper.assertValueEqual(Ingredient.CODEC.encodeStart(ops, conduit).getOrThrow(), conduitJson,
                "encoded JSON");

            helper.assertTrue(Services.INGREDIENTS.unwrap(Ingredient.of(Items.STONE)) == null,
                "a vanilla ingredient is not an Ender IO one");
            helper.succeed();
        });
    }
}
