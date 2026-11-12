package com.enderio.enderio.screenshottests.jei;

import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.runtime.IJeiRuntime;
import mezz.jei.api.runtime.IRecipesGui;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonInfo;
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
     * Clicks the open container screen at {@code (x, y)} relative to its top left corner through the real mouse input
     * path (the way a player clicks a JEI recipe click area).
     *
     * @return {@code null} if JEI has a click area there, otherwise why not; the caller waits for the recipe screen
     */
    public static @Nullable String clickRecipeArea(Minecraft minecraft, int x, int y) {
        if (!(minecraft.gui.screen() instanceof AbstractContainerScreen<?> screen)) {
            return "no container screen open";
        }

        var screenHelper = runtime().getScreenHelper();
        var properties = screenHelper.getGuiProperties(screen).orElse(null);
        if (properties == null) {
            return "JEI has no gui properties for " + screen.getClass().getSimpleName();
        }

        int guiX = properties.guiLeft() + x;
        int guiY = properties.guiTop() + y;
        // JEI looks click areas up with gui-relative coordinates.
        long areas = screenHelper.getGuiClickableArea(screen, x, y).count();
        if (areas == 0) {
            return "no JEI click area at " + x + "," + y + " in " + screen.getClass().getSimpleName();
        }

        var window = minecraft.getWindow();
        double scale = (double) window.getScreenWidth() / window.getGuiScaledWidth();
        double windowX = (guiX + 0.5) * scale;
        double windowY = (guiY + 0.5) * scale;
        minecraft.mouseHandler.onMove(window.handle(), windowX, windowY, 0, 0);
        minecraft.mouseHandler.onButton(window.handle(), new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0), InputConstants.PRESS);
        minecraft.mouseHandler.onButton(window.handle(), new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0), InputConstants.RELEASE);
        return null;
    }

    /** Number of JEI ghost ingredient handlers (drag from the ingredient list into a slot) for the open screen. */
    public static int ghostIngredientHandlers(Minecraft minecraft) {
        var screen = minecraft.gui.screen();
        return screen == null ? 0 : runtime().getScreenHelper().getGhostIngredientHandlers(screen).size();
    }

    /**
     * Asks the open menu's transfer handler about every recipe of a category without transferring, like JEI does for
     * each recipe its recipe screen shows over a machine screen (and for its "craftable" filter). JEI's basic handler
     * logs an ERROR and returns an internal error when its slot checks fail (e.g. it cannot take the items out of a
     * filled input slot), so this must find none.
     *
     * @return {@code "checked <n> recipes"} or the first problems
     */
    public static String checkAllTransfers(Minecraft minecraft, Identifier categoryUid, List<String> problems) {
        var runtime = runtime();
        var recipeManager = runtime.getRecipeManager();
        var type = recipeManager.getRecipeType(categoryUid).orElse(null);
        if (type == null) {
            problems.add("no JEI recipe type " + categoryUid);
            return "";
        }

        return checkAllTransfers(minecraft, runtime, recipeManager.getRecipeCategory(type), problems);
    }

    @SuppressWarnings("removal")
    private static <R> String checkAllTransfers(Minecraft minecraft, IJeiRuntime runtime, IRecipeCategory<R> category, List<String> problems) {
        var recipeManager = runtime.getRecipeManager();
        var player = minecraft.player;
        var menu = player.containerMenu;
        var handler = runtime.getRecipeTransferManager().getRecipeTransferHandler(menu, category).orElse(null);
        if (handler == null) {
            problems.add("no transfer handler for " + menu.getClass().getSimpleName() + " and " + category.getRecipeType().getUid());
            return "";
        }

        var focus = runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup();
        List<R> recipes = recipeManager.createRecipeLookup(category.getRecipeType()).get().toList();
        int checked = 0;
        for (R recipe : recipes) {
            var layout = recipeManager.createRecipeLayoutDrawable(category, recipe, focus).orElse(null);
            if (layout == null) {
                continue;
            }

            checked++;
            IRecipeTransferError error;
            try {
                error = handler.transferRecipe(menu, recipe, layout.getRecipeSlotsView(), player, false, false);
            } catch (RuntimeException e) {
                problems.add(category.getIdentifier(recipe) + ": " + e);
                continue;
            }

            if (error != null && error.getType() == IRecipeTransferError.Type.INTERNAL && problems.size() < 5) {
                problems.add(category.getIdentifier(recipe) + ": internal transfer error");
            }
        }

        return "asked the " + menu.getClass().getSimpleName() + " handler about " + checked + " " + category.getRecipeType().getUid() + " recipes";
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
