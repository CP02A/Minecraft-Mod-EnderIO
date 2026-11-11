package com.enderio.enderio.compat.jei;

import com.enderio.core.common.recipes.RecipeLookup;
import mezz.jei.api.recipe.types.IRecipeHolderType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class JEIUtils {
    public static <T extends Recipe<?>> IRecipeHolderType<T> createRecipeType(String namespace, String path,
            Class<T> recipeClass) {
        return IRecipeHolderType.create(Identifier.fromNamespaceAndPath(namespace, path));
    }

    public static ClientLevel level() {
        return Objects.requireNonNull(Minecraft.getInstance().level, "level must not be null.");
    }

    public static RegistryAccess registryAccess() {
        return level().registryAccess();
    }

    /**
     * Client-side recipes. Recipe types must be registered with {@link RecipeLookup#syncToClients} to appear here.
     */
    public static RecipeLookup recipes() {
        return RecipeLookup.of(level());
    }

    public static Ingredient tag(TagKey<Item> tag) {
        return Ingredient.of(BuiltInRegistries.ITEM.getOrThrow(tag));
    }

    public static List<ItemStack> stacks(Ingredient ingredient) {
        return ingredient.items().map(ItemStack::new).toList();
    }

    public static List<ItemStack> stacks(Optional<Ingredient> ingredient) {
        return ingredient.map(JEIUtils::stacks).orElse(List.of());
    }

    public static List<ItemStack> stacks(SizedIngredient ingredient) {
        return ingredient.ingredient().items().map(item -> new ItemStack(item, ingredient.count())).toList();
    }

    public static List<FluidStack> fluids(SizedFluidIngredient ingredient) {
        return ingredient.ingredient().fluids().stream().map(fluid -> new FluidStack(fluid, ingredient.amount())).toList();
    }
}
