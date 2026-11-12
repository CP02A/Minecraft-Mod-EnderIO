package com.enderio.enderio.gametests.content;

import com.enderio.enderio.EnderIO;
import com.enderio.enderio.gametests.util.EnderGameTestHelper;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOCreativeTabs;
import com.enderio.enderio.init.EIOFeatureFlags;
import com.mojang.serialization.Dynamic;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.storage.LevelStorageSource;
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
            // Unflagged block items stay enabled.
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

    @GameTest
    @TestHolder(description = "The farming station is always available, without any experiment: no feature flag, no "
        + "feature pack, in the creative tab and craftable with only vanilla features.")
    public static void farmingStationNeedsNoExperiment(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 1, 1));

        test.onGameTest(EnderGameTestHelper.class, helper -> {
            FeatureFlagSet vanilla = FeatureFlags.VANILLA_SET;
            helper.assertValueEqual(EIOBlocks.FARMING_STATION.get().requiredFeatures(), FeatureFlags.VANILLA_SET,
                "farming station block features");
            helper.assertTrue(EIOBlocks.FARMING_STATION.get().isEnabled(vanilla), "farming station block enabled");
            helper.assertTrue(EIOBlocks.FARMING_STATION.asItem().isEnabled(vanilla), "farming station item enabled");

            // The flag and its pack are gone.
            helper.assertFalse(FeatureFlags.REGISTRY.toNames(FeatureFlags.REGISTRY.allFlags()).contains(EnderIO.rl("farming_station")),
                "enderio:farming_station is still a feature flag");
            var packs = helper.getLevel().getServer().getPackRepository().getAvailableIds();
            helper.assertTrue(packs.stream().noneMatch(id -> id.contains("farming_station")),
                "a farming station feature pack is still registered: " + packs);

            var registries = helper.getLevel().registryAccess();
            CreativeModeTab tab = EIOCreativeTabs.TAB.get();
            tab.buildContents(new CreativeModeTab.ItemDisplayParameters(vanilla, false, registries));
            helper.assertTrue(contains(tab.getDisplayItems(), EIOBlocks.FARMING_STATION),
                "farming station missing from the creative tab without experiments");

            var recipe = helper.getLevel().getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, EnderIO.rl("farming_station")))
                .orElseThrow(() -> new IllegalStateException("recipe enderio:farming_station not loaded"));
            for (RecipeDisplay display : recipe.value().display()) {
                helper.assertTrue(display.isEnabled(vanilla), "farming station recipe hidden without experiments");
            }

            helper.succeed();
        });
    }

    @GameTest
    @TestHolder(description = "A world that had the old farming station experiment enabled keeps its other experiments: "
        + "the retired flag is dropped from level.dat before vanilla reads it.")
    public static void worldWithTheRetiredFarmingStationFlagLoads(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 1, 1));

        test.onGameTest(EnderGameTestHelper.class, helper -> {
            // level.dat of a world created on 1.21.1/26.3 with the farming station and niard experiments.
            CompoundTag levelData = new CompoundTag();
            CompoundTag dataPacks = new CompoundTag();
            ListTag enabledPacks = new ListTag();
            enabledPacks.add(StringTag.valueOf("vanilla"));
            enabledPacks.add(StringTag.valueOf("mod/enderio:data/enderio/datapacks/farming_station"));
            enabledPacks.add(StringTag.valueOf("mod/enderio:data/enderio/datapacks/niard"));
            dataPacks.put("Enabled", enabledPacks);
            dataPacks.put("Disabled", new ListTag());
            levelData.put("DataPacks", dataPacks);
            ListTag features = new ListTag();
            features.add(StringTag.valueOf("minecraft:vanilla"));
            features.add(StringTag.valueOf("enderio:farming_station"));
            features.add(StringTag.valueOf("enderio:niard"));
            levelData.put(WorldDataConfiguration.ENABLED_FEATURES_ID, features);

            // Without the fix vanilla reads enabled_features leniently and falls back to the default flags.
            var unpatched = WorldDataConfiguration.CODEC.parse(new Dynamic<>(NbtOps.INSTANCE, levelData)).getOrThrow();
            helper.assertFalse(unpatched.enabledFeatures().contains(EIOFeatureFlags.NIARD),
                "vanilla keeps niard despite the unknown flag (then this fix is not needed)");

            WorldDataConfiguration config = LevelStorageSource.readDataConfig(new Dynamic<>(NbtOps.INSTANCE, levelData));
            helper.assertTrue(config.enabledFeatures().contains(EIOFeatureFlags.NIARD), "niard experiment kept");
            helper.assertTrue(config.enabledFeatures().contains(FeatureFlags.VANILLA), "vanilla features kept");
            helper.assertTrue(config.dataPacks().getEnabled().contains("mod/enderio:data/enderio/datapacks/niard"),
                "niard pack still selected");

            helper.succeed();
        });
    }

    private static boolean contains(Collection<ItemStack> stacks, ItemLike item) {
        return stacks.stream().anyMatch(stack -> stack.is(item.asItem()));
    }
}
