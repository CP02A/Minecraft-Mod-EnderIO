package com.enderio.enderio.tests.recipes;

import com.enderio.enderio.EnderIO;
import com.enderio.enderio.init.EIORecipes;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * {@code RecipeMapMixin} adds an alloy smelting copy of every smelting recipe when a {@link RecipeMap} is built. The
 * Fabric client builds its map of synced recipes with {@code RecipeMap.create} as well, from recipes that already
 * contain the server's copies: those must not be added twice (the map builder throws on duplicate keys).
 */
@ExtendWith(EphemeralTestServerProvider.class)
public class SmeltingConversionRecipeMapTests {

    @Test
    public void buildingFromAlreadyConvertedRecipesKeepsOneCopy(MinecraftServer server) {
        RecipeMap serverMap = server.getRecipeManager().recipeMap();

        RecipeHolder<?> smelting = null;
        RecipeHolder<?> converted = null;
        for (var holder : serverMap.byType(RecipeType.SMELTING)) {
            var id = holder.id().identifier();
            var convertedKey = ResourceKey.create(Registries.RECIPE,
                EnderIO.rl("smelting/" + id.getNamespace() + "/" + id.getPath()));
            converted = serverMap.byKey(convertedKey);
            if (converted != null) {
                smelting = holder;
                break;
            }
        }

        Assertions.assertNotNull(smelting, "the server map has converted smelting recipes");
        RecipeHolder<?> smeltingHolder = smelting;
        RecipeHolder<?> convertedHolder = converted;

        // What a Fabric client receives: the smelting recipe and its converted copy.
        RecipeMap clientMap = Assertions.assertDoesNotThrow(
            () -> RecipeMap.create(new ListLookup(List.of(smeltingHolder, convertedHolder))));
        Assertions.assertNotNull(clientMap.byKey(convertedHolder.id()), "converted recipe in the client map");
        Assertions.assertEquals(1,
            clientMap.byType(EIORecipes.ALLOY_SMELTING.type().get()).stream().filter(h -> h.id().equals(convertedHolder.id())).count(),
            "copies of the converted recipe");
    }

    /**
     * A holder lookup over a list of recipes, as the Fabric client's {@code SyncedRecipeLookup}.
     */
    private static final class ListLookup implements HolderLookup<Recipe<?>> {
        private final Map<ResourceKey<Recipe<?>>, Holder.Reference<Recipe<?>>> recipes = new LinkedHashMap<>();

        private ListLookup(Collection<RecipeHolder<?>> holders) {
            for (RecipeHolder<?> holder : holders) {
                recipes.put(holder.id(), new BoundReference(this, holder.id(), holder.value()));
            }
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
    }

    private static final class BoundReference extends Holder.Reference<Recipe<?>> {
        private final Recipe<?> value;

        private BoundReference(ListLookup owner, ResourceKey<Recipe<?>> key, Recipe<?> value) {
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
