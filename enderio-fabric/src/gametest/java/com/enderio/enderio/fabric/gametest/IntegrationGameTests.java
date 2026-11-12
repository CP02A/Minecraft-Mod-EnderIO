package com.enderio.enderio.fabric.gametest;

import com.enderio.enderio.compat.curios.CuriosCompat;
import com.enderio.enderio.platform.fabric.compat.FabricAccessorySlots;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.impl.launch.FabricLauncherBase;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ender IO's optional integrations on Fabric (plan section 12, "Integrations"). Run twice:
 * <ul>
 *     <li>{@code runGametest}: none of the mods is present. Ender IO loads, the guarded paths work, and no
 *     integration class was loaded.</li>
 *     <li>{@code runGametest -PwithIntegrations}: JEI, Jade, CC: Tweaked and Trinkets Updated are present. The CC
 *     bundled redstone provider and the Trinkets accessory slots are checked; the Jade plugin must have been loaded
 *     through its entrypoint.</li>
 * </ul>
 * Mod-specific test code lives in separate classes ({@link ComputerCraftTestSupport}, {@link TrinketsTestSupport})
 * that are only loaded when the mod is present; this class names no integration class directly.
 */
public class IntegrationGameTests {
    /** Integration classes per mod id: none of them may be loaded while the mod is absent. */
    private static final Map<String, List<String>> GUARDED_CLASSES = new LinkedHashMap<>();

    static {
        GUARDED_CLASSES.put("computercraft", List.of(
            "com.enderio.enderio.compat.cctweaked.ComputerCraftCompat",
            "com.enderio.enderio.compat.cctweaked.EIOBundledRedstoneProvider"));
        GUARDED_CLASSES.put("jade", List.of(
            "com.enderio.enderio.compat.jade.EIOJadePlugin",
            "com.enderio.enderio.compat.jade.SoulBoundComponentProvider"));
        GUARDED_CLASSES.put("jei", List.of(
            "com.enderio.enderio.compat.jei.EnderIOJEI",
            "com.enderio.enderio.platform.fabric.compat.jei.FabricJeiFluids"));
        GUARDED_CLASSES.put(FabricAccessorySlots.TRINKETS_MOD_ID, List.of(
            "com.enderio.enderio.platform.fabric.compat.trinkets.TrinketsAccessorySlots"));
    }

    // compat.jei is only compiled together with the client packages (enderio-fabric/build.gradle.kts).
    private static final List<String> OPTIONALLY_COMPILED = List.of("com.enderio.enderio.compat.jei.EnderIOJEI");

    private static boolean isLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    @GameTest
    public void integrationClassesOnlyLoadWithTheirMod(GameTestHelper vanilla) {
        EnderTestHelper helper = new EnderTestHelper(vanilla);

        // Go through the guarded accessory path first (wireless charger, travel items and electromagnet call it).
        var accessories = CuriosCompat.getActiveCurios(helper.getPlayer(), null);
        if (accessories.isPresent() != isLoaded(FabricAccessorySlots.TRINKETS_MOD_ID)) {
            throw helper.fail("CuriosCompat.getActiveCurios returned " + accessories + " with Trinkets Updated "
                + (isLoaded(FabricAccessorySlots.TRINKETS_MOD_ID) ? "present" : "absent"));
        }

        ClassLoader loader = IntegrationGameTests.class.getClassLoader();
        List<String> problems = new ArrayList<>();
        for (var entry : GUARDED_CLASSES.entrySet()) {
            boolean modLoaded = isLoaded(entry.getKey());
            for (String className : entry.getValue()) {
                // The class must exist, or this check proves nothing.
                if (loader.getResource(className.replace('.', '/') + ".class") == null) {
                    if (!OPTIONALLY_COMPILED.contains(className)) {
                        problems.add(className + " is missing from the mod");
                    }
                    continue;
                }
                if (!modLoaded && FabricLauncherBase.getLauncher().isClassLoaded(className)) {
                    problems.add(className + " was loaded although " + entry.getKey() + " is absent");
                }
            }
        }

        if (!problems.isEmpty()) {
            throw helper.fail(String.join("; ", problems));
        }
        vanilla.succeed();
    }

    @GameTest(maxTicks = 200)
    public void computerCraftBundledRedstone(GameTestHelper vanilla) {
        if (!isLoaded("computercraft")) {
            vanilla.succeed(); // Covered by the -PwithIntegrations run.
            return;
        }
        ComputerCraftTestSupport.bundledRedstoneFromRedstoneConduit(vanilla);
    }

    @GameTest
    public void trinketsAccessorySlots(GameTestHelper vanilla) {
        if (!isLoaded(FabricAccessorySlots.TRINKETS_MOD_ID)) {
            vanilla.succeed(); // Covered by integrationClassesOnlyLoadWithTheirMod and the -PwithIntegrations run.
            return;
        }
        TrinketsTestSupport.charmSlotHoldsEnderIOItems(vanilla);
    }

    @GameTest
    public void jadePluginRegistered(GameTestHelper vanilla) {
        if (!isLoaded("jade")) {
            vanilla.succeed();
            return;
        }
        // Jade instantiates the "jade" entrypoints on the server too (common registration: soul-bound data provider).
        String plugin = "com.enderio.enderio.compat.jade.EIOJadePlugin";
        if (!FabricLauncherBase.getLauncher().isClassLoaded(plugin)) {
            throw new EnderTestHelper(vanilla).fail(plugin + " was not loaded through Jade's \"jade\" entrypoint");
        }
        vanilla.succeed();
    }
}
