package com.enderio.core.fabric.gametest;

import com.enderio.core.EnderCore;
import com.enderio.core.platform.Services;
import com.enderio.core.platform.fabric.NetworkVersionCheck;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;

import java.util.Map;

/**
 * The parts of the Fabric platform services that NeoForge does natively: menu feature flags and payload versions.
 */
public class PlatformServiceGameTests {

    @GameTest
    public void menuTypesKeepTheirFeatureFlags(GameTestHelper helper) {
        FeatureFlagSet flags = FeatureFlagSet.of(FeatureFlags.VANILLA, FeatureFlags.REDSTONE_EXPERIMENTS);
        MenuType<ChestMenu> flagged = Services.MENUS.createMenuType(
            (id, inventory, data) -> ChestMenu.threeRows(id, inventory), flags);
        helper.assertValueEqual(flagged.requiredFeatures(), flags, "required features");

        MenuType<ChestMenu> plain = Services.MENUS.createMenuType((id, inventory, data) -> ChestMenu.threeRows(id, inventory));
        helper.assertValueEqual(plain.requiredFeatures(), FeatureFlags.VANILLA_SET, "default features");
        helper.succeed();
    }

    @GameTest
    public void payloadVersionsAreRecorded(GameTestHelper helper) {
        helper.assertValueEqual(NetworkVersionCheck.versions().get(EnderCore.MOD_ID), "1.0",
            "endercore network version (CoreNetwork.PROTOCOL_VERSION)");
        helper.assertTrue(NetworkVersionCheck.mismatches(Map.of("a", "1"), Map.of("a", "1")).isEmpty(), "same versions");
        helper.assertValueEqual(NetworkVersionCheck.mismatches(Map.of("a", "1", "b", "1"), Map.of("a", "2")),
            java.util.List.of("a (server 1, client 2)", "b (server 1, client missing)"), "mismatches");
        helper.succeed();
    }
}
