package com.enderio.modded_conduits.data;

import com.enderio.modded_conduits.common.ModdedConduits;
import net.minecraft.advancements.Advancement;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.world.item.crafting.Recipe;

public class ModConduitRecipeProvider extends RecipeProvider {
    public ModConduitRecipeProvider(BootstrapContext<Recipe<?>> recipeOutput, BootstrapContext<Advancement> advancementOutput) {
        super(recipeOutput, advancementOutput);
    }

    @Override
    protected void buildRecipes() {
        ModdedConduits.executeOnLoadedModules(module -> module.buildRecipes(output));
    }
}
