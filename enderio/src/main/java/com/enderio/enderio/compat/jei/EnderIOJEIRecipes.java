package com.enderio.enderio.compat.jei;

import com.enderio.core.common.recipes.RecipeLookup;
import com.enderio.enderio.compat.jei.helper.FakeGrindingRecipe;
import com.enderio.enderio.compat.jei.util.WrappedEnchanterRecipe;
import com.enderio.enderio.content.fire_crafting.FireCraftingRecipe;
import com.enderio.enderio.content.machines.alloy.AlloySmeltingRecipe;
import com.enderio.enderio.content.machines.obelisks.weather.WeatherChangeRecipe;
import com.enderio.enderio.content.machines.sag_mill.SagMillingRecipe;
import com.enderio.enderio.content.machines.slicer.SlicingRecipe;
import com.enderio.enderio.content.machines.soul_binder.SoulBindingRecipe;
import com.enderio.enderio.content.machines.vat.FermentingRecipe;
import com.enderio.enderio.content.storage.fluid_tank.TankRecipe;
import com.enderio.enderio.foundation.souldata.EngineSoul;
import com.enderio.enderio.init.EIOItems;
import com.enderio.enderio.init.EIORecipes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import java.util.List;

/**
 * Collects recipes for JEI on the client.
 * <p>
 * Since 1.21.2 clients only know the recipe types the server sends during datapack sync, so every type listed
 * here must be registered with {@link RecipeLookup#syncToClients}.
 */
public class EnderIOJEIRecipes {
    private final RecipeLookup recipes;

    public EnderIOJEIRecipes() {
        this.recipes = JEIUtils.recipes();
    }

    public List<RecipeHolder<FireCraftingRecipe>> getAllFireCraftingRecipes() {
        return recipes.getAllRecipesFor(EIORecipes.FIRE_CRAFTING.type().get());
    }

    public List<FakeGrindingRecipe> getAllGrindingRecipes() {
        return List.of(
            new FakeGrindingRecipe(
                new SizedIngredient(Ingredient.of(Items.DEEPSLATE, Items.COBBLED_DEEPSLATE), 1),
                SizedIngredient.of(Items.FLINT, 1),
                new ItemStack(EIOItems.GRAINS_OF_INFINITY.get())),
            new FakeGrindingRecipe(
                SizedIngredient.of(Items.COAL, 3),
                SizedIngredient.of(Items.FLINT, 1),
                new ItemStack(EIOItems.POWDERED_COAL.get()))
        );
    }

    public List<RecipeHolder<AlloySmeltingRecipe>> getAlloySmeltingRecipes() {
        return recipes.getAllRecipesFor(EIORecipes.ALLOY_SMELTING.type().get());
    }

    public List<RecipeHolder<SlicingRecipe>> getSlicingRecipes() {
        return recipes.getAllRecipesFor(EIORecipes.SLICING.type().get());
    }

    public List<RecipeHolder<SoulBindingRecipe>> getSoulBindingRecipes() {
        return recipes.getAllRecipesFor(EIORecipes.SOUL_BINDING.type().get());
    }

    public List<RecipeHolder<TankRecipe>> getTankRecipes() {
        return recipes.getAllRecipesFor(EIORecipes.TANK.type().get());
    }

    public List<WrappedEnchanterRecipe> getEnchanterRecipes() {
        return recipes.getAllRecipesFor(EIORecipes.ENCHANTING.type().get())
                .stream()
                .<WrappedEnchanterRecipe>mapMulti((recipe, consumer) -> {
                    for (int i = 1; i <= recipe.value().enchantment().value().getMaxLevel(); i++) {
                        consumer.accept(new WrappedEnchanterRecipe(recipe, i));
                    }
                })
                .toList();
    }

    public List<RecipeHolder<SagMillingRecipe>> getSagMillingRecipes() {
        return recipes.getAllRecipesFor(EIORecipes.SAG_MILLING.type().get());
    }

    public List<EngineSoul.SoulData> getMobGeneratorRecipes() {
        return EngineSoul.ENGINE.map.values().stream().toList();
    }

    public List<RecipeHolder<FermentingRecipe>> getVATRecipes() {
        return recipes.getAllRecipesFor(EIORecipes.VAT_FERMENTING.type().get());
    }

    public List<RecipeHolder<WeatherChangeRecipe>> getWeatherRecipes() {
        return recipes.getAllRecipesFor(EIORecipes.WEATHER_CHANGE.type().get());
    }
}
