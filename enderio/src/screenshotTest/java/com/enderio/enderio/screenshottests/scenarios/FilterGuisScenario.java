package com.enderio.enderio.screenshottests.scenarios;

import com.enderio.enderio.content.filters.fluid.EnderFluidFilter;
import com.enderio.enderio.content.filters.item.general.DamageFilterMode;
import com.enderio.enderio.content.filters.item.general.EnderItemFilter;
import com.enderio.enderio.init.EIODataComponents;
import com.enderio.enderio.init.EIOFluids;
import com.enderio.enderio.init.EIOItems;
import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.api.ScreenshotScenario;
import com.enderio.enderio.screenshottests.scene.Scene;
import com.enderio.enderio.screenshottests.scene.Shots;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

/**
 * Filter screens, opened like a player does (sneak + use the filter in the hand), and the filter tooltips that list
 * their contents (slot list tooltips; their 1.21.1 bundle sprites no longer exist in 26.x).
 */
public final class FilterGuisScenario implements ScreenshotScenario {

    private record FilterGui(String name, Supplier<ItemStack> stack) {
    }

    private static final List<FilterGui> SCREENS = List.of(
        new FilterGui("gui_filter_basic_item", FilterGuisScenario::configuredItemFilter),
        new FilterGui("gui_filter_advanced_item", () -> new ItemStack(EIOItems.ADVANCED_ITEM_FILTER.get())),
        new FilterGui("gui_filter_big_item", () -> new ItemStack(EIOItems.BIG_ITEM_FILTER.get())),
        new FilterGui("gui_filter_big_advanced_item", () -> new ItemStack(EIOItems.BIG_ADVANCED_ITEM_FILTER.get())),
        new FilterGui("gui_filter_limited_item", () -> new ItemStack(EIOItems.LIMITED_ITEM_FILTER.get())),
        new FilterGui("gui_filter_fluid", FilterGuisScenario::configuredFluidFilter),
        new FilterGui("gui_filter_soul", () -> new ItemStack(EIOItems.BASIC_SOUL_FILTER.get())),
        new FilterGui("gui_filter_redstone_or", () -> new ItemStack(EIOItems.OR_FILTER.get())),
        new FilterGui("gui_filter_redstone_timer", () -> new ItemStack(EIOItems.TIMER_FILTER.get())),
        new FilterGui("gui_filter_redstone_count", () -> new ItemStack(EIOItems.COUNT_FILTER.get())));

    /** Hotbar slots 0 and 1 are menu slots 36 and 37 of the player inventory menu. */
    private static final int HOTBAR_MENU_SLOT = 36;

    @Override
    public String name() {
        return "filter_guis";
    }

    @Override
    public List<String> screenshots() {
        List<String> names = new ArrayList<>(SCREENS.stream().map(FilterGui::name).toList());
        names.add("filter_tooltip_item");
        names.add("filter_tooltip_fluid");
        return names;
    }

    @Override
    public void run(ClientTestContext context) {
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();
            scene.player().getInventory().clearContent();
        });

        Shots.hud(context, false);
        Scene scene = context.computeOnServer(Scene::of);
        Shots.camera(context, scene.center(0, 1.62, 3), scene.center(0, 0, 0), "creative");

        for (FilterGui gui : SCREENS) {
            ItemStack stack = gui.stack().get();
            context.runOnServer(server -> Scene.of(server).hold(stack));
            Shots.openHeldItemScreen(context, stack);
            Shots.mouse(context, 1, 1);
            context.takeScreenshot(gui.name());
            Shots.closeScreen(context);
        }

        // Tooltips: the survival inventory (creative opens the creative screen), hovering each configured filter.
        context.runOnServer(server -> {
            var inventory = Scene.of(server).player().getInventory();
            inventory.clearContent();
            inventory.setItem(0, configuredItemFilter());
            inventory.setItem(1, configuredFluidFilter());
        });
        context.runCommand("gamemode survival @a");
        context.waitFor(mc -> mc.gameMode != null && mc.gameMode.getPlayerMode() == GameType.SURVIVAL, 100, "survival mode");
        context.waitFor(mc -> !mc.player.getInventory().getItem(1).isEmpty(), 100, "filters in the client inventory");
        context.runOnClient(mc -> mc.gui.setScreen(new InventoryScreen(mc.player)));
        context.waitFor(mc -> mc.gui.screen() instanceof InventoryScreen, 100, "inventory screen");
        context.waitTicks(5);

        Shots.hoverSlot(context, HOTBAR_MENU_SLOT);
        context.takeScreenshot("filter_tooltip_item");
        Shots.hoverSlot(context, HOTBAR_MENU_SLOT + 1);
        context.takeScreenshot("filter_tooltip_fluid");

        Shots.closeScreen(context);
        context.runOnServer(server -> Scene.of(server).player().getInventory().clearContent());
        context.runCommand("gamemode creative @a");
    }

    private static ItemStack configuredItemFilter() {
        List<ItemStack> matches = new ArrayList<>(Collections.nCopies(9, ItemStack.EMPTY));
        matches.set(0, new ItemStack(Items.IRON_INGOT));
        matches.set(1, new ItemStack(Items.GOLD_INGOT));
        matches.set(2, new ItemStack(EIOItems.DARK_STEEL_INGOT.get()));
        matches.set(4, new ItemStack(Items.REDSTONE));
        var stack = new ItemStack(EIOItems.BASIC_ITEM_FILTER.get());
        stack.set(EIODataComponents.ITEM_FILTER, new EnderItemFilter(matches, false, false, DamageFilterMode.IGNORE));
        return stack;
    }

    private static ItemStack configuredFluidFilter() {
        List<FluidStack> matches = new ArrayList<>(Collections.nCopies(9, FluidStack.EMPTY));
        matches.set(0, new FluidStack(Fluids.WATER, 1_000));
        matches.set(1, new FluidStack(Fluids.LAVA, 1_000));
        matches.set(2, new FluidStack(EIOFluids.XP_JUICE.source().get(), 1_000));
        var stack = new ItemStack(EIOItems.BASIC_FLUID_FILTER.get());
        stack.set(EIODataComponents.FLUID_FILTER, new EnderFluidFilter(matches, false, false));
        return stack;
    }
}
