package com.enderio.enderio.fabric.gametest;

import com.enderio.core.common.recipes.RecipeLookup;
import com.enderio.enderio.content.machines.alloy.AlloySmeltingRecipe;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOItems;
import com.enderio.enderio.init.EIORecipes;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/**
 * Ported from Ender IO's {@code AlloySmelterTests} (same bodies, loader-neutral helper): machines process recipes
 * loaded from the generated datapack on Fabric, including recipes converted from vanilla smelting
 * ({@code RecipeMapMixin}).
 */
public class MachineGameTests {

    @GameTest(maxTicks = 200)
    public void alloySmelterAlloyingRecipe(GameTestHelper vanilla) {
        EnderTestHelper helper = new EnderTestHelper(vanilla);
        helper.setBlock(0, 1, 0, EIOBlocks.ALLOY_SMELTER.get());

        int energyToAdd = 10000;
        helper.startSequence()
            .thenExecute(() -> {
                helper.insertIntoContainer(0, 1, 0, EIOItems.OCTADIC_CAPACITOR.get(), 1);
                helper.provideEnergyExact(0, 1, 0, energyToAdd);
            })
            .thenExecute(() -> {
                helper.insertIntoContainer(0, 1, 0, Items.IRON_INGOT, 1);
                helper.insertIntoContainer(0, 1, 0, Items.COAL, 2);
                helper.insertIntoContainer(0, 1, 0, Items.OBSIDIAN, 1);
            })
            .thenExecuteAfter(20, () -> {
                helper.assertContainerHasExactly(0, 1, 0, Items.IRON_INGOT, 0);
                helper.assertContainerHasExactly(0, 1, 0, Items.COAL, 0);
                helper.assertContainerHasExactly(0, 1, 0, Items.OBSIDIAN, 0);
                helper.assertContainerHasExactly(0, 1, 0, EIOItems.DARK_STEEL_INGOT.get(), 2);

                var input = new AlloySmeltingRecipe.Input(List.of(new ItemStack(Items.IRON_INGOT, 1),
                    new ItemStack(Items.COAL, 2), new ItemStack(Items.OBSIDIAN, 1)), 1);
                var recipe = RecipeLookup.of(helper.getLevel())
                    .getRecipeFor(EIORecipes.ALLOY_SMELTING.type().get(), input, helper.getLevel())
                    .orElseThrow();
                helper.assertEnergyStored(0, 1, 0, energyToAdd - recipe.value().energy());
            })
            .thenSucceed();
    }

    @GameTest(maxTicks = 200)
    public void alloySmelterVanillaSmeltingRecipe(GameTestHelper vanilla) {
        EnderTestHelper helper = new EnderTestHelper(vanilla);
        helper.setBlock(0, 1, 0, EIOBlocks.ALLOY_SMELTER.get());

        int energyToAdd = 10000;
        helper.startSequence()
            .thenExecute(() -> {
                helper.insertIntoContainer(0, 1, 0, EIOItems.OCTADIC_CAPACITOR.get(), 1);
                helper.provideEnergyExact(0, 1, 0, energyToAdd);
            })
            .thenExecute(() -> helper.insertIntoContainer(0, 1, 0, Items.RAW_IRON, 3))
            .thenExecuteAfter(20, () -> {
                helper.assertContainerHasExactly(0, 1, 0, Items.RAW_IRON, 0);
                helper.assertContainerHasExactly(0, 1, 0, Items.IRON_INGOT, 3);
            })
            .thenSucceed();
    }
}
