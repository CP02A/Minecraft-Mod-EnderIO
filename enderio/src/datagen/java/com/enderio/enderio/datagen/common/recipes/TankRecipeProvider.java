package com.enderio.enderio.datagen.common.recipes;

import com.enderio.core.data.recipe.SubRecipeProvider;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.content.storage.fluid_tank.TankRecipe;
import com.enderio.enderio.init.EIOFluids;
import com.enderio.enderio.init.EIOItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

public class TankRecipeProvider extends SubRecipeProvider {

    @Override
    protected void buildRecipes(RecipeOutput recipeOutput) {
        buildEmptying(Ingredient.of(Items.EXPERIENCE_BOTTLE), Items.GLASS_BOTTLE,
                sizedFluid(Tags.Fluids.EXPERIENCE, 250), recipeOutput);
        buildFilling(Ingredient.of(Items.GLASS_BOTTLE), Items.EXPERIENCE_BOTTLE,
                sizedFluid(Tags.Fluids.EXPERIENCE, 250), recipeOutput);

        buildEmptying(Ingredient.of(Items.WET_SPONGE), Items.SPONGE, sizedFluid(Fluids.WATER, 1000), recipeOutput);
        buildFilling(Ingredient.of(Items.SPONGE), Items.WET_SPONGE, sizedFluid(Fluids.WATER, 1000), recipeOutput);

        buildFilling(Ingredient.of(Items.STICK), EIOItems.NUTRITIOUS_STICK,
                sizedFluid(EIOFluids.NUTRIENT_DISTILLATION.source().get(), 1000), recipeOutput);

        buildFilling(Ingredient.of(Items.WHITE_CONCRETE_POWDER), Items.WHITE_CONCRETE,
                sizedFluid(Fluids.WATER, 1000), recipeOutput);
        buildFilling(Ingredient.of(Items.ORANGE_CONCRETE_POWDER), Items.ORANGE_CONCRETE,
                sizedFluid(Fluids.WATER, 1000), recipeOutput);
        buildFilling(Ingredient.of(Items.MAGENTA_CONCRETE_POWDER), Items.MAGENTA_CONCRETE,
                sizedFluid(Fluids.WATER, 1000), recipeOutput);
        buildFilling(Ingredient.of(Items.LIGHT_BLUE_CONCRETE_POWDER), Items.LIGHT_BLUE_CONCRETE,
                sizedFluid(Fluids.WATER, 1000), recipeOutput);
        buildFilling(Ingredient.of(Items.YELLOW_CONCRETE_POWDER), Items.YELLOW_CONCRETE,
                sizedFluid(Fluids.WATER, 1000), recipeOutput);
        buildFilling(Ingredient.of(Items.LIME_CONCRETE_POWDER), Items.LIME_CONCRETE, sizedFluid(Fluids.WATER, 1000),
                recipeOutput);
        buildFilling(Ingredient.of(Items.PINK_CONCRETE_POWDER), Items.PINK_CONCRETE, sizedFluid(Fluids.WATER, 1000),
                recipeOutput);
        buildFilling(Ingredient.of(Items.GRAY_CONCRETE_POWDER), Items.GRAY_CONCRETE, sizedFluid(Fluids.WATER, 1000),
                recipeOutput);
        buildFilling(Ingredient.of(Items.LIGHT_GRAY_CONCRETE_POWDER), Items.LIGHT_GRAY_CONCRETE,
                sizedFluid(Fluids.WATER, 1000), recipeOutput);
        buildFilling(Ingredient.of(Items.CYAN_CONCRETE_POWDER), Items.CYAN_CONCRETE, sizedFluid(Fluids.WATER, 1000),
                recipeOutput);
        buildFilling(Ingredient.of(Items.PURPLE_CONCRETE_POWDER), Items.PURPLE_CONCRETE,
                sizedFluid(Fluids.WATER, 1000), recipeOutput);
        buildFilling(Ingredient.of(Items.BLUE_CONCRETE_POWDER), Items.BLUE_CONCRETE, sizedFluid(Fluids.WATER, 1000),
                recipeOutput);
        buildFilling(Ingredient.of(Items.BROWN_CONCRETE_POWDER), Items.BROWN_CONCRETE,
                sizedFluid(Fluids.WATER, 1000), recipeOutput);
        buildFilling(Ingredient.of(Items.GREEN_CONCRETE_POWDER), Items.GREEN_CONCRETE,
                sizedFluid(Fluids.WATER, 1000), recipeOutput);
        buildFilling(Ingredient.of(Items.RED_CONCRETE_POWDER), Items.RED_CONCRETE, sizedFluid(Fluids.WATER, 1000),
                recipeOutput);
        buildFilling(Ingredient.of(Items.BLACK_CONCRETE_POWDER), Items.BLACK_CONCRETE,
                sizedFluid(Fluids.WATER, 1000), recipeOutput);
    }

    protected void buildEmptying(Ingredient input, ItemLike output, SizedFluidIngredient fluid, RecipeOutput recipeOutput) {
        recipeOutput.accept(EnderIO.rl("tank_empty/" + BuiltInRegistries.ITEM.getKey(output.asItem()).getPath()),
                new TankRecipe(input, new ItemStack(output), fluid, TankRecipe.Mode.EMPTY), null);
    }

    protected void buildFilling(Ingredient input, ItemLike output, SizedFluidIngredient fluid, RecipeOutput recipeOutput) {
        recipeOutput.accept(EnderIO.rl("tank_fill/" + BuiltInRegistries.ITEM.getKey(output.asItem()).getPath()),
                new TankRecipe(input, new ItemStack(output), fluid, TankRecipe.Mode.FILL), null);
    }

}
