package com.enderio.enderio.screenshottests.scenarios;

import com.enderio.enderio.content.conduits.probe.ConduitProbeItem;
import com.enderio.enderio.init.EIOConduits;
import com.enderio.enderio.init.EIODataComponents;
import com.enderio.enderio.init.EIOItems;
import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.api.ScreenshotScenario;
import com.enderio.enderio.screenshottests.scene.Scene;
import com.enderio.enderio.screenshottests.scene.Shots;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/**
 * The conduit probe: its two item models (probe and copy/paste state) in the hand, the chat message after copying a
 * connection's configuration (sneak + use on a conduit connection; one line with the conduit names, which used a lang
 * key that never existed before this was covered, each with its settings as hover text) and its tooltip with the
 * copied conduits.
 */
public final class ConduitProbeScenario implements ScreenshotScenario {

    private static final int PROBE_SLOT = 0;

    @Override
    public String name() {
        return "conduit_probe";
    }

    @Override
    public List<String> screenshots() {
        return List.of("conduit_probe_hand", "conduit_probe_copy_paste_hand", "conduit_probe_copied", "conduit_probe_tooltip");
    }

    @Override
    public void run(ClientTestContext context) {
        ItemStack probe = new ItemStack(EIOItems.CONDUIT_PROBE.get());
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();
            scene.block(-1, 0, 0, Blocks.CHEST, Direction.EAST);
            scene.conduits(0, 0, 0, EIOConduits.ITEM, EIOConduits.ENERGY);
            scene.conduits(1, 0, 0, EIOConduits.ITEM, EIOConduits.ENERGY);
            scene.player().getInventory().clearContent();
            scene.player().getInventory().setSelectedSlot(PROBE_SLOT);
            scene.hold(probe);
        });

        Scene scene = context.computeOnServer(Scene::of);
        // Feet on the floor, see ItemBarsScenario.
        Shots.camera(context, scene.center(0.5, 1.12, 2), scene.center(-0.3, -0.2, 0), "creative");
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(PROBE_SLOT));
        context.waitFor(mc -> mc.player.getMainHandItem().is(EIOItems.CONDUIT_PROBE.get()), 100, "probe in hand");
        Shots.hud(context, true);
        context.waitTicks(200);
        context.waitForChunksRendered();
        context.takeScreenshot("conduit_probe_hand");

        context.runOnServer(server -> Scene.of(server).player().getMainHandItem()
            .set(EIODataComponents.PROBE_STATE, ConduitProbeItem.State.COPY_PASTE));
        context.waitFor(mc -> ConduitProbeItem.getState(mc.player.getMainHandItem()) == ConduitProbeItem.State.COPY_PASTE, 100,
            "probe in copy/paste state");
        context.waitTicks(5);
        context.takeScreenshot("conduit_probe_copy_paste_hand");

        // Copy: sneak + use on the bundle's connection to the chest (west face of the bundle).
        context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
        context.runOnClient(mc -> mc.player.setShiftKeyDown(true));
        context.runOnServer(server -> Scene.of(server).player().setShiftKeyDown(true));
        Shots.useHeldItemOn(context, scene.pos(0, 0, 0), Direction.WEST);
        context.runOnClient(mc -> mc.player.setShiftKeyDown(false));
        context.runOnServer(server -> Scene.of(server).player().setShiftKeyDown(false));
        context.waitTicks(10);
        context.takeScreenshot("conduit_probe_copied");
        Shots.hud(context, false);

        // Tooltip in the survival inventory (creative opens the creative screen).
        context.runCommand("gamemode survival @a");
        context.waitFor(mc -> mc.gameMode != null && mc.gameMode.getPlayerMode() == GameType.SURVIVAL, 100, "survival mode");
        context.runOnClient(mc -> mc.gui.setScreen(new InventoryScreen(mc.player)));
        context.waitFor(mc -> mc.gui.screen() instanceof InventoryScreen, 100, "inventory screen");
        context.waitTicks(5);
        Shots.hoverSlot(context, 36 + PROBE_SLOT);
        context.takeScreenshot("conduit_probe_tooltip");
        Shots.closeScreen(context);

        context.runOnServer(server -> Scene.of(server).player().getInventory().clearContent());
        context.runCommand("gamemode creative @a");
    }
}
