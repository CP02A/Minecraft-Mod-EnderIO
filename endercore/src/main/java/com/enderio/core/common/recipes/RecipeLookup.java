package com.enderio.core.common.recipes;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * Side-aware recipe access.
 * <p>
 * Since 1.21.2 clients no longer receive the full recipe list. Servers read the recipe manager directly, and clients
 * only see the recipe types registered with {@link #syncToClients}, which are sent during datapack sync.
 */
public final class RecipeLookup {
    private static final Set<RecipeType<?>> CLIENT_SYNCED_TYPES = new CopyOnWriteArraySet<>();
    private static final Set<RecipeSerializer<?>> CLIENT_SYNCED_SERIALIZERS = new CopyOnWriteArraySet<>();
    private static volatile RecipeMap clientRecipes = RecipeMap.EMPTY;

    private final RecipeMap recipes;

    private RecipeLookup(RecipeMap recipes) {
        this.recipes = recipes;
    }

    public static RecipeLookup of(Level level) {
        if (level instanceof ServerLevel serverLevel) {
            return new RecipeLookup(serverLevel.recipeAccess().recipeMap());
        }

        return new RecipeLookup(clientRecipes);
    }

    public static RecipeLookup of(RecipeMap recipes) {
        return new RecipeLookup(recipes);
    }

    /**
     * Request that recipes of these types are sent to clients.
     */
    public static void syncToClients(RecipeType<?>... types) {
        CLIENT_SYNCED_TYPES.addAll(List.of(types));
    }

    public static Set<RecipeType<?>> clientSyncedTypes() {
        return Set.copyOf(CLIENT_SYNCED_TYPES);
    }

    /**
     * Name the serializers of the recipes registered with {@link #syncToClients}. Call it during common setup, on both
     * sides. Fabric syncs recipes per serializer, and both the client (when it joins a server) and the server (when it
     * builds its recipe map) need to know them before any world is loaded; NeoForge syncs per type and ignores this.
     */
    public static void syncSerializersToClients(RecipeSerializer<?>... serializers) {
        CLIENT_SYNCED_SERIALIZERS.addAll(List.of(serializers));
    }

    public static Set<RecipeSerializer<?>> clientSyncedSerializers() {
        return Set.copyOf(CLIENT_SYNCED_SERIALIZERS);
    }

    /**
     * Called on the client when recipes are received from the server.
     */
    public static void setClientRecipes(RecipeMap recipes) {
        clientRecipes = recipes;
    }

    public RecipeMap recipeMap() {
        return recipes;
    }

    public Optional<RecipeHolder<?>> byKey(ResourceKey<Recipe<?>> id) {
        return Optional.ofNullable(recipes.byKey(id));
    }

    public Optional<RecipeHolder<?>> byKey(Identifier id) {
        return byKey(ResourceKey.create(Registries.RECIPE, id));
    }

    public <I extends RecipeInput, T extends Recipe<I>> Optional<RecipeHolder<T>> getRecipeFor(RecipeType<T> type, I input, Level level) {
        return recipes.getRecipesFor(type, input, level).findFirst();
    }

    public <I extends RecipeInput, T extends Recipe<I>> List<RecipeHolder<T>> getRecipesFor(RecipeType<T> type, I input, Level level) {
        return recipes.getRecipesFor(type, input, level).toList();
    }

    public <I extends RecipeInput, T extends Recipe<I>> List<RecipeHolder<T>> getAllRecipesFor(RecipeType<T> type) {
        return List.copyOf(recipes.byType(type));
    }
}
