package com.enderio.enderio.datagen.common.recipes;

import com.enderio.enderio.foundation.soul.ShapedEntityStorageRecipe;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.triggers.Criterion;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.data.recipes.RecipeBuilder;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.conditions.ICondition;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.stream.Stream;

/**
 * Builds a shaped recipe and saves it as a {@link ShapedEntityStorageRecipe}.
 * In 26.3 {@link ShapedRecipeBuilder} can no longer be extended (private constructors), so this wraps one.
 */
public class ShapedEntityStorageRecipeBuilder implements RecipeBuilder {

    private final ShapedRecipeBuilder delegate;

    private ShapedEntityStorageRecipeBuilder(ShapedRecipeBuilder delegate) {
        this.delegate = delegate;
    }

    public static ShapedEntityStorageRecipeBuilder shaped(HolderGetter<Item> items, RecipeCategory category,
            ItemLike result) {
        return shaped(items, category, result, 1);
    }

    public static ShapedEntityStorageRecipeBuilder shaped(HolderGetter<Item> items, RecipeCategory category,
            ItemLike result, int count) {
        return new ShapedEntityStorageRecipeBuilder(ShapedRecipeBuilder.shaped(items, category, result, count));
    }

    public ShapedEntityStorageRecipeBuilder define(Character symbol, TagKey<Item> tag) {
        delegate.define(symbol, tag);
        return this;
    }

    public ShapedEntityStorageRecipeBuilder define(Character symbol, ItemLike item) {
        delegate.define(symbol, item);
        return this;
    }

    public ShapedEntityStorageRecipeBuilder define(Character symbol, Ingredient ingredient) {
        delegate.define(symbol, ingredient);
        return this;
    }

    public ShapedEntityStorageRecipeBuilder pattern(String row) {
        delegate.pattern(row);
        return this;
    }

    @Override
    public ShapedEntityStorageRecipeBuilder unlockedBy(String name, Criterion<?> criterion) {
        delegate.unlockedBy(name, criterion);
        return this;
    }

    @Override
    public ShapedEntityStorageRecipeBuilder group(@Nullable String group) {
        delegate.group(group);
        return this;
    }

    public ShapedEntityStorageRecipeBuilder showNotification(boolean showNotification) {
        delegate.showNotification(showNotification);
        return this;
    }

    @Override
    public ResourceKey<Recipe<?>> defaultId() {
        return delegate.defaultId();
    }

    @Override
    public void save(RecipeOutput recipeOutput, ResourceKey<Recipe<?>> recipeId) {
        delegate.save(new RecipeOutput() {
            @Override
            public void accept(ResourceKey<Recipe<?>> id, Recipe<?> recipe, @Nullable AdvancementHolder advancement,
                    ICondition... conditions) {
                if (recipe instanceof ShapedRecipe shapedRecipe) {
                    recipeOutput.accept(id, new ShapedEntityStorageRecipe(shapedRecipe), advancement, conditions);
                }
            }

            @Override
            public Advancement.Builder advancement() {
                return recipeOutput.advancement();
            }

            @Override
            public <S> HolderGetter<S> lookup(ResourceKey<? extends Registry<? extends S>> key) {
                return recipeOutput.lookup(key);
            }

            @Override
            @SuppressWarnings("deprecation")
            public <S> Stream<Holder.Reference<S>> listContextElements(
                    ResourceKey<? extends Registry<? extends S>> key) {
                return recipeOutput.listContextElements(key);
            }

            @Override
            public <S> Optional<HolderLookup<S>> holderLookup(ResourceKey<? extends Registry<? extends S>> registry) {
                return recipeOutput.holderLookup(registry);
            }
        }, recipeId);
    }
}
