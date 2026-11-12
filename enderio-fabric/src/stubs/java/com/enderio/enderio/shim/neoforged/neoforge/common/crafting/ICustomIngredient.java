package com.enderio.enderio.shim.neoforged.neoforge.common.crafting;

import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredient;
import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredientSerializer;

/**
 * enderio-fabric compile stub for NeoForge's {@code ICustomIngredient} (temporary, see the plan, section 12): the
 * NeoForge method names on top of Fabric's {@link CustomIngredient}, which already has {@code test}, {@code items},
 * {@code display} and {@code toVanilla}. Ingredients built in code work; NeoForge's JSON key
 * ({@code neoforge:ingredient_type}) is not read on Fabric, so data-driven recipes using them do not load yet.
 * Remove once the shared ingredient decoupling lands.
 */
public interface ICustomIngredient extends CustomIngredient {
    boolean isSimple();

    IngredientType<?> getType();

    @Override
    default boolean requiresTesting() {
        return !isSimple();
    }

    @Override
    default CustomIngredientSerializer<?> getSerializer() {
        return getType();
    }
}
