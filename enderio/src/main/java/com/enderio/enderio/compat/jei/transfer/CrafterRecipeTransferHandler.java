package com.enderio.enderio.compat.jei.transfer;

import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import com.enderio.enderio.content.storage.crafter.CrafterMenu;
import com.enderio.enderio.foundation.network.packets.ServerboundUpdateCrafterTemplatePacket;
import com.enderio.enderio.init.EIOMenus;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.types.IRecipeHolderType;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CrafterRecipeTransferHandler implements IRecipeTransferHandler<CrafterMenu, RecipeHolder<CraftingRecipe>> {

    private static final Component CRAFTER_UNSUPPORTED = Component.translatable("jei.tooltip.error.recipe.transfer.missing");

    private final IRecipeTransferHandlerHelper handlerHelper;

    public CrafterRecipeTransferHandler(IRecipeTransferHandlerHelper handlerHelper) {
        this.handlerHelper = handlerHelper;
    }

    @Override
    public Class<? extends CrafterMenu> getContainerClass() {
        return CrafterMenu.class;
    }

    @Override
    public Optional<MenuType<CrafterMenu>> getMenuType() {
        return Optional.of(EIOMenus.CRAFTER.get());
    }

    @Override
    public IRecipeHolderType<CraftingRecipe> getRecipeType() {
        return RecipeTypes.CRAFTING;
    }

    @Override
    public @Nullable IRecipeTransferError transferRecipe(CrafterMenu container, RecipeHolder<CraftingRecipe> recipe,
            IRecipeSlotsView recipeSlots, Player player, boolean maxTransfer, boolean doTransfer) {

        List<ItemStack> placedStacks = new ArrayList<>();
        if (recipe.value() instanceof ShapedRecipe shapedRecipe) {
            var ingredients = shapedRecipe.getIngredients();
            // Order matters, this makes indices go in 1,2,3 order.
            for (int y = 0; y < 3; y++) {
                for (int x = 0; x < 3; x++) {
                    int ingredientIndex = x + y * shapedRecipe.getWidth();

                    if (x >= shapedRecipe.getWidth() || y >= shapedRecipe.getHeight()) {
                        placedStacks.add(ItemStack.EMPTY);
                        continue;
                    }

                    var ingredient = ingredients.get(ingredientIndex);

                    placedStacks.add(ingredient.map(i -> getIngredientItem(player, i)).orElse(ItemStack.EMPTY));
                }
            }
        } else if (recipe.value() instanceof ShapelessRecipe shapelessRecipe) {
            var ingredients = shapelessRecipe.placementInfo().ingredients();
            // order still matters
            for (int y = 0; y < 3; y++) {
                for (int x = 0; x < 3; x++) {
                    int ingredientIndex = x + y * 3;

                    if (ingredientIndex < ingredients.size()) {
                        placedStacks.add(getIngredientItem(player, ingredients.get(ingredientIndex)));
                    } else {
                        placedStacks.add(ItemStack.EMPTY);
                    }
                }
            }
        } else {
            // Any other crafting recipe (transmute, special recipes): use what JEI shows in its 3x3 grid. JEI asks every
            // recipe of the crafting category while its recipe screen is open over the crafter, so this must not log.
            List<IRecipeSlotView> inputs = recipeSlots.getSlotViews(RecipeIngredientRole.INPUT);
            if (inputs.size() != 9) {
                return handlerHelper.createUserErrorWithTooltip(CRAFTER_UNSUPPORTED);
            }

            for (IRecipeSlotView input : inputs) {
                placedStacks.add(getIngredientItem(player, input.getItemStacks().toList()));
            }
        }

        if (doTransfer) {
            ClientPacketDistributor.sendToServer(new ServerboundUpdateCrafterTemplatePacket(placedStacks));
        }

        return null;
    }

    private ItemStack getIngredientItem(Player player, List<ItemStack> shown) {
        for (var item : player.getInventory().getNonEquipmentItems()) {
            for (ItemStack candidate : shown) {
                if (ItemStack.isSameItemSameComponents(item, candidate)) {
                    return item.copyWithCount(1);
                }
            }
        }

        return shown.isEmpty() ? ItemStack.EMPTY : shown.getFirst().copyWithCount(1);
    }

    private ItemStack getIngredientItem(Player player, Ingredient ingredient) {
        for (var item : player.getInventory().getNonEquipmentItems()) {
            if (ingredient.test(item)) {
                return new ItemStack(item.typeHolder(), 1);
            }
        }

        return ingredient.items().findFirst().map(ItemStack::new).orElse(ItemStack.EMPTY);
    }
}
