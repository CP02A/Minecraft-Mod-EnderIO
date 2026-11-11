package com.enderio.core.platform.fabric.mixin;

import com.enderio.core.platform.fabric.injected.RecipeManagerExtension;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Implements {@link RecipeManagerExtension#recipeMap()} (NeoForge's signature, see there).
 */
@Mixin(RecipeManager.class)
abstract class RecipeManagerMixin implements RecipeManagerExtension {
    @Shadow
    @Final
    private RecipeMap recipes;

    @Override
    public RecipeMap recipeMap() {
        return recipes;
    }
}
