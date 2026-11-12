package com.enderio.enderio.screenshottests.scenarios;

import com.enderio.core.common.energy.ItemStackEnergy;
import com.enderio.core.common.transfer.ItemTransfer;
import com.enderio.enderio.content.glass.GlassBlocks;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIODataComponents;
import com.enderio.enderio.init.EIOFluids;
import com.enderio.enderio.init.EIOItems;
import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.api.ScreenshotScenario;
import com.enderio.enderio.screenshottests.scene.Scene;
import com.enderio.enderio.screenshottests.scene.Shots;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

import java.util.Comparator;
import java.util.List;

/**
 * Item decorations since the item decorator change: vanilla durability-style bars of powered items (travel staff,
 * electromagnet: energy colour), the fluid bar decorator of the levitation staff (drawn over the energy bar), the cold
 * fire igniter's fluid bar, the glass collision/lighting icons, and the tooltips of the travel staff and the levitation
 * staff (energy and fluid lines). Hotbar (HUD) and the survival inventory screen.
 */
public final class ItemBarsScenario implements ScreenshotScenario {

    /** Hotbar slot n is menu slot 36 + n in the player inventory menu. */
    private static final int HOTBAR_MENU_SLOT = 36;
    private static final int TRAVEL_STAFF_SLOT = 1;
    private static final int LEVITATION_STAFF_SLOT = 3;

    @Override
    public String name() {
        return "item_bars";
    }

    @Override
    public List<String> screenshots() {
        return List.of("item_bars_hotbar", "item_bars_inventory", "item_tooltip_travel_staff", "item_tooltip_levitation_staff");
    }

    @Override
    public void run(ClientTestContext context) {
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();

            List<ItemStack> hotbar = List.of(
                energy(new ItemStack(EIOItems.TRAVEL_STAFF.get()), 1.0f),
                energy(new ItemStack(EIOItems.TRAVEL_STAFF.get()), 0.5f),
                energy(new ItemStack(EIOItems.TRAVEL_STAFF.get()), 0.1f),
                fluid(energy(new ItemStack(EIOItems.LEVITATION_STAFF.get()), 0.75f), 0.5f),
                fluid(energy(new ItemStack(EIOItems.LEVITATION_STAFF.get()), 0.25f), 1.0f),
                energy(new ItemStack(EIOItems.ELECTROMAGNET.get()), 0.6f),
                fluid(new ItemStack(EIOItems.COLD_FIRE_IGNITER.get()), 0.4f),
                new ItemStack(EIOItems.DARK_STEEL_SWORD.get()));

            // Glass variants whose items carry collision/lighting icons, in the first inventory row.
            List<GlassBlocks> glass = EIOBlocks.GLASS_BLOCKS.values().stream()
                .sorted(Comparator.comparing((GlassBlocks g) -> g.getGlassIdentifier().glassName()))
                .toList();

            var inventory = scene.player().getInventory();
            inventory.clearContent();
            for (int i = 0; i < hotbar.size(); i++) {
                inventory.setItem(i, hotbar.get(i));
            }
            for (int i = 0; i < Math.min(9, glass.size()); i++) {
                inventory.setItem(9 + i, new ItemStack(glass.get(i).CLEAR.get(), 16));
            }
        });

        Scene scene = context.computeOnServer(Scene::of);
        // Feet on the floor (eye 1.12 above the scene's centre, like ItemsScenario): a player hovering above it may
        // or may not keep flying during the 200 tick wait, which moved the camera between runs.
        Shots.camera(context, scene.center(0, 1.12, 3), scene.center(0, 0, -3), "creative");
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(8));
        Shots.hud(context, true);
        // Let the HUD vignette settle, see ItemsScenario.
        context.waitTicks(200);
        context.waitForChunksRendered();
        context.takeScreenshot("item_bars_hotbar");

        context.runCommand("gamemode survival @a");
        context.waitFor(mc -> mc.gameMode != null && mc.gameMode.getPlayerMode() == GameType.SURVIVAL, 100, "survival mode");
        context.runOnClient(mc -> mc.gui.setScreen(new InventoryScreen(mc.player)));
        context.waitFor(mc -> mc.gui.screen() instanceof InventoryScreen, 100, "inventory screen");
        context.waitTicks(5);
        Shots.mouse(context, 1, 1);
        context.takeScreenshot("item_bars_inventory");

        Shots.hoverSlot(context, HOTBAR_MENU_SLOT + TRAVEL_STAFF_SLOT);
        context.takeScreenshot("item_tooltip_travel_staff");
        Shots.hoverSlot(context, HOTBAR_MENU_SLOT + LEVITATION_STAFF_SLOT);
        context.takeScreenshot("item_tooltip_levitation_staff");

        Shots.closeScreen(context);
        Shots.hud(context, false);
        context.runOnServer(server -> Scene.of(server).player().getInventory().clearContent());
        context.runCommand("gamemode creative @a");
    }

    private static ItemStack energy(ItemStack stack, float fraction) {
        ItemStackEnergy.set(stack, Math.round(ItemStackEnergy.getMaxEnergyStored(stack) * fraction));
        return stack;
    }

    /** Fills the item's tank with vapor of levity (the levitation staff's and cold fire igniter's fuel). */
    private static ItemStack fluid(ItemStack stack, float fraction) {
        var tank = ItemTransfer.fluid(stack);
        if (tank == null) {
            throw new IllegalStateException(stack + " has no fluid tank");
        }
        int amount = Math.round(tank.getTankCapacity(0) * fraction);
        stack.set(EIODataComponents.ITEM_FLUID_CONTENT,
            SimpleFluidContent.copyOf(new FluidStack(EIOFluids.VAPOR_OF_LEVITY.source(), amount)));
        return stack;
    }
}
