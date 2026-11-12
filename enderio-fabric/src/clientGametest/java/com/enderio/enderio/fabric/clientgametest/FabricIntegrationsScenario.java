package com.enderio.enderio.fabric.clientgametest;

import com.enderio.enderio.content.paint.BlockPaintData;
import com.enderio.enderio.init.EIOConduits;
import com.enderio.enderio.init.EIODataComponents;
import com.enderio.enderio.init.EIOItems;
import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.api.ScreenshotScenario;
import com.enderio.enderio.screenshottests.scene.Scene;
import com.enderio.enderio.screenshottests.scene.Shots;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;

/**
 * Fabric-only: the client side of the integrations that only exist on Fabric's builds, seen through screenshots (no
 * mod API is called, so the scenario compiles and runs without the mods). Only in the run when Jade or Trinkets
 * Updated is loaded ({@code -PwithIntegrations}).
 * <ul>
 *     <li>{@code fabric_jade_facade}: Jade's tooltip on a conduit bundle hidden by a facade (the facade's name and
 *     icon, no conduit widgets); {@code fabric_jade_conduit}: the same bundle without a facade, for contrast;</li>
 *     <li>{@code fabric_trinkets_inventory}: the survival inventory with the legs group hovered, which shows the two
 *     {@code legs/charm} slots (the Curios {@code charm} counterpart).</li>
 * </ul>
 */
final class FabricIntegrationsScenario implements ScreenshotScenario {
    private static final int LEGS_ARMOR_SLOT = 7;

    static boolean available() {
        return FabricLoader.getInstance().isModLoaded("jade") || FabricLoader.getInstance().isModLoaded("trinkets_updated");
    }

    @Override
    public String name() {
        return "integrations";
    }

    @Override
    public List<String> screenshots() {
        List<String> names = new ArrayList<>();
        if (FabricLoader.getInstance().isModLoaded("jade")) {
            names.add("fabric_jade_facade");
            names.add("fabric_jade_conduit");
        }
        if (FabricLoader.getInstance().isModLoaded("trinkets_updated")) {
            names.add("fabric_trinkets_inventory");
            names.add("fabric_trinkets_charm_hover");
        }
        return names;
    }

    @Override
    public void run(ClientTestContext context) {
        if (FabricLoader.getInstance().isModLoaded("jade")) {
            jade(context);
        }
        if (FabricLoader.getInstance().isModLoaded("trinkets_updated")) {
            trinkets(context);
        }
    }

    private static void jade(ClientTestContext context) {
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();
            scene.player().getInventory().clearContent();
            scene.conduits(0, 0, 0, EIOConduits.ITEM, EIOConduits.ENERGY);
            ItemStack facade = new ItemStack(EIOItems.CONDUIT_FACADE.get());
            facade.set(EIODataComponents.BLOCK_PAINT, BlockPaintData.of(Blocks.STONE_BRICKS));
            scene.useItemOn(0, 0, 0, facade, Direction.SOUTH);
            // One conduit: it sits in the block's centre, where the crosshair is.
            scene.conduits(0, 0, 4, EIOConduits.ITEM);
        });

        Scene scene = context.computeOnServer(Scene::of);
        Shots.hud(context, true);
        Shots.camera(context, scene.center(0, 0.5, 2.5), scene.center(0, 0, 0), "creative");
        context.waitTicks(20);
        context.takeScreenshot("fabric_jade_facade");

        Shots.camera(context, scene.center(0, 0.5, 6.5), scene.center(0, 0, 4), "creative");
        context.waitTicks(20);
        context.takeScreenshot("fabric_jade_conduit");
        Shots.hud(context, false);
    }

    private static void trinkets(ClientTestContext context) {
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();
            scene.player().getInventory().clearContent();
        });
        int charmSlots = context.computeOnServer(server -> TrinketsSupport.fillCharmSlots(Scene.of(server).player()));
        context.check("trinkets-charm-slots", charmSlots == 2, "legs/charm has " + charmSlots + " slots (expected 2), "
            + "filled with the electromagnet and the travel staff");

        Scene scene = context.computeOnServer(Scene::of);
        Shots.camera(context, scene.center(0, 1.6, 4), scene.center(0, 0, 0), "survival");
        Shots.openScreen(context, mc -> new InventoryScreen(mc.player));
        // Trinkets shows a slot group next to its armor slot while the slot is hovered.
        Shots.hoverSlot(context, LEGS_ARMOR_SLOT);
        context.waitTicks(5);
        context.takeScreenshot("fabric_trinkets_inventory");
        // Then over the group's charm slot (one slot to the right of the hovered armor slot).
        int[] charm = context.computeOnClient(mc -> {
            var screen = (InventoryScreen) mc.gui.screen();
            int[] origin = Shots.containerOrigin(screen);
            var slot = screen.getMenu().getSlot(LEGS_ARMOR_SLOT);
            return new int[] {origin[0] + slot.x + 18 + 8, origin[1] + slot.y + 8};
        });
        Shots.mouse(context, charm[0], charm[1]);
        context.waitTicks(5);
        context.takeScreenshot("fabric_trinkets_charm_hover");
        Shots.closeScreen(context);
        Shots.camera(context, scene.center(0, 1.6, 4), scene.center(0, 0, 0), "creative");
    }
}
