package com.enderio.core.platform;

import com.enderio.core.common.recipes.EnderIngredient;
import com.enderio.core.common.recipes.EnderIngredientType;
import net.minecraft.world.item.crafting.Ingredient;
import org.jetbrains.annotations.Nullable;

/**
 * Custom item ingredients ({@link EnderIngredient}).
 * <p>
 * NeoForge: each type becomes an {@code IngredientType} in {@code NeoForgeRegistries.INGREDIENT_TYPES} and each
 * ingredient an {@code ICustomIngredient} wrapper. Fabric: a {@code CustomIngredientSerializer} per type and a
 * {@code CustomIngredient} wrapper; Ender IO's own {@code Ingredient.CODEC} wrapper also reads and writes these types
 * with NeoForge's {@code "neoforge:ingredient_type"} key, so the same recipe JSON works on both loaders.
 */
public interface PlatformIngredients {

    /**
     * Registers an ingredient type. Call during mod construction.
     */
    void register(EnderIngredientType<?> type);

    /**
     * @return a vanilla ingredient delegating to {@code ingredient}. Use {@link EnderIngredient#toVanilla()}.
     */
    Ingredient toVanilla(EnderIngredient ingredient);

    /**
     * @return the Ender IO ingredient behind {@code ingredient}, or null if it is not one.
     */
    @Nullable
    EnderIngredient unwrap(Ingredient ingredient);
}
