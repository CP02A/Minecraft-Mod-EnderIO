package com.enderio.enderio.shim.neoforged.neoforge.registries;

import com.enderio.enderio.shim.neoforged.neoforge.common.crafting.IngredientType;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

/**
 * enderio-fabric compile stub for the one NeoForge registry key shared code still uses ({@code EIOIngredientTypes}).
 * The key only marks that deferred register: the Fabric entry point never creates a registry for it and registers
 * the ingredient types with Fabric API instead (isolation rule 3: nothing under {@code neoforge:}).
 */
public final class NeoForgeRegistries {
    private NeoForgeRegistries() {
    }

    public static final class Keys {
        public static final ResourceKey<Registry<IngredientType<?>>> INGREDIENT_TYPES =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath("enderio", "fabric_stub/ingredient_types"));

        private Keys() {
        }
    }
}
