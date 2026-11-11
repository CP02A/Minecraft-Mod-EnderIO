package com.enderio.enderio.datagen.common.recipes;

import net.minecraft.world.item.DyeColor;
import com.enderio.core.data.recipe.SubRecipeProvider;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.content.storage.fluid_tank.TankRecipe;
import com.enderio.enderio.init.EIOFluids;
import com.enderio.enderio.init.EIOItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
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

        buildFilling(Ingredient.of(Items.CONCRETE_POWDER.pick(DyeColor.WHITE)), Items.CONCRETE.pick(DyeColor.WHITE),
                sizedFluid(Fluids.WATER, 1000), recipeOutput);
        buildFilling(Ingredient.of(Items.CONCRETE_POWDER.pick(DyeColor.ORANGE)), Items.CONCRETE.pick(DyeColor.ORANGE),
                sizedFluid(Fluids.WATER, 1000), recipeOutput);
        buildFilling(Ingredient.of(Items.CONCRETE_POWDER.pick(DyeColor.MAGENTA)), Items.CONCRETE.pick(DyeColor.MAGENTA),
                sizedFluid(Fluids.WATER, 1000), recipeOutput);
        buildFilling(Ingredient.of(Items.CONCRETE_POWDER.pick(DyeColor.LIGHT_BLUE)), Items.CONCRETE.pick(DyeColor.LIGHT_BLUE),
                sizedFluid(Fluids.WATER, 1000), recipeOutput);
        buildFilling(Ingredient.of(Items.CONCRETE_POWDER.pick(DyeColor.YELLOW)), Items.CONCRETE.pick(DyeColor.YELLOW),
                sizedFluid(Fluids.WATER, 1000), recipeOutput);
        buildFilling(Ingredient.of(Items.CONCRETE_POWDER.pick(DyeColor.LIME)), Items.CONCRETE.pick(DyeColor.LIME), sizedFluid(Fluids.WATER, 1000),
                recipeOutput);
        buildFilling(Ingredient.of(Items.CONCRETE_POWDER.pick(DyeColor.PINK)), Items.CONCRETE.pick(DyeColor.PINK), sizedFluid(Fluids.WATER, 1000),
                recipeOutput);
        buildFilling(Ingredient.of(Items.CONCRETE_POWDER.pick(DyeColor.GRAY)), Items.CONCRETE.pick(DyeColor.GRAY), sizedFluid(Fluids.WATER, 1000),
                recipeOutput);
        buildFilling(Ingredient.of(Items.CONCRETE_POWDER.pick(DyeColor.LIGHT_GRAY)), Items.CONCRETE.pick(DyeColor.LIGHT_GRAY),
                sizedFluid(Fluids.WATER, 1000), recipeOutput);
        buildFilling(Ingredient.of(Items.CONCRETE_POWDER.pick(DyeColor.CYAN)), Items.CONCRETE.pick(DyeColor.CYAN), sizedFluid(Fluids.WATER, 1000),
                recipeOutput);
        buildFilling(Ingredient.of(Items.CONCRETE_POWDER.pick(DyeColor.PURPLE)), Items.CONCRETE.pick(DyeColor.PURPLE),
                sizedFluid(Fluids.WATER, 1000), recipeOutput);
        buildFilling(Ingredient.of(Items.CONCRETE_POWDER.pick(DyeColor.BLUE)), Items.CONCRETE.pick(DyeColor.BLUE), sizedFluid(Fluids.WATER, 1000),
                recipeOutput);
        buildFilling(Ingredient.of(Items.CONCRETE_POWDER.pick(DyeColor.BROWN)), Items.CONCRETE.pick(DyeColor.BROWN),
                sizedFluid(Fluids.WATER, 1000), recipeOutput);
        buildFilling(Ingredient.of(Items.CONCRETE_POWDER.pick(DyeColor.GREEN)), Items.CONCRETE.pick(DyeColor.GREEN),
                sizedFluid(Fluids.WATER, 1000), recipeOutput);
        buildFilling(Ingredient.of(Items.CONCRETE_POWDER.pick(DyeColor.RED)), Items.CONCRETE.pick(DyeColor.RED), sizedFluid(Fluids.WATER, 1000),
                recipeOutput);
        buildFilling(Ingredient.of(Items.CONCRETE_POWDER.pick(DyeColor.BLACK)), Items.CONCRETE.pick(DyeColor.BLACK),
                sizedFluid(Fluids.WATER, 1000), recipeOutput);
    }

    protected void buildEmptying(Ingredient input, ItemLike output, SizedFluidIngredient fluid, RecipeOutput recipeOutput) {
        recipeOutput.accept(recipeKey(EnderIO.rl("tank_empty/" + BuiltInRegistries.ITEM.getKey(output.asItem()).getPath())),
                new TankRecipe(input, new ItemStackTemplate(output.asItem()), fluid, TankRecipe.Mode.EMPTY), null);
    }

    protected void buildFilling(Ingredient input, ItemLike output, SizedFluidIngredient fluid, RecipeOutput recipeOutput) {
        recipeOutput.accept(recipeKey(EnderIO.rl("tank_fill/" + BuiltInRegistries.ITEM.getKey(output.asItem()).getPath())),
                new TankRecipe(input, new ItemStackTemplate(output.asItem()), fluid, TankRecipe.Mode.FILL), null);
    }

}
