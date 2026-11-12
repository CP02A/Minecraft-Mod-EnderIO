package com.enderio.core.platform.fabric.injected;

import net.minecraft.world.item.crafting.RecipeMap;

/**
 * Injected into {@code RecipeManager} (Loom interface injection, implemented by {@code RecipeManagerMixin}), so the
 * shared {@code RecipeLookup} compiles and runs unchanged on Fabric. Same signature as the method NeoForge adds
 * ({@code RecipeManager#recipeMap()}); allowed by name in {@code checkInjectedInterfaces} (isolation rule 4), which
 * also checks that no Fabric API module adds a clashing member.
 */
public interface RecipeManagerExtension {
    /**
     * @return the recipes of the current datapack load.
     */
    default RecipeMap recipeMap() {
        throw new AssertionError("Implemented by RecipeManagerMixin");
    }
}
