package com.enderio.enderio.screenshottests.scenarios;

import com.enderio.enderio.client.foundation.widgets.ioconfig.IOConfigButton;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOItems;
import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.api.ScreenshotScenario;
import com.enderio.enderio.screenshottests.scene.Scene;
import com.enderio.enderio.screenshottests.scene.Shots;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * IO configuration with the yeta wrench, the way a player does it: right clicks on machine faces cycle the side's IO
 * mode (push, pull, push/pull, disabled), drawn by the IO overlay block state model. One machine per number of clicks,
 * the wrench in the hand (first person) and then the machine screen's IO config overlay showing the same modes.
 */
public final class WrenchIoConfigScenario implements ScreenshotScenario {

    /** Clicks on the east and top faces of the machine at x = -3 + 2 * i. */
    private static final int MACHINES = 4;

    @Override
    public String name() {
        return "wrench_io_config";
    }

    @Override
    public List<String> screenshots() {
        return List.of("world_io_config_wrench", "gui_io_config_wrench");
    }

    @Override
    public void run(ClientTestContext context) {
        ItemStack wrench = new ItemStack(EIOItems.YETA_WRENCH.get());
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();
            for (int i = 0; i < MACHINES; i++) {
                scene.block(x(i), 0, 0, EIOBlocks.SAG_MILL.get(), Direction.SOUTH);
            }
            scene.player().getInventory().clearContent();
            scene.hold(wrench);
        });

        Shots.hud(context, false);
        Scene scene = context.computeOnServer(Scene::of);
        for (int i = 0; i < MACHINES; i++) {
            // Next to each machine: the server only accepts clicks within block interaction range.
            Shots.camera(context, scene.center(x(i) + 1.5, 1.6, 1.5), scene.center(x(i), 0, 0), "creative");
            context.waitFor(mc -> mc.player != null && mc.player.getMainHandItem().is(EIOItems.YETA_WRENCH.get()), 100, "wrench in hand");
            for (int click = 0; click <= i; click++) {
                Shots.useHeldItemOn(context, scene.pos(x(i), 0, 0), Direction.EAST);
                Shots.useHeldItemOn(context, scene.pos(x(i), 0, 0), Direction.UP);
            }
        }

        // Looking at the south (front), east and top faces of all four.
        Shots.camera(context, scene.center(4, 2.6, 4.5), scene.center(0, 0, 0), "creative");
        Shots.hud(context, true);
        context.waitTicks(200);
        context.waitForChunksRendered();
        context.takeScreenshot("world_io_config_wrench");
        Shots.hud(context, false);

        // The screen's IO config overlay of the machine with one click per face (push).
        context.runOnServer(server -> Scene.of(server).player().getInventory().clearContent());
        context.waitFor(mc -> mc.player.getMainHandItem().isEmpty(), 100, "empty hand");
        Shots.camera(context, scene.center(x(0), 1.12, 2.5), scene.center(x(0), 0, 0), "creative");
        Shots.openBlockScreen(context, scene.pos(x(0), 0, 0), Direction.SOUTH);
        context.runOnClient(mc -> mc.gui.screen().children().stream()
            .filter(IOConfigButton.class::isInstance)
            .map(IOConfigButton.class::cast)
            .findFirst()
            .orElseThrow(() -> new AssertionError("No IO config button on " + mc.gui.screen()))
            .onPress());
        Shots.mouse(context, 1, 1);
        context.waitTicks(5);
        context.takeScreenshot("gui_io_config_wrench");
        Shots.closeScreen(context);
    }

    private static int x(int index) {
        return -3 + 2 * index;
    }
}
