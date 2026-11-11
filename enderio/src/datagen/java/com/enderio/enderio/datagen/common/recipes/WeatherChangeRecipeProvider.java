package com.enderio.enderio.datagen.common.recipes;

import com.enderio.core.data.recipe.SubRecipeProvider;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.content.machines.obelisks.weather.WeatherChangeRecipe;
import com.enderio.enderio.init.EIOFluids;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStackTemplate;

public class WeatherChangeRecipeProvider extends SubRecipeProvider {

    @Override
    protected void buildRecipes(RecipeOutput recipeOutput) {
        build(EnderIO.rl("clear"), EIOFluids.LIQUID_SUNSHINE.source().get(), 1000, WeatherChangeRecipe.WeatherMode.CLEAR,
                recipeOutput);
        build(EnderIO.rl("rain"), EIOFluids.CLOUD_SEED.source().get(), 1000, WeatherChangeRecipe.WeatherMode.RAIN,
                recipeOutput);
        build(EnderIO.rl("lightning"), EIOFluids.CLOUD_SEED_CONCENTRATED.source().get(), 1000,
                WeatherChangeRecipe.WeatherMode.LIGHTNING, recipeOutput);

    }

    protected void build(Identifier id, Fluid fluid, int ammount, WeatherChangeRecipe.WeatherMode mode,
            RecipeOutput recipeOutput) {
        build(id, new FluidStackTemplate(fluid, ammount), mode, recipeOutput);
    }

    protected void build(Identifier id, FluidStackTemplate fluid, WeatherChangeRecipe.WeatherMode mode,
            RecipeOutput recipeOutput) {
        recipeOutput.accept(recipeKey(id), new WeatherChangeRecipe(fluid, mode), null);
    }
}
