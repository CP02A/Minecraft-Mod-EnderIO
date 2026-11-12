package com.enderio.enderio.gametests.content;

import com.enderio.enderio.EnderIO;
import com.enderio.enderio.gametests.util.EnderGameTestHelper;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOCreativeTabs;
import com.enderio.enderio.init.EIOFeatureFlags;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.level.ItemLike;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.StructureTemplateBuilder;

import java.util.Collection;

@ForEachTest(groups = "content.feature_flags")
public class FeatureFlagItemTests {

    @GameTest
    @TestHolder(description = "The enderface and niard items carry their block's feature flag, as vanilla's block items "
        + "do: with the flag off they are disabled, missing from the creative tab and their recipe is hidden.")
    public static void blockItemsFollowTheirBlocksFeatureFlag(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 1, 1));

        test.onGameTest(EnderGameTestHelper.class, helper -> {
            FeatureFlagSet off = FeatureFlags.VANILLA_SET;
            FeatureFlagSet on = FeatureFlagSet.of(FeatureFlags.VANILLA, EIOFeatureFlags.ENDERFACE, EIOFeatureFlags.NIARD);
            Item enderface = EIOBlocks.ENDERFACE.asItem();
            Item niard = EIOBlocks.NIARD.asItem();

            helper.assertValueEqual(enderface.requiredFeatures(), EIOBlocks.ENDERFACE.get().requiredFeatures(),
                "enderface item features");
            helper.assertValueEqual(niard.requiredFeatures(), EIOBlocks.NIARD.get().requiredFeatures(),
                "niard item features");

            helper.assertFalse(enderface.isEnabled(off), "enderface item enabled with its flag off");
            helper.assertFalse(niard.isEnabled(off), "niard item enabled with its flag off");
            helper.assertTrue(enderface.isEnabled(on), "enderface item disabled with its flag on");
            helper.assertTrue(niard.isEnabled(on), "niard item disabled with its flag on");
            // Unflagged block items stay enabled. The farming station's block has no flag (as in 1.21.1), so neither
            // does its item, although its feature pack exists.
            helper.assertTrue(EIOBlocks.FARMING_STATION.asItem().isEnabled(off), "farming station item enabled");
            helper.assertTrue(EIOBlocks.VAT.asItem().isEnabled(off), "vat item enabled");

            var registries = helper.getLevel().registryAccess();
            CreativeModeTab tab = EIOCreativeTabs.TAB.get();
            tab.buildContents(new CreativeModeTab.ItemDisplayParameters(off, false, registries));
            Collection<ItemStack> offContents = tab.getDisplayItems();
            helper.assertFalse(contains(offContents, enderface), "enderface in the creative tab with its flag off");
            helper.assertFalse(contains(offContents, niard), "niard in the creative tab with its flag off");
            helper.assertTrue(contains(offContents, EIOBlocks.VAT), "vat missing from the creative tab");

            tab.buildContents(new CreativeModeTab.ItemDisplayParameters(on, false, registries));
            Collection<ItemStack> onContents = tab.getDisplayItems();
            helper.assertTrue(contains(onContents, enderface), "enderface missing from the creative tab with its flag on");
            helper.assertTrue(contains(onContents, niard), "niard missing from the creative tab with its flag on");

            // The recipe book (and recipe viewers that follow it) hides recipes whose result is disabled.
            var niardRecipe = helper.getLevel().getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, EnderIO.rl("niard")))
                .orElseThrow(() -> new IllegalStateException("recipe enderio:niard not loaded"));
            var displays = niardRecipe.value().display();
            helper.assertFalse(displays.isEmpty(), "niard recipe has a display");
            for (RecipeDisplay display : displays) {
                helper.assertFalse(display.isEnabled(off), "niard recipe shown with its flag off");
                helper.assertTrue(display.isEnabled(on), "niard recipe hidden with its flag on");
            }

            helper.succeed();
        });
    }

    private static boolean contains(Collection<ItemStack> stacks, ItemLike item) {
        return stacks.stream().anyMatch(stack -> stack.is(item.asItem()));
    }
}
