package com.enderio.core.fabric.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.impl.recipe.sync.RecipeSyncImpl;
import net.fabricmc.fabric.impl.recipe.sync.SyncedSerializerAwarePreparedRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/**
 * {@code RecipeLookup.syncToClients} on Fabric. Fabric syncs recipes per serializer: a client lists the serializers it
 * knows while joining (before any datapack sync), and the server indexes recipes by synced serializer when it builds
 * its recipe map. Serializers named in common setup must therefore be registered at startup, not at the first sync.
 * The game test mod names the shapeless serializer, used by its {@code min_count_ingredient} recipe.
 */
public class RecipeSyncGameTests {
    @GameTest
    public void syncedSerializersAreKnownBeforeTheFirstSync(GameTestHelper helper) {
        helper.assertTrue(RecipeSyncImpl.isSynced(ShapelessRecipe.SERIALIZER),
            "shapeless serializer registered for sync at startup (no player has joined yet)");

        var recipes = (SyncedSerializerAwarePreparedRecipe) helper.getLevel().getServer().getRecipeManager().recipeMap();
        var key = ResourceKey.create(Registries.RECIPE,
            Identifier.fromNamespaceAndPath(EnderCoreGameTestMod.MOD_ID, "min_count_ingredient"));
        var synced = recipes.fabric_getRecipesBySyncedSerializer(ShapelessRecipe.SERIALIZER);
        helper.assertTrue(synced != null && synced.stream().anyMatch(holder -> holder.id().equals(key)),
            "the server's recipe map lists " + key.identifier() + " for sync");
        helper.succeed();
    }
}
