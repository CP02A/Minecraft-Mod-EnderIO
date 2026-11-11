package com.enderio.modded_conduits.common.modules;

import com.enderio.enderio.api.conduits.Conduit;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.worldgen.BootstrapContext;
import net.neoforged.bus.api.IEventBus;

public interface ConduitCommonModule {
    void initialize(IEventBus modEventBus);

    /**
     * Register the module's conduits. Register them with a mod-loaded condition
     * ({@code context.register(key, value, condition)}), as the entries are generated into the enderio namespace.
     */
    void bootstrapConduits(BootstrapContext<Conduit<?, ?>> context);

    /**
     * Build the module's recipes. Registries (items, conduits) are available through {@link RecipeOutput#lookup}.
     */
    void buildRecipes(RecipeOutput recipeOutput);
}
