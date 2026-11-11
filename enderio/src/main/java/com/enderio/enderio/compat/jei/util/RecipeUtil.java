package com.enderio.enderio.compat.jei.util;

import com.enderio.core.common.recipes.OutputStack;
import com.enderio.enderio.compat.jei.JEIUtils;
import com.enderio.enderio.foundation.MachineRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.List;

public class RecipeUtil {
    public static <T extends MachineRecipe<?>> List<OutputStack> getResultStacks(RecipeHolder<T> recipe) {
        return getResultStacks(recipe.value());
    }

    public static List<OutputStack> getResultStacks(MachineRecipe<?> recipe) {
        return recipe.getResultStacks(JEIUtils.registryAccess());
    }
}
