package com.enderio.enderio.datagen.common.recipes;

import com.enderio.core.data.recipe.SubRecipeProvider;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.api.EnderIORegistries;
import com.enderio.enderio.api.conduits.Conduit;
import com.enderio.enderio.api.conduits.ConduitIngredient;
import com.enderio.enderio.content.conduits.ConduitBlockItem;
import com.enderio.enderio.content.machines.painting.PaintingRecipe;
import com.enderio.enderio.foundation.tag.EIOTags;
import com.enderio.enderio.init.EIOConduits;
import com.enderio.enderio.init.EIOItems;
import net.minecraft.advancements.triggers.InventoryChangeTrigger;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.conditions.ModLoadedCondition;

public class ConduitRecipeProvider extends SubRecipeProvider {

    @Override
    protected void buildRecipes(RecipeOutput recipeOutput) {
        // We know that the registries are now available.
        HolderGetter<Conduit<?, ?>> conduitRegistry = lookup(EnderIORegistries.Keys.CONDUIT);

        var itemConduit = conduitRegistry.getOrThrow(EIOConduits.ITEM);
        var energeticItemConduit = conduitRegistry.getOrThrow(EIOConduits.ENERGETIC_ITEM);
        var vibrantItemConduit = conduitRegistry.getOrThrow(EIOConduits.VIBRANT_ITEM);

        var fluidConduit = conduitRegistry.getOrThrow(EIOConduits.FLUID);
        var energeticFluidConduit = conduitRegistry.getOrThrow(EIOConduits.ENERGETIC_FLUID);
        var vibrantFluidConduit = conduitRegistry.getOrThrow(EIOConduits.VIBRANT_FLUID);

        var energyConduit = conduitRegistry.getOrThrow(EIOConduits.ENERGY);
        var energeticEnergyConduit = conduitRegistry.getOrThrow(EIOConduits.ENERGETIC_ENERGY);
        var vibrantEnergyConduit = conduitRegistry.getOrThrow(EIOConduits.VIBRANT_ENERGY);

        var redstoneConduit = conduitRegistry.getOrThrow(EIOConduits.REDSTONE);

        buildFilterRecipes(recipeOutput);
        buildFilterConversionRecipes(recipeOutput);
        buildFilterErasureRecipes(recipeOutput);
        buildFacadeCraftingRecipes(recipeOutput);
        buildFacadePaintingRecipes(recipeOutput);

        shaped(RecipeCategory.BUILDING_BLOCKS, ConduitBlockItem.templateFor(itemConduit, 8))
                .pattern("BBB")
                .pattern("CIC")
                .pattern("BBB")
                .define('B', EIOItems.CONDUIT_BINDER)
                .define('I', EIOTags.Items.INGOTS_PULSATING_ALLOY)
                .define('C', EIOTags.Items.INGOTS_CONDUCTIVE_ALLOY)
                .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
                .save(recipeOutput, recipeKey(EnderIO.rl("item_conduit")));

        shaped(RecipeCategory.BUILDING_BLOCKS, ConduitBlockItem.templateFor(energeticItemConduit, 8))
                .pattern("BBB")
                .pattern("IAI")
                .pattern("BBB")
                .define('B', EIOItems.CONDUIT_BINDER)
                .define('A', EIOTags.Items.INGOTS_PULSATING_ALLOY)
                .define('I', EIOTags.Items.INGOTS_ENERGETIC_ALLOY)
                .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
                .save(recipeOutput, recipeKey(EnderIO.rl("energetic_item_conduit")));

        shaped(RecipeCategory.BUILDING_BLOCKS, ConduitBlockItem.templateFor(energeticItemConduit, 8))
            .pattern("BBB")
            .pattern("ICI")
            .pattern("BBB")
            .define('B', EIOItems.CONDUIT_BINDER)
            .define('I', EIOTags.Items.INGOTS_ENERGETIC_ALLOY)
            .define('C', ConduitIngredient.of(itemConduit))
            .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
            .save(recipeOutput, recipeKey(EnderIO.rl("energetic_item_conduit_upgrade")));

        shaped(RecipeCategory.BUILDING_BLOCKS, ConduitBlockItem.templateFor(vibrantItemConduit, 8))
            .pattern("BBB")
            .pattern("IAI")
            .pattern("BBB")
            .define('B', EIOItems.CONDUIT_BINDER)
            .define('A', EIOTags.Items.INGOTS_PULSATING_ALLOY)
            .define('I', EIOTags.Items.INGOTS_VIBRANT_ALLOY)
            .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
            .save(recipeOutput, recipeKey(EnderIO.rl("vibrant_item_conduit")));

        shaped(RecipeCategory.BUILDING_BLOCKS, ConduitBlockItem.templateFor(vibrantItemConduit, 8))
            .pattern("BBB")
            .pattern("ICI")
            .pattern("BBB")
            .define('B', EIOItems.CONDUIT_BINDER)
            .define('I', EIOTags.Items.INGOTS_VIBRANT_ALLOY)
            .define('C', ConduitIngredient.of(energeticItemConduit))
            .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
            .save(recipeOutput, recipeKey(EnderIO.rl("vibrant_item_conduit_upgrade")));

        shaped(RecipeCategory.BUILDING_BLOCKS, ConduitBlockItem.templateFor(fluidConduit, 8))
                .pattern("BBB")
                .pattern("CGC")
                .pattern("BBB")
                .define('B', EIOItems.CONDUIT_BINDER)
                .define('G', EIOTags.Items.CLEAR_GLASS)
                .define('C', EIOTags.Items.INGOTS_CONDUCTIVE_ALLOY)
                .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
                .save(recipeOutput, recipeKey(EnderIO.rl("fluid_conduit")));

        shaped(RecipeCategory.BUILDING_BLOCKS, ConduitBlockItem.templateFor(energeticFluidConduit, 8))
                .pattern("BBB")
                .pattern("IGI")
                .pattern("BBB")
                .define('B', EIOItems.CONDUIT_BINDER)
                .define('G', EIOTags.Items.FUSED_QUARTZ)
                .define('I', EIOTags.Items.INGOTS_ENERGETIC_ALLOY)
                .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
                .save(recipeOutput, recipeKey(EnderIO.rl("pressurized_fluid_conduit")));

        shaped(RecipeCategory.BUILDING_BLOCKS, ConduitBlockItem.templateFor(energeticFluidConduit, 8))
                .pattern("BBB")
                .pattern("ICI")
                .pattern("BBB")
                .define('B', EIOItems.CONDUIT_BINDER)
                .define('I', EIOTags.Items.INGOTS_ENERGETIC_ALLOY)
                .define('C', ConduitIngredient.of(fluidConduit))
                .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
                .save(recipeOutput, recipeKey(EnderIO.rl("pressurized_fluid_conduit_upgrade")));

        shaped(RecipeCategory.BUILDING_BLOCKS, ConduitBlockItem.templateFor(vibrantFluidConduit, 8))
                .pattern("BBB")
                .pattern("IGI")
                .pattern("BBB")
                .define('B', EIOItems.CONDUIT_BINDER)
                .define('G', EIOTags.Items.FUSED_QUARTZ)
                .define('I', EIOTags.Items.INGOTS_VIBRANT_ALLOY)
                .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
                .save(recipeOutput, recipeKey(EnderIO.rl("ender_fluid")));

        shaped(RecipeCategory.BUILDING_BLOCKS, ConduitBlockItem.templateFor(vibrantFluidConduit, 8))
                .pattern("BBB")
                .pattern("ICI")
                .pattern("BBB")
                .define('B', EIOItems.CONDUIT_BINDER)
                .define('I', EIOTags.Items.INGOTS_VIBRANT_ALLOY)
                .define('C', ConduitIngredient.of(energeticFluidConduit))
                .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
                .save(recipeOutput, recipeKey(EnderIO.rl("ender_fluid_conduit_upgrade")));

        shaped(RecipeCategory.BUILDING_BLOCKS, ConduitBlockItem.templateFor(energyConduit, 8))
                .pattern("BBB")
                .pattern("III")
                .pattern("BBB")
                .define('B', EIOItems.CONDUIT_BINDER)
                .define('I', EIOTags.Items.INGOTS_CONDUCTIVE_ALLOY)
                .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
                .save(recipeOutput, recipeKey(EnderIO.rl("energy_conduit")));

        shaped(RecipeCategory.BUILDING_BLOCKS, ConduitBlockItem.templateFor(energeticEnergyConduit, 8))
                .pattern("BBB")
                .pattern("III")
                .pattern("BBB")
                .define('B', EIOItems.CONDUIT_BINDER)
                .define('I', EIOTags.Items.INGOTS_ENERGETIC_ALLOY)
                .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
                .save(recipeOutput, recipeKey(EnderIO.rl("enhanced_energy_conduit")));

        shaped(RecipeCategory.BUILDING_BLOCKS, ConduitBlockItem.templateFor(energeticEnergyConduit, 8))
                .pattern("BBB")
                .pattern("ICI")
                .pattern("BBB")
                .define('B', EIOItems.CONDUIT_BINDER)
                .define('C', ConduitIngredient.of(energyConduit))
                .define('I', EIOTags.Items.INGOTS_ENERGETIC_ALLOY)
                .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
                .save(recipeOutput, recipeKey(EnderIO.rl("enhanced_energy_conduit_upgrade")));

        shaped(RecipeCategory.BUILDING_BLOCKS, ConduitBlockItem.templateFor(vibrantEnergyConduit, 8))
                .pattern("BBB")
                .pattern("III")
                .pattern("BBB")
                .define('B', EIOItems.CONDUIT_BINDER)
                .define('I', EIOTags.Items.INGOTS_VIBRANT_ALLOY)
                .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
                .save(recipeOutput, recipeKey(EnderIO.rl("ender_energy_conduit")));

        shaped(RecipeCategory.BUILDING_BLOCKS, ConduitBlockItem.templateFor(vibrantEnergyConduit, 8))
                .pattern("BBB")
                .pattern("ICI")
                .pattern("BBB")
                .define('B', EIOItems.CONDUIT_BINDER)
                .define('C', ConduitIngredient.of(energeticEnergyConduit))
                .define('I', EIOTags.Items.INGOTS_VIBRANT_ALLOY)
                .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
                .save(recipeOutput, recipeKey(EnderIO.rl("ender_energy_conduit_upgrade")));

        shaped(RecipeCategory.BUILDING_BLOCKS, ConduitBlockItem.templateFor(redstoneConduit, 8))
                .pattern("BBB")
                .pattern("III")
                .pattern("BBB")
                .define('B', EIOItems.CONDUIT_BINDER)
                .define('I', EIOTags.Items.INGOTS_REDSTONE_ALLOY)
                .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
                .save(recipeOutput, recipeKey(EnderIO.rl("redstone_conduit")));

        shaped(RecipeCategory.MISC, EIOItems.CONDUIT_PROBE)
                .pattern("ARA")
                .pattern("PCP")
                .pattern("RIR")
                .define('P', Tags.Items.GLASS_BLOCKS)
                .define('I', ConduitIngredient.of(itemConduit))
                .define('A', EIOTags.Items.INGOTS_CONDUCTIVE_ALLOY)
                .define('C', Items.COMPARATOR)
                .define('R', ConduitIngredient.of(redstoneConduit))
                .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
                .save(recipeOutput, recipeKey(EnderIO.rl("conduit_probe")));
    }

    private void buildFilterErasureRecipes(RecipeOutput recipeOutput) {
        // List of all filter items to create erasure recipes for
        ItemLike[] filterItems = { EIOItems.OR_FILTER, EIOItems.NOR_FILTER, EIOItems.AND_FILTER,
            EIOItems.NAND_FILTER, EIOItems.XOR_FILTER, EIOItems.XNOR_FILTER, EIOItems.COUNT_FILTER,
            EIOItems.TIMER_FILTER };

        // Create erasure recipe for each filter
        for (ItemLike filter : filterItems) {
            String path = BuiltInRegistries.ITEM.getKey(filter.asItem()).getPath();
            shapeless(RecipeCategory.MISC, filter)
                    .requires(filter)
                    .unlockedBy("has_ingredient", has(filter))
                    .save(recipeOutput, recipeKey(EnderIO.rl(path + "_erasure")));
        }
    }

    private void buildFilterRecipes(RecipeOutput recipeOutput) {
        shaped(RecipeCategory.MISC, EIOItems.NOT_FILTER)
                .define('T', Items.REDSTONE_TORCH)
                .define('B', EIOItems.REDSTONE_FILTER_BASE)
                .define('I', EIOTags.Items.INGOTS_REDSTONE_ALLOY)
                .pattern("TBI")
                .unlockedBy("has_ingredient", has(EIOItems.REDSTONE_FILTER_BASE))
                .save(recipeOutput);

        shaped(RecipeCategory.MISC, EIOItems.OR_FILTER)
                .define('B', EIOItems.REDSTONE_FILTER_BASE)
                .define('I', EIOTags.Items.INGOTS_REDSTONE_ALLOY)
                .pattern(" I ")
                .pattern(" B ")
                .pattern(" I ")
                .unlockedBy("has_ingredient", has(EIOItems.REDSTONE_FILTER_BASE))
                .save(recipeOutput);

        shaped(RecipeCategory.MISC, EIOItems.AND_FILTER)
                .define('B', EIOItems.REDSTONE_FILTER_BASE)
                .define('T', Items.REDSTONE_TORCH)
                .pattern(" T ")
                .pattern(" B ")
                .pattern(" T ")
                .unlockedBy("has_ingredient", has(EIOItems.REDSTONE_FILTER_BASE))
                .save(recipeOutput);

        shaped(RecipeCategory.MISC, EIOItems.XOR_FILTER)
                .define('B', EIOItems.REDSTONE_FILTER_BASE)
                .define('T', Items.REDSTONE_TORCH)
                .define('I', EIOTags.Items.INGOTS_REDSTONE_ALLOY)
                .pattern(" T ")
                .pattern("IBI")
                .pattern(" T ")
                .unlockedBy("has_ingredient", has(EIOItems.REDSTONE_FILTER_BASE))
                .save(recipeOutput);

        shaped(RecipeCategory.MISC, EIOItems.TLATCH_FILTER)
                .define('B', EIOItems.REDSTONE_FILTER_BASE)
                .define('L', Items.LEVER)
                .define('I', EIOTags.Items.INGOTS_REDSTONE_ALLOY)
                .pattern("LBI")
                .unlockedBy("has_ingredient", has(EIOItems.REDSTONE_FILTER_BASE))
                .save(recipeOutput);

        shaped(RecipeCategory.MISC, EIOItems.COUNT_FILTER)
                .define('B', EIOItems.REDSTONE_FILTER_BASE)
                .define('I', EIOTags.Items.INGOTS_REDSTONE_ALLOY)
                .pattern("I  ")
                .pattern("IBI")
                .pattern("I  ")
                .unlockedBy("has_ingredient", has(EIOItems.REDSTONE_FILTER_BASE))
                .save(recipeOutput);

        shaped(RecipeCategory.MISC, EIOItems.SENSOR_FILTER)
                .define('B', EIOItems.REDSTONE_FILTER_BASE)
                .define('I', EIOTags.Items.INGOTS_REDSTONE_ALLOY)
                .define('C', Items.COMPARATOR)
                .pattern("CBI")
                .unlockedBy("has_ingredient", has(EIOItems.REDSTONE_FILTER_BASE))
                .save(recipeOutput);

        shaped(RecipeCategory.MISC, EIOItems.TIMER_FILTER)
                .define('B', EIOItems.REDSTONE_FILTER_BASE)
                .define('I', EIOTags.Items.INGOTS_REDSTONE_ALLOY)
                .define('C', Items.CLOCK)
                .pattern("IBC")
                .unlockedBy("has_ingredient", has(EIOItems.REDSTONE_FILTER_BASE))
                .save(recipeOutput);
    }

    private void buildFilterConversionRecipes(RecipeOutput recipeOutput) {
        shapeless(RecipeCategory.MISC, EIOItems.OR_FILTER)
                .requires(Items.REDSTONE_TORCH)
                .requires(EIOItems.NOR_FILTER)
                .unlockedBy("has_ingredient", has(EIOItems.NOR_FILTER))
                .save(recipeOutput, recipeKey(EnderIO.rl("or_filter_from_nor_filter")));

        shapeless(RecipeCategory.MISC, EIOItems.NOR_FILTER)
                .requires(Items.REDSTONE_TORCH)
                .requires(EIOItems.OR_FILTER)
                .unlockedBy("has_ingredient", has(EIOItems.OR_FILTER))
                .save(recipeOutput, recipeKey(EnderIO.rl("nor_filter_from_or_filter")));

        shapeless(RecipeCategory.MISC, EIOItems.AND_FILTER)
                .requires(Items.REDSTONE_TORCH)
                .requires(EIOItems.NAND_FILTER)
                .unlockedBy("has_ingredient", has(EIOItems.NAND_FILTER))
                .save(recipeOutput, recipeKey(EnderIO.rl("and_filter_from_nand_filter")));

        shapeless(RecipeCategory.MISC, EIOItems.NAND_FILTER)
                .requires(Items.REDSTONE_TORCH)
                .requires(EIOItems.AND_FILTER)
                .unlockedBy("has_ingredient", has(EIOItems.AND_FILTER))
                .save(recipeOutput, recipeKey(EnderIO.rl("nand_filter_from_and_filter")));

        shapeless(RecipeCategory.MISC, EIOItems.XOR_FILTER)
                .requires(Items.REDSTONE_TORCH)
                .requires(EIOItems.XNOR_FILTER)
                .unlockedBy("has_ingredient", has(EIOItems.XNOR_FILTER))
                .save(recipeOutput, recipeKey(EnderIO.rl("xor_filter_from_xnor_filter")));

        shapeless(RecipeCategory.MISC, EIOItems.XNOR_FILTER)
                .requires(Items.REDSTONE_TORCH)
                .requires(EIOItems.XOR_FILTER)
                .unlockedBy("has_ingredient", has(EIOItems.XOR_FILTER))
                .save(recipeOutput, recipeKey(EnderIO.rl("xnor_filter_from_xor_filter")));
    }

    private void buildFacadeCraftingRecipes(RecipeOutput recipeOutput) {
        shaped(RecipeCategory.MISC, EIOItems.CONDUIT_FACADE)
                .pattern("BBB")
                .pattern("B B")
                .pattern("BBB")
                .define('B', EIOItems.CONDUIT_BINDER)
                .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
                .save(recipeOutput);

        shaped(RecipeCategory.MISC, EIOItems.HARDENED_CONDUIT_FACADE)
                .pattern(" O ")
                .pattern("OFO")
                .pattern(" O ")
                .define('O', EIOTags.Items.DUSTS_OBSIDIAN)
                .define('F', EIOItems.CONDUIT_FACADE)
                .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
                .save(recipeOutput);

        shaped(RecipeCategory.MISC, EIOItems.TRANSPARENT_CONDUIT_FACADE)
                .pattern("BBB")
                .pattern("BGB")
                .pattern("BBB")
                .define('B', EIOItems.CONDUIT_BINDER)
                .define('G', EIOTags.Items.CLEAR_GLASS)
                .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
                .save(recipeOutput);

        shapeless(RecipeCategory.MISC, EIOItems.TRANSPARENT_CONDUIT_FACADE)
                .requires(EIOItems.CONDUIT_FACADE)
                .requires(EIOTags.Items.CLEAR_GLASS)
                .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
                .save(recipeOutput, recipeKey(EnderIO.rl("transparent_conduit_facade_from_conduit_facade")));

        shaped(RecipeCategory.MISC, EIOItems.TRANSPARENT_HARDENED_CONDUIT_FACADE)
                .pattern(" O ")
                .pattern("OFO")
                .pattern(" O ")
                .define('O', EIOTags.Items.DUSTS_OBSIDIAN)
                .define('F', EIOItems.TRANSPARENT_CONDUIT_FACADE)
                .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
                .save(recipeOutput);

        shapeless(RecipeCategory.MISC, EIOItems.TRANSPARENT_HARDENED_CONDUIT_FACADE)
                .requires(EIOItems.HARDENED_CONDUIT_FACADE)
                .requires(EIOTags.Items.CLEAR_GLASS)
                .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
                .save(recipeOutput, recipeKey(EnderIO.rl("transparent_hardened_conduit_facade_from_hardened_conduit_facade")));
    }

    private void buildFacadePaintingRecipes(RecipeOutput recipeOutput) {
        paintingRecipe(EIOItems.CONDUIT_FACADE, Ingredient.of(EIOItems.CONDUIT_FACADE), recipeOutput);
        paintingRecipe(EIOItems.HARDENED_CONDUIT_FACADE, Ingredient.of(EIOItems.HARDENED_CONDUIT_FACADE),
                recipeOutput);
        paintingRecipe(EIOItems.TRANSPARENT_CONDUIT_FACADE, Ingredient.of(EIOItems.TRANSPARENT_CONDUIT_FACADE),
                recipeOutput);
        paintingRecipe(EIOItems.TRANSPARENT_HARDENED_CONDUIT_FACADE,
                Ingredient.of(EIOItems.TRANSPARENT_HARDENED_CONDUIT_FACADE), recipeOutput);
    }

    // TODO: I want to have a builder for all EIO recipes in the API.
    protected void paintingRecipe(ItemLike output, Ingredient input, RecipeOutput recipeOutput) {
        recipeOutput.accept(recipeKey(EnderIO.rl("painting/" + BuiltInRegistries.ITEM.getKey(output.asItem()).getPath())),
                new PaintingRecipe(input, new net.minecraft.world.item.ItemStackTemplate(output.asItem())), null,
                new ModLoadedCondition(EnderIO.MOD_ID));
    }

}
