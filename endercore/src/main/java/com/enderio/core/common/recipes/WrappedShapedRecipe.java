package com.enderio.core.common.recipes;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.NormalCraftingRecipe;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.function.Function;

/**
 * A shaped recipe that computes its own result, while matching, displaying and serialising as the wrapped shaped recipe.
 */
// Based on https://github.com/mekanism/Mekanism/blob/1.20.4/src/main/java/mekanism/common/recipe/WrappedShapedRecipe.java.
// Thanks to Mekanism
public abstract class WrappedShapedRecipe extends NormalCraftingRecipe {
    private final ShapedRecipe wrapped;

    protected WrappedShapedRecipe(ShapedRecipe wrapped) {
        super(new Recipe.CommonInfo(wrapped.showNotification()),
            new CraftingRecipe.CraftingBookInfo(wrapped.category(), wrapped.group()));
        this.wrapped = wrapped;
    }

    /**
     * Create a serializer that reads and writes the wrapped shaped recipe.
     */
    public static <T extends WrappedShapedRecipe> RecipeSerializer<T> serializer(Function<ShapedRecipe, T> wrapper) {
        return new RecipeSerializer<>(ShapedRecipe.MAP_CODEC.xmap(wrapper, WrappedShapedRecipe::getWrapped),
            ShapedRecipe.STREAM_CODEC.map(wrapper, WrappedShapedRecipe::getWrapped));
    }

    public ShapedRecipe getWrapped() {
        return wrapped;
    }

    @Override
    public abstract ItemStack assemble(CraftingInput inv);

    @Override
    public abstract RecipeSerializer<? extends WrappedShapedRecipe> getSerializer();

    @Override
    public boolean matches(CraftingInput inv, Level level) {
        // Note: We do not override the matches method if it matches ignoring NBT,
        // to ensure that we return the proper value for if there is a match that gives
        // a proper output
        return wrapped.matches(inv, level) && !assemble(inv).isEmpty();
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput inv) {
        return wrapped.getRemainingItems(inv);
    }

    @Override
    protected PlacementInfo createPlacementInfo() {
        return wrapped.placementInfo();
    }

    @Override
    public List<RecipeDisplay> display() {
        return wrapped.display();
    }

    @Override
    public boolean isSpecial() {
        return wrapped.isSpecial();
    }

    public int getWidth() {
        return wrapped.getWidth();
    }

    public int getHeight() {
        return wrapped.getHeight();
    }
}
