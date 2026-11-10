package com.enderio.enderio.foundation;

import com.enderio.core.common.recipes.OutputStack;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import com.enderio.core.common.recipes.EnderRecipe;
import net.minecraft.world.item.crafting.RecipeInput;

import java.util.List;

public interface MachineRecipe<T extends RecipeInput> extends EnderRecipe<T> {
    /**
     * Gets the basic energy cost, irrespective of machine configuration.
     */
    int getBaseEnergyCost();

    /**
     * Get the energy cost of a machine.
     * @param container Container/context. This is the state of the container *after* inputs are taken.
     */
    default int getEnergyCost(T container) {
        return getBaseEnergyCost();
    }

    /**
     * Craft outputs for this recipe.
     * @return An array of item and fluid outputs.
     */
    List<OutputStack> craft(T container, RegistryAccess registryAccess);

    /**
     * Get the results of this machine, for display or verification purposes only.
     * @return
     */
    List<OutputStack> getResultStacks(RegistryAccess registryAccess);

    /**
     * @deprecated Replaced by {@link #craft(T, RegistryAccess)} to support multiple outputs and output types.
     */
    @Deprecated
    @Override
    default ItemStack assemble(T container) {
        return ItemStack.EMPTY;
    }

    /**
     * @deprecated Should use {@link #getResultStacks(RegistryAccess)} instead.
     */
    /**
     * @return the item ingredients of this recipe, used for input caching and slot validation.
     */
    default List<Ingredient> getIngredients() {
        return List.of();
    }

    @Deprecated
    default ItemStack getResultItem(HolderLookup.Provider lookupProvider) {
        return ItemStack.EMPTY;
    }
}
