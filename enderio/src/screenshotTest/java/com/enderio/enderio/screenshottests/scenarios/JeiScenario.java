package com.enderio.enderio.screenshottests.scenarios;

import com.enderio.enderio.EnderIO;
import com.enderio.enderio.foundation.block.entity.MachineBlockEntity;
import com.enderio.enderio.foundation.souldata.EngineSoul;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOFluids;
import com.enderio.enderio.init.EIORecipes;
import com.enderio.enderio.content.machines.obelisks.weather.WeatherObeliskBlockEntity;
import com.enderio.enderio.content.machines.vat.VatBlockEntity;
import com.enderio.enderio.content.storage.fluid_tank.FluidTankBlockEntity;
import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.api.ScreenshotScenario;
import com.enderio.enderio.screenshottests.jei.JeiDriver;
import com.enderio.enderio.screenshottests.scene.Scene;
import com.enderio.enderio.screenshottests.scene.Shots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * JEI at runtime: joins the world with JEI loaded and drives it through its runtime API.
 * <ul>
 *     <li>every Ender IO recipe category exists, and its recipe count equals what the server has (by recipe type) and is
 *     at least the number of unconditional recipes datagen writes;</li>
 *     <li>a screenshot of each category's recipe page;</li>
 *     <li>recipe transfer ("+" button) into the alloy smelter (JEI's basic handler), the VAT, the weather obelisk and the
 *     fluid tank (Ender IO's own handlers, which go through {@code MachinePayloadHandler#handleTransferItems}),
 *     checked on the server;</li>
 *     <li>JEI's recipe click areas on those machine screens (clicked through the normal mouse input path) and its ghost
 *     ingredient handlers for machine screens.</li>
 * </ul>
 */
public final class JeiScenario implements ScreenshotScenario {

    /**
     * JEI category (uid path) -> the smallest plausible recipe count: the unconditional recipes in
     * {@code src/generated} (SAG milling has 15 more that need optional ore tags), enchanter recipes (JEI shows one
     * per level), and the soul engine's soul data files.
     */
    private static final Map<String, Integer> CATEGORIES = new LinkedHashMap<>();

    static {
        CATEGORIES.put("alloy_smelting", 43);
        CATEGORIES.put("enchanter", 36);
        CATEGORIES.put("fire_crafting", 2);
        CATEGORIES.put("sagmilling", 71);
        CATEGORIES.put("slicing", 5);
        CATEGORIES.put("soul_binding", 22);
        CATEGORIES.put("soul_engine", 5);
        CATEGORIES.put("tank", 21);
        CATEGORIES.put("vat_fermenting", 10);
        CATEGORIES.put("weather_change", 3);
    }

    private static final int ALLOY_SMELTER_X = -6;
    private static final int VAT_X = -2;
    private static final int OBELISK_X = 2;
    private static final int TANK_X = 6;

    @Override
    public String name() {
        return "jei";
    }

    @Override
    public List<String> screenshots() {
        List<String> names = new ArrayList<>();
        CATEGORIES.keySet().forEach(c -> names.add("jei_" + c));
        names.add("jei_transfer_alloy_smelter");
        names.add("jei_transfer_vat");
        return names;
    }

    @Override
    public void run(ClientTestContext context) {
        context.waitFor(mc -> JeiDriver.isRunning(), 20 * 60, "JEI runtime");

        checkRecipeCounts(context);

        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();
            scene.player().getInventory().clearContent();
        });
        Scene scene = context.computeOnServer(Scene::of);
        Shots.hud(context, false);
        Shots.camera(context, scene.center(0, 1.12, 4), scene.center(0, -1, -4), "creative");

        for (String category : CATEGORIES.keySet()) {
            context.runOnClient(mc -> JeiDriver.showCategory(id(category)));
            context.waitFor(JeiDriver::isRecipesScreenOpen, 100, "JEI recipe screen for " + category);
            // Opening a screen releases the mouse to the window centre, which is over a recipe slot.
            parkMouse(context);
            context.waitTicks(10);
            context.takeScreenshot("jei_" + category);
            Shots.closeScreen(context);
        }

        checkTransfers(context);
    }

    // region Recipe counts

    private static void checkRecipeCounts(ClientTestContext context) {
        Map<String, Integer> expected = context.computeOnServer(JeiScenario::serverRecipeCounts);
        Map<String, Integer> actual = context.computeOnClient(mc -> JeiDriver.recipeCounts(EnderIO.MOD_ID));
        context.info("jei", "JEI categories and recipe counts: " + actual + "; server: " + expected);

        context.check("jei-categories", actual.keySet().equals(CATEGORIES.keySet()),
            "Ender IO JEI categories " + actual.keySet() + ", expected " + CATEGORIES.keySet());
        CATEGORIES.forEach((category, minimum) -> {
            Integer count = actual.get(category);
            Integer server = expected.get(category);
            context.check("jei-" + category, count != null && count.equals(server) && count >= minimum,
                category + ": JEI shows " + count + " recipes, server has " + server + ", datagen has at least " + minimum);
        });
    }

    private static Map<String, Integer> serverRecipeCounts(MinecraftServer server) {
        var recipes = server.getRecipeManager().recipeMap();
        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put("alloy_smelting", count(server, EIORecipes.ALLOY_SMELTING.type().get()));
        counts.put("enchanter", recipes.byType(EIORecipes.ENCHANTING.type().get()).stream()
            .mapToInt(r -> r.value().enchantment().value().getMaxLevel()).sum());
        counts.put("fire_crafting", count(server, EIORecipes.FIRE_CRAFTING.type().get()));
        counts.put("sagmilling", count(server, EIORecipes.SAG_MILLING.type().get()));
        counts.put("slicing", count(server, EIORecipes.SLICING.type().get()));
        counts.put("soul_binding", count(server, EIORecipes.SOUL_BINDING.type().get()));
        counts.put("soul_engine", EngineSoul.ENGINE.map.size());
        counts.put("tank", count(server, EIORecipes.TANK.type().get()));
        counts.put("vat_fermenting", count(server, EIORecipes.VAT_FERMENTING.type().get()));
        counts.put("weather_change", count(server, EIORecipes.WEATHER_CHANGE.type().get()));
        return counts;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static int count(MinecraftServer server, RecipeType<?> type) {
        return server.getRecipeManager().recipeMap().byType((RecipeType) type).size();
    }

    // endregion

    // region Recipe transfer

    private static void checkTransfers(ClientTestContext context) {
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.block(ALLOY_SMELTER_X, 0, 0, EIOBlocks.ALLOY_SMELTER.get(), Direction.SOUTH);
            scene.block(VAT_X, 0, 0, EIOBlocks.VAT.get(), Direction.SOUTH);
            scene.block(OBELISK_X, 0, 0, EIOBlocks.WEATHER_OBELISK.get(), Direction.SOUTH);
            scene.block(TANK_X, 0, 0, EIOBlocks.FLUID_TANK.get(), Direction.SOUTH);

            ((VatBlockEntity) scene.level().getBlockEntity(scene.pos(VAT_X, 0, 0))).getInputTank()
                .setFluid(new FluidStack(EIOFluids.HOOTCH.source().get(), 2000));
            ((WeatherObeliskBlockEntity) scene.level().getBlockEntity(scene.pos(OBELISK_X, 0, 0))).getTank()
                .setFluid(new FluidStack(EIOFluids.CLOUD_SEED.source().get(), 1000));
            ((FluidTankBlockEntity) scene.level().getBlockEntity(scene.pos(TANK_X, 0, 0))).getFluidTank()
                .setFluid(new FluidStack(Fluids.WATER, 4000));

            // Main inventory only: the hotbar stays empty so right clicks open the machines.
            var inventory = scene.player().getInventory();
            inventory.clearContent();
            List<ItemStack> items = List.of(
                new ItemStack(Items.IRON_INGOT, 4), new ItemStack(Items.COAL, 8), new ItemStack(Items.OBSIDIAN, 2),
                new ItemStack(Items.BLAZE_POWDER, 4), new ItemStack(Items.REDSTONE, 4),
                new ItemStack(Items.FIREWORK_ROCKET, 2),
                new ItemStack(Items.WET_SPONGE, 1), new ItemStack(Items.CONCRETE_POWDER.black(), 3));
            for (int i = 0; i < items.size(); i++) {
                inventory.setItem(9 + i, items.get(i));
            }
        });
        context.waitTicks(5);
        Scene scene = context.computeOnServer(Scene::of);

        // Alloy smelter: JEI's basic transfer handler (slot range registered in EnderIOJEI).
        open(context, scene, ALLOY_SMELTER_X);
        transfer(context, "alloy_smelting", "dark_steel_ingot_with_coal", false);
        expectMachine(context, "jei-transfer-alloy_smelter", ALLOY_SMELTER_X,
            Map.of(Items.IRON_INGOT, 1, Items.COAL, 2, Items.OBSIDIAN, 1));
        context.takeScreenshot("jei_transfer_alloy_smelter");
        int ghostHandlers = context.computeOnClient(JeiDriver::ghostIngredientHandlers);
        context.check("jei-ghost-handlers", ghostHandlers >= 2,
            ghostHandlers + " JEI ghost ingredient handlers for the alloy smelter screen (filter + machine ghost slots expected)");
        clickArea(context, "alloy_smelter", 56, 56);

        // VAT: empty reagent slots are filled, then topped up with "max" (shift-click).
        open(context, scene, VAT_X);
        transfer(context, "vat_fermenting", "fermenting/fluid_fire_water_still", false);
        expectMachine(context, "jei-transfer-vat", VAT_X, Map.of(Items.BLAZE_POWDER, 1, Items.REDSTONE, 1));
        transfer(context, "vat_fermenting", "fermenting/fluid_fire_water_still", true);
        expectMachine(context, "jei-transfer-vat-max", VAT_X, Map.of(Items.BLAZE_POWDER, 4, Items.REDSTONE, 4));
        context.takeScreenshot("jei_transfer_vat");
        clickArea(context, "vat", 75, 33);

        open(context, scene, OBELISK_X);
        transfer(context, "weather_change", "rain", false);
        expectMachine(context, "jei-transfer-weather_obelisk", OBELISK_X, Map.of(Items.FIREWORK_ROCKET, 1));
        clickArea(context, "weather_obelisk", 80, 27);

        // Fluid tank: the tank may process the item right away, so accept the input or its result.
        open(context, scene, TANK_X);
        transfer(context, "tank", "tank_empty/sponge", false);
        transfer(context, "tank", "tank_fill/black_concrete", false);
        context.waitTicks(5);
        var tankContents = context.computeOnServer(server -> machineContents(Scene.of(server), TANK_X));
        boolean sponge = tankContents.getOrDefault(Items.WET_SPONGE, 0) + tankContents.getOrDefault(Items.SPONGE, 0) == 1;
        boolean concrete = tankContents.getOrDefault(Items.CONCRETE_POWDER.black(), 0) + tankContents.getOrDefault(Items.CONCRETE.black(), 0) == 1;
        context.check("jei-transfer-fluid_tank", sponge && concrete, "fluid tank holds " + tankContents
            + ", expected one wet sponge (or sponge) and one black concrete powder (or concrete)");
        clickArea(context, "fluid_tank", 62, 24);
    }

    private static void open(ClientTestContext context, Scene scene, int x) {
        Shots.camera(context, scene.center(x, 1.12, 2.5), scene.center(x, 0, 0), "creative");
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
        Shots.openBlockScreen(context, scene.pos(x, 0, 0), Direction.SOUTH);
        parkMouse(context);
    }

    /** Clicks a JEI recipe click area of the open machine screen, expects JEI's recipe screen, then closes everything. */
    private static void clickArea(ClientTestContext context, String machine, int x, int y) {
        String error = context.computeOnClient(mc -> JeiDriver.clickRecipeArea(mc, x, y));
        boolean opened = false;
        if (error == null) {
            try {
                context.waitFor(JeiDriver::isRecipesScreenOpen, 40, "JEI recipe screen");
                opened = true;
            } catch (AssertionError e) {
                error = "clicking did not open JEI's recipe screen";
            }
        }

        context.check("jei-click-area-" + machine, opened, "recipe click area at " + x + "," + y + (opened ? " opens JEI" : ": " + error));
        context.runOnClient(mc -> {
            if (mc.player.containerMenu != mc.player.inventoryMenu) {
                mc.player.closeContainer();
            }

            mc.gui.setScreen(null);
        });
        context.waitFor(mc -> mc.gui.screen() == null, 100, "screens closed");
    }

    private static void transfer(ClientTestContext context, String category, String recipe, boolean maxTransfer) {
        String error = context.computeOnClient(mc -> JeiDriver.transfer(mc, id(category), id(recipe), maxTransfer));
        context.check("jei-transfer-" + category, error == null,
            "transfer of " + recipe + (maxTransfer ? " (max)" : "") + (error == null ? " started" : ": " + error));
        context.waitTicks(5);
    }

    private static void expectMachine(ClientTestContext context, String test, int x, Map<Item, Integer> expected) {
        var contents = context.computeOnServer(server -> machineContents(Scene.of(server), x));
        boolean matches = expected.entrySet().stream().allMatch(e -> Objects.equals(contents.get(e.getKey()), e.getValue()));
        context.check(test, matches, "machine holds " + contents + ", expected " + expected);
    }

    /** Item -> count over the machine's whole inventory, on the server. */
    private static Map<Item, Integer> machineContents(Scene scene, int x) {
        BlockPos pos = scene.pos(x, 0, 0);
        if (!(scene.level().getBlockEntity(pos) instanceof MachineBlockEntity machine)) {
            throw new IllegalStateException("No machine at " + pos);
        }

        Map<Item, Integer> contents = new LinkedHashMap<>();
        var inventory = machine.getInventory();
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                contents.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }

        return contents;
    }

    // endregion

    /** Moves the cursor to the window corner so no tooltip or hover highlight ends up in a screenshot. */
    private static void parkMouse(ClientTestContext context) {
        context.runOnClient(mc -> mc.mouseHandler.onMove(mc.getWindow().handle(), 0, 0, 0, 0));
        context.waitTicks(1);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(EnderIO.MOD_ID, path);
    }
}
