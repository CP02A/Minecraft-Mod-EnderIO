package com.enderio.core.platform.fabric.client;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Builds a vanilla {@link RecipeMap} from the recipes Fabric synchronized to the client ({@code RecipeMap.create}
 * only takes a holder lookup in 26.x). NeoForge hands out a ready {@code RecipeMap} in {@code RecipesReceivedEvent}.
 */
public final class SyncedRecipeLookup implements HolderLookup<Recipe<?>> {
    private final Map<ResourceKey<Recipe<?>>, Holder.Reference<Recipe<?>>> recipes = new LinkedHashMap<>();

    private SyncedRecipeLookup(Collection<RecipeHolder<?>> holders) {
        for (RecipeHolder<?> holder : holders) {
            recipes.put(holder.id(), new BoundReference(this, holder.id(), holder.value()));
        }
    }

    public static RecipeMap recipeMap(Collection<RecipeHolder<?>> holders) {
        return RecipeMap.create(new SyncedRecipeLookup(holders));
    }

    @Override
    public Stream<Holder.Reference<Recipe<?>>> listElements() {
        return recipes.values().stream();
    }

    @Override
    public Stream<HolderSet.Named<Recipe<?>>> listTags() {
        return Stream.empty();
    }

    @Override
    public Optional<Holder.Reference<Recipe<?>>> get(ResourceKey<Recipe<?>> key) {
        return Optional.ofNullable(recipes.get(key));
    }

    @Override
    public Optional<HolderSet.Named<Recipe<?>>> get(TagKey<Recipe<?>> tag) {
        return Optional.empty();
    }

    /**
     * A stand-alone reference that is bound from the start.
     */
    private static final class BoundReference extends Holder.Reference<Recipe<?>> {
        private final Recipe<?> value;

        private BoundReference(SyncedRecipeLookup owner, ResourceKey<Recipe<?>> key, Recipe<?> value) {
            super(Holder.Reference.Type.STAND_ALONE, owner, key, value);
            this.value = value;
        }

        @Override
        public Recipe<?> value() {
            return value;
        }

        @Override
        public boolean isBound() {
            return true;
        }
    }
}
