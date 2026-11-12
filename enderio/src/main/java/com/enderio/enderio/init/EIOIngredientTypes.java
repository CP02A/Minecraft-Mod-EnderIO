package com.enderio.enderio.init;

import com.enderio.core.platform.Services;
import com.enderio.enderio.api.conduits.ConduitIngredient;
import com.enderio.enderio.api.soul.binding.ingredients.AnySoulBindableIngredient;
import com.enderio.enderio.api.soul.binding.ingredients.EmptySoulBindableIngredient;
import com.enderio.enderio.api.soul.binding.ingredients.FilledSoulStorageIngredient;

/**
 * Registers Ender IO's custom ingredient types ({@code enderio:empty_soul_storage}, {@code filled_soul_storage},
 * {@code any_soul_storage}, {@code conduit}) through {@link Services#INGREDIENTS}. Call during mod construction.
 */
public class EIOIngredientTypes {
    public static void register() {
        Services.INGREDIENTS.register(EmptySoulBindableIngredient.TYPE);
        Services.INGREDIENTS.register(FilledSoulStorageIngredient.TYPE);
        Services.INGREDIENTS.register(AnySoulBindableIngredient.TYPE);
        Services.INGREDIENTS.register(ConduitIngredient.TYPE);
    }
}
