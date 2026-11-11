package com.enderio.enderio.compat.jei.util;

import com.enderio.enderio.compat.jei.JEIUtils;
import com.enderio.enderio.content.enchanter.EnchanterRecipe;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.neoforge.common.Tags;

import java.util.List;

/**
 * One enchanter recipe at a specific enchantment level, for display in JEI.
 */
public class WrappedEnchanterRecipe {
    private final RecipeHolder<EnchanterRecipe> recipe;
    private final int level;

    public WrappedEnchanterRecipe(RecipeHolder<EnchanterRecipe> recipe, int level) {
        this.recipe = recipe;
        this.level = level;
    }

    public Identifier id() {
        Identifier id = recipe.id().identifier();
        return Identifier.fromNamespaceAndPath(id.getNamespace(), id.getPath() + "_" + level);
    }

    public List<ItemStack> getInputs() {
        var input = recipe.value().input();
        return input.ingredient().items().map(item -> new ItemStack(item, input.count() * level)).toList();
    }

    public List<ItemStack> getLapis() {
        int count = recipe.value().getLapisForLevel(level);
        return JEIUtils.tag(Tags.Items.GEMS_LAPIS).items().map(item -> new ItemStack(item, count)).toList();
    }

    public ItemStack getBook() {
        return recipe.value().getBookForLevel(level);
    }

    public int getLevel() {
        return level;
    }

    public Holder<Enchantment> getEnchantment() {
        return recipe.value().enchantment();
    }

    public int getCost() {
        return recipe.value().getXPCostForLevel(level);
    }
}
