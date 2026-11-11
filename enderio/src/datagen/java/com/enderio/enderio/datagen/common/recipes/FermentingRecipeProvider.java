package com.enderio.enderio.datagen.common.recipes;

import com.enderio.core.data.recipe.SubRecipeProvider;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.content.machines.vat.FermentingRecipe;
import com.enderio.enderio.foundation.tag.EIOTags;
import com.enderio.enderio.init.EIOFluids;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.fluids.FluidStackTemplate;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

public class FermentingRecipeProvider extends SubRecipeProvider {

    @Override
    protected void buildRecipes(RecipeOutput recipeOutput) {
        build(new FluidStackTemplate(EIOFluids.HOOTCH.source().get(), 250), sizedFluid(FluidTags.WATER, 1000),
            EIOTags.Items.SEEDS, EIOTags.Items.CROPS, 200, recipeOutput);
        build(new FluidStackTemplate(EIOFluids.ROCKET_FUEL.source().get(), 1000),
                sizedFluid(EIOFluids.HOOTCH.source().get(), 1000), EIOTags.Items.EXPLOSIVES,
                Tags.Items.DUSTS_REDSTONE, 400, recipeOutput);
        build(new FluidStackTemplate(EIOFluids.NUTRIENT_DISTILLATION.source().get(), 250),
                sizedFluid(FluidTags.WATER, 1000), EIOTags.Items.MEAT, EIOTags.Items.CROPS, 200,
                recipeOutput);
        build(new FluidStackTemplate(EIOFluids.FIRE_WATER.source().get(), 1000),
                sizedFluid(EIOFluids.HOOTCH.source().get(), 1000), EIOTags.Items.BLAZE_POWDER,
                Tags.Items.DUSTS_REDSTONE, 400, recipeOutput);
        build(new FluidStackTemplate(EIOFluids.LIQUID_SUNSHINE.source().get(), 1000),
                sizedFluid(FluidTags.WATER, 1000), EIOTags.Items.NATURAL_LIGHTS,
            EIOTags.Items.SUNFLOWER, 200, recipeOutput);
        build(new FluidStackTemplate(EIOFluids.LIQUID_DARKNESS.source().get(), 1000),
                sizedFluid(EIOFluids.LIQUID_SUNSHINE.source().get(), 500), EIOTags.Items.AMETHYST,
                EIOTags.Items.DUSTS_OBSIDIAN, 600, recipeOutput);
        build(new FluidStackTemplate(EIOFluids.CLOUD_SEED.source().get(), 1000), sizedFluid(FluidTags.WATER, 1000),
            EIOTags.Items.PRISMARINE, EIOTags.Items.CLOUD_COLD, 400, recipeOutput);
        build(new FluidStackTemplate(EIOFluids.CLOUD_SEED_CONCENTRATED.source().get(), 500),
                sizedFluid(EIOFluids.CLOUD_SEED.source().get(), 1000),
            EIOTags.Items.LIGHTNING_ROD, EIOTags.Items.WIND_CHARGES, 600, recipeOutput);
        build(new FluidStackTemplate(EIOFluids.DEW_OF_THE_VOID.source().get(), 1000),
            sizedFluid(EIOFluids.NUTRIENT_DISTILLATION.source().get(), 4000),
            EIOTags.Items.DUSTS_GRAINS_OF_PIZEALLITY, EIOTags.Items.DUSTS_GRAINS_OF_THE_END, 400, recipeOutput);
        build(new FluidStackTemplate(EIOFluids.VAPOR_OF_LEVITY.source().get(), 1000),
            sizedFluid(EIOFluids.DEW_OF_THE_VOID.source().get(), 1000),
            EIOTags.Items.DUSTS_GRAINS_OF_PIZEALLITY, EIOTags.Items.DUSTS_GRAINS_OF_PRESCIENCE, 400, recipeOutput);
    }

    protected void build(FluidStackTemplate output, SizedFluidIngredient input, TagKey<Item> firstReagent,
            TagKey<Item> secondReagent, int ticks, RecipeOutput recipeOutput) {
        recipeOutput.accept(recipeKey(EnderIO.rl("fermenting/" + BuiltInRegistries.FLUID.getKey(output.fluid().value()).getPath())),
                new FermentingRecipe(input, firstReagent, secondReagent, output, ticks), null);
    }
}
