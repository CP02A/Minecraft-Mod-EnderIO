package com.enderio.enderio.screenshottests.jei;

import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.runtime.IJeiRuntime;
import mezz.jei.api.runtime.IRecipesGui;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Everything the {@code jei} scenario does with JEI, through JEI's public runtime API ({@link IJeiRuntime}). Every method
 * must run on the client thread. Kept apart from the scenario so no JEI class is loaded unless that scenario runs.
 */
public final class JeiDriver {

    private JeiDriver() {
    }

    public static boolean isRunning() {
        return ScreenshotJeiPlugin.runtime() != null;
    }

    private static IJeiRuntime runtime() {
        IJeiRuntime runtime = ScreenshotJeiPlugin.runtime();
        if (runtime == null) {
            throw new IllegalStateException("JEI runtime is not available");
        }

        return runtime;
    }

    /** Recipe count of every registered (incl. hidden) category in {@code namespace}, by category uid path. */
    public static Map<String, Integer> recipeCounts(String namespace) {
        var recipeManager = runtime().getRecipeManager();
        Map<String, Integer> counts = new TreeMap<>();
        recipeManager.createRecipeCategoryLookup().includeHidden().get()
            .map(IRecipeCategory::getRecipeType)
            .filter(type -> type.getUid().getNamespace().equals(namespace))
            .forEach(type -> counts.put(type.getUid().getPath(),
                (int) recipeManager.createRecipeLookup(type).includeHidden().get().count()));
        return counts;
    }

    /** Opens JEI's recipe screen on one category, as clicking the category tab does. */
    public static void showCategory(Identifier uid) {
        var runtime = runtime();
        var type = runtime.getRecipeManager().getRecipeType(uid)
            .orElseThrow(() -> new IllegalStateException("No JEI recipe type " + uid));
        runtime.getRecipesGui().showTypes(List.of(type));
    }

    public static boolean isRecipesScreenOpen(Minecraft minecraft) {
        return minecraft.gui.screen() instanceof IRecipesGui;
    }

    /**
     * Runs the JEI recipe transfer handler for the open container menu and one recipe, like the "+" button in the
     * recipe screen does.
     *
     * @return {@code null} if the transfer was started, otherwise why not
     */
    public static @Nullable String transfer(Minecraft minecraft, Identifier categoryUid, Identifier recipeId, boolean maxTransfer) {
        var runtime = runtime();
        var recipeManager = runtime.getRecipeManager();
        var type = recipeManager.getRecipeType(categoryUid).orElse(null);
        if (type == null) {
            return "no JEI recipe type " + categoryUid;
        }

        return transfer(minecraft, runtime, recipeManager.getRecipeCategory(type), recipeId, maxTransfer);
    }

    @SuppressWarnings("removal") // Ender IO's handlers implement the (deprecated) plain variant; JEI calls it too.
    private static <R> @Nullable String transfer(Minecraft minecraft, IJeiRuntime runtime, IRecipeCategory<R> category, Identifier recipeId,
                                                 boolean maxTransfer) {
        var recipeManager = runtime.getRecipeManager();
        R recipe = recipeManager.createRecipeLookup(category.getRecipeType()).includeHidden().get()
            .filter(r -> recipeId.equals(category.getIdentifier(r)))
            .findFirst().orElse(null);
        if (recipe == null) {
            return "JEI has no recipe " + recipeId + " in " + category.getRecipeType().getUid();
        }

        var player = minecraft.player;
        if (player == null) {
            return "no player";
        }

        var menu = player.containerMenu;
        var handler = runtime.getRecipeTransferManager().getRecipeTransferHandler(menu, category).orElse(null);
        if (handler == null) {
            return "no transfer handler for " + menu.getClass().getSimpleName() + " and " + category.getRecipeType().getUid();
        }

        var layout = recipeManager.createRecipeLayoutDrawable(category, recipe, runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup())
            .orElse(null);
        if (layout == null) {
            return "could not lay out " + recipeId;
        }

        // Ask first, like JEI does before it enables the button.
        IRecipeTransferError check = handler.transferRecipe(menu, recipe, layout.getRecipeSlotsView(), player, maxTransfer, false);
        if (check != null && check.getType() != IRecipeTransferError.Type.COSMETIC) {
            return "transfer refused: " + check.getType();
        }

        IRecipeTransferError error = handler.transferRecipe(menu, recipe, layout.getRecipeSlotsView(), player, maxTransfer, true);
        if (error != null && error.getType() != IRecipeTransferError.Type.COSMETIC) {
            return "transfer failed: " + error.getType();
        }

        return null;
    }
}
