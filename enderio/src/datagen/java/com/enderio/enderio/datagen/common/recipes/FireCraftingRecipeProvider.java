package com.enderio.enderio.datagen.common.recipes;

import net.minecraft.world.item.ItemStackTemplate;
import com.enderio.core.data.recipe.SubRecipeProvider;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.content.fire_crafting.FireCraftingRecipe;
import com.enderio.enderio.init.EIOItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.Optional;

public class FireCraftingRecipeProvider extends SubRecipeProvider {
    @Override
    protected void buildRecipes(RecipeOutput recipeOutput) {
        recipeOutput.accept(recipeKey(EnderIO.rl("fire_crafting/bedrock_infinity")),
                new FireCraftingRecipe(List.of(
                        new FireCraftingRecipe.Result(new ItemStackTemplate(EIOItems.GRAINS_OF_INFINITY.get()), 1, 3,
                                0.8f),
                        new FireCraftingRecipe.Result(new ItemStackTemplate(EIOItems.SUSPICIOUS_SEED.get()), 1, 1, 0.3f)),
                        List.of(Blocks.BEDROCK), List.of(), List.of(Level.OVERWORLD), Optional.empty()),
                null);

        recipeOutput.accept(recipeKey(EnderIO.rl("fire_crafting/deepslate_infinity")),
                new FireCraftingRecipe(
                        List.of(new FireCraftingRecipe.Result(new ItemStackTemplate(EIOItems.GRAINS_OF_INFINITY.get()), 1,
                                1, 0.4f)),
                        List.of(Blocks.DEEPSLATE), List.of(), List.of(Level.OVERWORLD),
                        Optional.of(Blocks.COBBLESTONE)),
                null);
    }
}
