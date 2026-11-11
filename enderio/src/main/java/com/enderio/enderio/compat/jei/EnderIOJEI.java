package com.enderio.enderio.compat.jei;

import com.enderio.core.client.gui.screen.EnderContainerScreen;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.client.content.machines.gui.screen.AlloySmelterScreen;
import com.enderio.enderio.client.content.machines.gui.screen.EnchanterScreen;
import com.enderio.enderio.client.content.machines.gui.screen.FluidTankScreen;
import com.enderio.enderio.client.content.machines.gui.screen.SagMillScreen;
import com.enderio.enderio.client.content.machines.gui.screen.SlicerScreen;
import com.enderio.enderio.client.content.machines.gui.screen.SoulBinderScreen;
import com.enderio.enderio.client.content.machines.gui.screen.VatScreen;
import com.enderio.enderio.client.content.machines.gui.screen.WeatherObeliskScreen;
import com.enderio.enderio.client.content.machines.gui.screen.base.MachineScreen;
import com.enderio.enderio.compat.jei.category.AlloySmeltingCategory;
import com.enderio.enderio.compat.jei.category.EnchanterCategory;
import com.enderio.enderio.compat.jei.category.FireCraftingCategory;
import com.enderio.enderio.compat.jei.category.SagMillCategory;
import com.enderio.enderio.compat.jei.category.SlicingRecipeCategory;
import com.enderio.enderio.compat.jei.category.SoulBindingCategory;
import com.enderio.enderio.compat.jei.category.SoulEngineCategory;
import com.enderio.enderio.compat.jei.category.TankCategory;
import com.enderio.enderio.compat.jei.category.VATCategory;
import com.enderio.enderio.compat.jei.category.WeatherChangeCategory;
import com.enderio.enderio.compat.jei.extension.ShapedEntityStorageCategoryExtension;
import com.enderio.enderio.compat.jei.subtype.ConduitSubtypeInterpreter;
import com.enderio.enderio.compat.jei.subtype.SoulBindableSubtypeInterpreter;
import com.enderio.enderio.compat.jei.transfer.CrafterRecipeTransferHandler;
import com.enderio.enderio.compat.jei.transfer.FluidTankTransferHelper;
import com.enderio.enderio.compat.jei.transfer.VATTransferHelper;
import com.enderio.enderio.compat.jei.transfer.WeatherObeliskTransferHelper;
import com.enderio.enderio.content.broken_spawner.BrokenSpawnerItem;
import com.enderio.enderio.content.enchanter.EnchanterMenu;
import com.enderio.enderio.content.glass.GlassBlocks;
import com.enderio.enderio.content.machines.alloy.AlloySmelterMenu;
import com.enderio.enderio.content.machines.sag_mill.SagMillMenu;
import com.enderio.enderio.content.machines.slicer.SlicerMenu;
import com.enderio.enderio.content.machines.soul_binder.SoulBinderMenu;
import com.enderio.enderio.foundation.soul.ShapedEntityStorageRecipe;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOItems;
import com.enderio.enderio.init.EIOMenus;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.registration.IVanillaCategoryExtensionRegistration;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The Ender IO JEI plugin. Machine categories used to live in a separate plugin
 * ({@code jei_machines_to_merge}, from when machines were a separate mod); they are merged here.
 */
@JeiPlugin
public class EnderIOJEI implements IModPlugin {

    @Override
    public Identifier getPluginUid() {
        return EnderIO.rl("base");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper guiHelper = registration.getJeiHelpers().getGuiHelper();

        registration.addRecipeCategories(new FireCraftingCategory(guiHelper));
        registration.addRecipeCategories(new AlloySmeltingCategory(guiHelper));
        registration.addRecipeCategories(new EnchanterCategory(guiHelper));
        registration.addRecipeCategories(new SagMillCategory(guiHelper));
        registration.addRecipeCategories(new SlicingRecipeCategory(guiHelper));
        registration.addRecipeCategories(new SoulBindingCategory(guiHelper));
        registration.addRecipeCategories(new TankCategory(guiHelper));
        registration.addRecipeCategories(new SoulEngineCategory(guiHelper));
        registration.addRecipeCategories(new VATCategory(guiHelper));
        registration.addRecipeCategories(new WeatherChangeCategory(guiHelper));
    }

    @Override
    public void registerVanillaCategoryExtensions(IVanillaCategoryExtensionRegistration registration) {
        registration.getCraftingCategory()
                .addExtension(ShapedEntityStorageRecipe.class, new ShapedEntityStorageCategoryExtension());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(EIOBlocks.ALLOY_SMELTER.get(), AlloySmeltingCategory.TYPE, RecipeTypes.SMELTING);
        registration.addRecipeCatalyst(EIOBlocks.ENCHANTER.get(), EnchanterCategory.TYPE);
        registration.addRecipeCatalyst(EIOBlocks.SAG_MILL.get(), SagMillCategory.TYPE);
        registration.addRecipeCatalyst(EIOBlocks.SLICE_AND_SPLICE.get(), SlicingRecipeCategory.TYPE);
        registration.addRecipeCatalyst(EIOBlocks.SOUL_BINDER.get(), SoulBindingCategory.TYPE);
        registration.addRecipeCatalyst(EIOBlocks.FLUID_TANK.get(), TankCategory.TYPE);
        registration.addRecipeCatalyst(EIOBlocks.PRESSURIZED_FLUID_TANK.get(), TankCategory.TYPE);
        registration.addRecipeCatalyst(EIOBlocks.SOUL_ENGINE.get(), SoulEngineCategory.TYPE);
        registration.addRecipeCatalyst(EIOBlocks.VAT.get(), VATCategory.TYPE);
        registration.addRecipeCatalyst(EIOBlocks.WEATHER_OBELISK.get(), WeatherChangeCategory.TYPE);
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        EnderIOJEIRecipes recipes = new EnderIOJEIRecipes();
        registration.addRecipes(FireCraftingCategory.TYPE, recipes.getAllFireCraftingRecipes());
        registration.addRecipes(AlloySmeltingCategory.TYPE, recipes.getAlloySmeltingRecipes());
        registration.addRecipes(EnchanterCategory.TYPE, recipes.getEnchanterRecipes());
        registration.addRecipes(SagMillCategory.TYPE, recipes.getSagMillingRecipes());
        registration.addRecipes(SlicingRecipeCategory.TYPE, recipes.getSlicingRecipes());
        registration.addRecipes(SoulBindingCategory.TYPE, recipes.getSoulBindingRecipes());
        registration.addRecipes(TankCategory.TYPE, recipes.getTankRecipes());
        registration.addRecipes(SoulEngineCategory.TYPE, recipes.getMobGeneratorRecipes());
        registration.addRecipes(VATCategory.TYPE, recipes.getVATRecipes());
        registration.addRecipes(WeatherChangeCategory.TYPE, recipes.getWeatherRecipes());

        List<ItemStack> spawners = BrokenSpawnerItem.getPossibleStacks();
        registration.getIngredientManager().removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, spawners);

        List<ItemStack> glasses = new ArrayList<>();
        for (GlassBlocks glass : EIOBlocks.GLASS_BLOCKS.values()) {
            for (var color : glass.COLORS.values()) {
                glasses.add(new ItemStack(color.asItem()));
            }
        }
        registration.getIngredientManager().removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, glasses);
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(AlloySmelterMenu.class, EIOMenus.ALLOY_SMELTER.get(),
                AlloySmeltingCategory.TYPE, AlloySmelterMenu.INPUTS_INDEX, AlloySmelterMenu.INPUT_COUNT,
                AlloySmelterMenu.LAST_INDEX + 1, 36);

        registration.addRecipeTransferHandler(EnchanterMenu.class, EIOMenus.ENCHANTER.get(), EnchanterCategory.TYPE,
                EnchanterMenu.INPUTS_INDEX, EnchanterMenu.INPUT_COUNT, EnchanterMenu.LAST_INDEX + 1, 36);

        registration.addRecipeTransferHandler(SagMillMenu.class, EIOMenus.SAG_MILL.get(), SagMillCategory.TYPE,
                SagMillMenu.INPUTS_INDEX, SagMillMenu.INPUT_COUNT, SagMillMenu.LAST_INDEX + 1, 36);

        registration.addRecipeTransferHandler(SlicerMenu.class, EIOMenus.SLICE_N_SPLICE.get(),
                SlicingRecipeCategory.TYPE, SlicerMenu.INPUTS_INDEX, SlicerMenu.INPUT_COUNT, SlicerMenu.LAST_INDEX + 1,
                36);

        registration.addRecipeTransferHandler(SoulBinderMenu.class, EIOMenus.SOUL_BINDER.get(),
                SoulBindingCategory.TYPE, SoulBinderMenu.INPUTS_INDEX, SoulBinderMenu.INPUT_COUNT,
                SoulBinderMenu.LAST_INDEX + 1, 36);

        registration.addRecipeTransferHandler(new VATTransferHelper(registration.getTransferHelper()), VATCategory.TYPE);

        registration.addRecipeTransferHandler(new CrafterRecipeTransferHandler(registration.getTransferHelper()),
                RecipeTypes.CRAFTING);

        registration.addRecipeTransferHandler(new WeatherObeliskTransferHelper(registration.getTransferHelper()),
                WeatherChangeCategory.TYPE);

        registration.addRecipeTransferHandler(new FluidTankTransferHelper(registration.getTransferHelper()),
                TankCategory.TYPE);
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        var soulBindable = new SoulBindableSubtypeInterpreter();
        registration.registerSubtypeInterpreter(EIOItems.SOUL_VIAL.get(), soulBindable);
        registration.registerSubtypeInterpreter(EIOItems.BROKEN_SPAWNER.get(), soulBindable);
        registration.registerSubtypeInterpreter(EIOItems.CONDUIT.get(), new ConduitSubtypeInterpreter());

        registration.registerSubtypeInterpreter(EIOBlocks.POWERED_SPAWNER.asItem(), soulBindable);
        registration.registerSubtypeInterpreter(EIOBlocks.SOUL_ENGINE.asItem(), soulBindable);

        for (var solarPanel : EIOBlocks.SOLAR_PANELS.values()) {
            registration.registerSubtypeInterpreter(solarPanel.asItem(), soulBindable);
        }
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGhostIngredientHandler(EnderContainerScreen.class, new FilterGhostIngredientHandler());

        registration.addRecipeClickArea(AlloySmelterScreen.class, 56, 56, 14, 14, AlloySmeltingCategory.TYPE);
        registration.addRecipeClickArea(AlloySmelterScreen.class, 104, 56, 14, 14, AlloySmeltingCategory.TYPE);

        // TODO: Where to put Crafter recipe area

        registration.addRecipeClickArea(EnchanterScreen.class, 111, 35, 24, 17, EnchanterCategory.TYPE);

        registration.addRecipeClickArea(FluidTankScreen.class, 62, 24, 15, 10, TankCategory.TYPE);
        registration.addRecipeClickArea(FluidTankScreen.class, 47, 40, 10, 9, TankCategory.TYPE);
        registration.addRecipeClickArea(FluidTankScreen.class, 98, 24, 15, 10, TankCategory.TYPE);
        registration.addRecipeClickArea(FluidTankScreen.class, 119, 40, 10, 9, TankCategory.TYPE);

        // TODO: Painting machine needs a viewer

        registration.addRecipeClickArea(SagMillScreen.class, 80, 47, 16, 24, SagMillCategory.TYPE);
        registration.addRecipeClickArea(SlicerScreen.class, 98, 61, 24, 16, SlicingRecipeCategory.TYPE);
        registration.addRecipeClickArea(SoulBinderScreen.class, 80, 34, 24, 17, SoulBindingCategory.TYPE);
        registration.addRecipeClickArea(VatScreen.class, 75, 33, 28, 30, VATCategory.TYPE);
        registration.addRecipeClickArea(WeatherObeliskScreen.class, 80, 27, 14, 34, WeatherChangeCategory.TYPE);

        registration.addGhostIngredientHandler(MachineScreen.class, new MachinesGhostSlotHandler());
    }
}
