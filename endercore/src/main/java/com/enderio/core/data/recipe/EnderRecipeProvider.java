package com.enderio.core.data.recipe;

import net.minecraft.advancements.Advancement;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.world.item.crafting.Recipe;

import java.util.ArrayList;
import java.util.List;

/**
 * A recipe provider made of several {@link SubRecipeProvider}s.
 * Register with {@link net.minecraft.data.recipes.RecipeProvider#asBootstrap}.
 */
public abstract class EnderRecipeProvider extends net.minecraft.data.recipes.RecipeProvider {

    private final List<SubRecipeProvider> subRecipeProviders = new ArrayList<>();

    protected EnderRecipeProvider(BootstrapContext<Recipe<?>> recipeOutput, BootstrapContext<Advancement> advancementOutput,
        String modId) {
        super(recipeOutput, advancementOutput, modId);
    }

    @Override
    protected void buildRecipes() {
        for (var provider : subRecipeProviders) {
            provider.run(output);
        }
    }

    protected void addProvider(SubRecipeProvider provider) {
        subRecipeProviders.add(provider);
    }
}
