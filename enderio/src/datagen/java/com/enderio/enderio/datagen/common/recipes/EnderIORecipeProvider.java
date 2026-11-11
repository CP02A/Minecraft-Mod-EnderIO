package com.enderio.enderio.datagen.common.recipes;

import com.enderio.core.data.recipe.EnderRecipeProvider;
import com.enderio.enderio.EnderIO;
import net.minecraft.advancements.Advancement;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.world.item.crafting.Recipe;

public class EnderIORecipeProvider extends EnderRecipeProvider {
    public EnderIORecipeProvider(BootstrapContext<Recipe<?>> recipeOutput, BootstrapContext<Advancement> advancementOutput) {
        super(recipeOutput, advancementOutput, EnderIO.MOD_ID);

        addProvider(new AlloyRecipeProvider());
        addProvider(new ArmoryRecipeProvider());
        addProvider(new ConduitRecipeProvider());
        addProvider(new EnchanterRecipeProvider());
        addProvider(new FermentingRecipeProvider());
        addProvider(new FilterRecipeProvider());
        addProvider(new FireCraftingRecipeProvider());
        addProvider(new GlassRecipeProvider());
        addProvider(new ItemRecipeProvider());
        addProvider(new MachineRecipeProvider());
        addProvider(new MaterialRecipeProvider());
        addProvider(new MiscBlockRecipeProvider());
        addProvider(new PaintingRecipeProvider());
        addProvider(new SagMillRecipeProvider());
        addProvider(new SlicingRecipeProvider());
        addProvider(new SoulBindingRecipeProvider());
        addProvider(new TankRecipeProvider());
        addProvider(new WeatherChangeRecipeProvider());
    }
}
