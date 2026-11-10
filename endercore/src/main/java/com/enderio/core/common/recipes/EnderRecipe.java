package com.enderio.core.common.recipes;

import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeInput;

/**
 * Base for recipes that are processed by Ender IO's own machines and blocks, rather than the vanilla recipe book.
 * These recipes have no recipe book displays, so the recipe book related members are never queried by vanilla.
 */
public interface EnderRecipe<T extends RecipeInput> extends Recipe<T> {
    @Override
    default boolean isSpecial() {
        return true;
    }

    @Override
    default boolean showNotification() {
        return false;
    }

    @Override
    default String group() {
        return "";
    }

    @Override
    default PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    @SuppressWarnings("DataFlowIssue")
    default RecipeBookCategory recipeBookCategory() {
        // Only used when building recipe book entries from display(), which is always empty for these recipes.
        return null;
    }
}
