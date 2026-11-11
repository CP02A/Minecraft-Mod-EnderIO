package com.enderio.core.data.recipe;

import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.advancements.predicates.ItemPredicate;
import net.minecraft.advancements.predicates.MinMaxBounds;
import net.minecraft.advancements.triggers.Criterion;
import net.minecraft.advancements.triggers.EnterBlockTrigger;
import net.minecraft.advancements.triggers.InventoryChangeTrigger;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public abstract class SubRecipeProvider {
    private RecipeOutput currentOutput;

    final void run(RecipeOutput recipeOutput) {
        this.currentOutput = recipeOutput;
        try {
            buildRecipes(recipeOutput);
        } finally {
            this.currentOutput = null;
        }
    }

    protected abstract void buildRecipes(RecipeOutput recipeOutput);

    /**
     * @return the item lookup for the recipes being generated. Only valid during {@link #buildRecipes}.
     */
    protected HolderGetter<Item> items() {
        return Objects.requireNonNull(currentOutput, "Only available while building recipes").lookup(Registries.ITEM);
    }

    /**
     * @return a registry lookup for the recipes being generated. Only valid during {@link #buildRecipes}.
     */
    protected <T> HolderGetter<T> lookup(ResourceKey<? extends Registry<? extends T>> registry) {
        return Objects.requireNonNull(currentOutput, "Only available while building recipes").lookup(registry);
    }

    protected static ResourceKey<Recipe<?>> recipeKey(Identifier id) {
        return ResourceKey.create(Registries.RECIPE, id);
    }

    // region Ingredient helpers (26.x tag ingredients need a registry lookup)

    protected Ingredient tag(TagKey<Item> tag) {
        return Ingredient.of(items().getOrThrow(tag));
    }

    protected SizedIngredient sized(TagKey<Item> tag, int count) {
        return new SizedIngredient(tag(tag), count);
    }

    protected static SizedIngredient sized(ItemLike item, int count) {
        return SizedIngredient.of(item, count);
    }

    protected static SizedIngredient sized(Ingredient ingredient, int count) {
        return new SizedIngredient(ingredient, count);
    }

    protected FluidIngredient fluidTag(TagKey<Fluid> tag) {
        return FluidIngredient.of(this.<Fluid>lookup(Registries.FLUID).getOrThrow(tag));
    }

    protected SizedFluidIngredient sizedFluid(TagKey<Fluid> tag, int amount) {
        return new SizedFluidIngredient(fluidTag(tag), amount);
    }

    protected static SizedFluidIngredient sizedFluid(Fluid fluid, int amount) {
        return SizedFluidIngredient.of(fluid, amount);
    }

    // endregion

    // region Vanilla builder shortcuts (the builders now need the item lookup)

    protected ShapedRecipeBuilder shaped(RecipeCategory category, ItemLike result) {
        return ShapedRecipeBuilder.shaped(items(), category, result);
    }

    protected ShapedRecipeBuilder shaped(RecipeCategory category, ItemLike result, int count) {
        return ShapedRecipeBuilder.shaped(items(), category, result, count);
    }

    // Recipes are generated before item components are bound: results with components must be ItemStackTemplates.
    protected ShapedRecipeBuilder shaped(RecipeCategory category, ItemStackTemplate result) {
        return ShapedRecipeBuilder.shaped(items(), category, result);
    }

    protected ShapelessRecipeBuilder shapeless(RecipeCategory category, ItemLike result) {
        return ShapelessRecipeBuilder.shapeless(items(), category, result);
    }

    protected ShapelessRecipeBuilder shapeless(RecipeCategory category, ItemLike result, int count) {
        return ShapelessRecipeBuilder.shapeless(items(), category, result, count);
    }

    protected ShapelessRecipeBuilder shapeless(RecipeCategory category, ItemStackTemplate result) {
        return ShapelessRecipeBuilder.shapeless(items(), category, result);
    }

    // endregion

    // Helpers copied from RecipeProvider.
    protected static Criterion<EnterBlockTrigger.TriggerInstance> insideOf(Block block) {
        return CriteriaTriggers.ENTER_BLOCK.createCriterion(new EnterBlockTrigger.TriggerInstance(Optional.empty(),
            Optional.of(HolderSet.direct(block.builtInRegistryHolder())), Optional.empty()));
    }

    protected Criterion<InventoryChangeTrigger.TriggerInstance> has(MinMaxBounds.Ints count, ItemLike item) {
        return inventoryTrigger(ItemPredicate.Builder.item().of(items(), item).withCount(count));
    }

    protected Criterion<InventoryChangeTrigger.TriggerInstance> has(ItemLike itemLike) {
        return inventoryTrigger(ItemPredicate.Builder.item().of(items(), itemLike));
    }

    protected Criterion<InventoryChangeTrigger.TriggerInstance> has(TagKey<Item> tag) {
        return inventoryTrigger(ItemPredicate.Builder.item().of(items(), tag));
    }

    protected static Criterion<InventoryChangeTrigger.TriggerInstance> inventoryTrigger(ItemPredicate.Builder... items) {
        return inventoryTrigger(Arrays.stream(items).map(ItemPredicate.Builder::build).toArray(ItemPredicate[]::new));
    }

    protected static Criterion<InventoryChangeTrigger.TriggerInstance> inventoryTrigger(ItemPredicate... predicates) {
        return CriteriaTriggers.INVENTORY_CHANGED.createCriterion(new InventoryChangeTrigger.TriggerInstance(Optional.empty(),
            InventoryChangeTrigger.TriggerInstance.Slots.ANY, List.of(predicates)));
    }
}
