package com.enderio.enderio.compat.jei.category;

import com.enderio.enderio.EnderIO;
import com.enderio.enderio.api.soul.Soul;
import com.enderio.enderio.client.content.machines.gui.screen.SoulEngineScreen;
import com.enderio.enderio.compat.jei.JEILang;
import com.enderio.enderio.content.machines.soul_engine.SoulEngineBlockEntity;
import com.enderio.enderio.content.tools.vials.SoulVialItem;
import com.enderio.enderio.foundation.souldata.EngineSoul;
import com.enderio.enderio.init.EIOBlocks;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.types.IRecipeHolderType;
import mezz.jei.api.recipe.types.IRecipeType;
import com.enderio.enderio.compat.jei.util.BackgroundRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SoulEngineCategory extends BackgroundRecipeCategory<EngineSoul.SoulData> {

    public static final IRecipeType<EngineSoul.SoulData> TYPE = IRecipeType.create(EnderIO.MOD_ID, "soul_engine",
            EngineSoul.SoulData.class);
    private final IDrawableStatic background;
    private final IDrawable icon;

    public SoulEngineCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createDrawable(SoulEngineScreen.BG_TEXTURE, 49, 18, 124, 53);
        this.icon = guiHelper.createDrawableItemStack(new ItemStack(EIOBlocks.SOUL_ENGINE.get()));
    }

    @Override
    public IRecipeType<EngineSoul.SoulData> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return JEILang.SOUL_ENGINE_TITLE;
    }

    @Override
    public IDrawable getBackground() {
        return background;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, EngineSoul.SoulData recipe, IFocusGroup focuses) {
        List<FluidStack> list = new ArrayList<>();
        String fluid = recipe.fluid();
        if (fluid.startsWith("#")) { // We have a fluid tag instead
            TagKey<Fluid> tag = TagKey.create(Registries.FLUID, Identifier.parse(fluid.substring(1)));
            BuiltInRegistries.FLUID.getTagOrEmpty(tag)
                    .forEach(f -> list.add(new FluidStack(f, SoulEngineBlockEntity.FLUID_CAPACITY)));
        } else {
            Optional<Holder.Reference<Fluid>> delegate = BuiltInRegistries.FLUID.get(Identifier.parse(fluid));
            delegate.ifPresent(fluidReference -> list
                    .add(new FluidStack(fluidReference.value(), SoulEngineBlockEntity.FLUID_CAPACITY)));
        }

        builder.addSlot(RecipeIngredientRole.INPUT, 31, 3)
                .addIngredients(NeoForgeTypes.FLUID_STACK, list)
                .setFluidRenderer(SoulEngineBlockEntity.FLUID_CAPACITY, false, 16, 47);

        Optional<EntityType<?>> value = BuiltInRegistries.ENTITY_TYPE.getOptional(recipe.entitytype());
        if (value.isPresent()) {
            SpawnEggItem.byId(value.get())
                    .ifPresent(egg -> builder.addInvisibleIngredients(RecipeIngredientRole.INPUT)
                            .addItemStack(new ItemStack(egg)));

            ItemStack stack = SoulVialItem.forSoul(Soul.of(recipe.entitytype()));
            builder.addInvisibleIngredients(RecipeIngredientRole.INPUT).addItemStack(stack);
        }

    }

    @Override
    protected void drawExtras(EngineSoul.SoulData recipe, IRecipeSlotsView recipeSlotsView, GuiGraphicsExtractor guiGraphics,
            double mouseX, double mouseY) {
        BuiltInRegistries.ENTITY_TYPE.getOptional(recipe.entitytype())
                .ifPresent(value -> guiGraphics.text(Minecraft.getInstance().font, value.getDescription(), 50, 5,
                        0xFF404040, false));

        guiGraphics.text(Minecraft.getInstance().font, recipe.tickpermb() + " t/mb", 50, 30, 0xFF404040, false);
        guiGraphics.text(Minecraft.getInstance().font, recipe.powerpermb() + " µI/mb", 50, 40, 0xFF404040, false);

    }
}
