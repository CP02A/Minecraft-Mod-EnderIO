package com.enderio.enderio.compat.jei.util;

import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * JEI 20+ removed {@code IRecipeCategory#getBackground()} and {@code getTooltipStrings}.
 * This base keeps our background-texture categories working: the size comes from the background,
 * which is drawn before {@link #drawExtras}.
 */
public abstract class BackgroundRecipeCategory<T> implements IRecipeCategory<T> {

    public abstract IDrawable getBackground();

    @Override
    public int getWidth() {
        return getBackground().getWidth();
    }

    @Override
    public int getHeight() {
        return getBackground().getHeight();
    }

    @Override
    public final void draw(T recipe, IRecipeSlotsView recipeSlotsView, GuiGraphicsExtractor guiGraphics, double mouseX,
            double mouseY) {
        getBackground().draw(guiGraphics);
        drawExtras(recipe, recipeSlotsView, guiGraphics, mouseX, mouseY);
    }

    protected void drawExtras(T recipe, IRecipeSlotsView recipeSlotsView, GuiGraphicsExtractor guiGraphics,
            double mouseX, double mouseY) {
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, T recipe, IRecipeSlotsView recipeSlotsView, double mouseX,
            double mouseY) {
        tooltip.addAll(getTooltipStrings(recipe, recipeSlotsView, mouseX, mouseY));
    }

    protected List<Component> getTooltipStrings(T recipe, IRecipeSlotsView recipeSlotsView, double mouseX,
            double mouseY) {
        return List.of();
    }
}
