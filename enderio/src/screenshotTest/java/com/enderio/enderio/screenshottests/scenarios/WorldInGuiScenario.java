package com.enderio.enderio.screenshottests.scenarios;

import com.enderio.enderio.client.content.machines.gui.screen.EnderfaceScreen;
import com.enderio.enderio.client.foundation.widgets.ioconfig.IOConfigButton;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOConduits;
import com.enderio.enderio.init.EIOFluids;
import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.api.ScreenshotScenario;
import com.enderio.enderio.screenshottests.scene.Scene;
import com.enderio.enderio.screenshottests.scene.Shots;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/**
 * World-in-GUI rendering (picture-in-picture block scenes): the IO config overlay of a machine screen, with its ghost
 * neighbours and a hovered face, and the enderface screen.
 */
public final class WorldInGuiScenario implements ScreenshotScenario {

    /** Alloy smelter screen geometry (see {@code AlloySmelterScreen}): image width and IO config button/overlay offsets. */
    private static final int IMAGE_WIDTH = 176;
    private static final int BUTTON_X = IMAGE_WIDTH - 6 - 16;
    private static final int BUTTON_Y = 6 + 55 - (16 + 2) * 2;

    @Override
    public String name() {
        return "world_in_gui";
    }

    @Override
    public List<String> screenshots() {
        return List.of("gui_io_config", "gui_io_config_hover", "gui_enderface");
    }

    @Override
    public void run(ClientTestContext context) {
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();
            scene.block(0, 0, 0, EIOBlocks.ALLOY_SMELTER.get(), Direction.SOUTH);
            // Neighbours, drawn as ghosts in the IO config overlay.
            scene.block(-1, 0, 0, Blocks.CHEST, Direction.SOUTH);
            scene.conduits(1, 0, 0, EIOConduits.ITEM, EIOConduits.ENERGY);
            scene.conduits(2, 0, 0, EIOConduits.ITEM, EIOConduits.ENERGY);
            scene.block(0, 1, 0, EIOBlocks.FLUID_TANK.get());
            scene.fillTank(0, 1, 0, new FluidStack(Fluids.LAVA, 10_000));
            scene.block(0, 0, -1, EIOBlocks.SAG_MILL.get(), Direction.SOUTH);

            // More around it for the enderface view: fluids in the world and in a tank.
            for (int x = -4; x <= -2; x++) {
                for (int z = -3; z <= 3; z++) {
                    scene.block(x, 0, z, Blocks.STONE_BRICKS);
                }
            }
            scene.fluid(-3, 0, 1, Fluids.WATER);
            scene.fluid(-3, 0, -1, EIOFluids.FIRE_WATER.source().get());
            scene.block(2, 0, -2, EIOBlocks.PRESSURIZED_FLUID_TANK.get());
            scene.fillTank(2, 0, -2, new FluidStack(EIOFluids.XP_JUICE.source().get(), 20_000));
            scene.player().getInventory().clearContent();
        });

        Shots.hud(context, false);
        context.waitTicks(10);
        Scene scene = context.computeOnServer(Scene::of);

        // IO config overlay: open the machine screen, press the IO config button.
        Shots.camera(context, scene.center(0, 1.12, 2.5), scene.center(0, 0, 0), "creative");
        Shots.openBlockScreen(context, scene.pos(0, 0, 0), Direction.SOUTH);
        int[] button = context.computeOnClient(mc -> {
            var button1 = mc.gui.screen().children().stream()
                .filter(IOConfigButton.class::isInstance)
                .map(IOConfigButton.class::cast)
                .findFirst()
                .orElseThrow(() -> new AssertionError("No IO config button on " + mc.gui.screen()));
            button1.onPress();
            return new int[] { button1.getX(), button1.getY() };
        });
        int left = button[0] - BUTTON_X;
        int top = button[1] - BUTTON_Y;
        // Cursor outside the overlay first (no face selected), then on the machine's front face.
        Shots.mouse(context, left - 20, top + 10);
        context.waitTicks(5);
        context.takeScreenshot("gui_io_config");

        Shots.mouse(context, left + 7 + 81, top + 114 + 43);
        context.waitTicks(5);
        context.takeScreenshot("gui_io_config_hover");
        Shots.closeScreen(context);

        // Enderface screen: the blocks around a position, drawn as a picture-in-picture scene.
        Shots.openScreen(context, mc -> new EnderfaceScreen(scene.pos(0, 0, 0), mc.level));
        // Without an enderface block entity the view starts at pitch -45 (from below); drag it like a player to look
        // down at the scene from above (+90 degrees: half the screen height).
        context.runOnClient(mc -> {
            var screen = mc.gui.screen();
            double half = mc.getWindow().getGuiScaledHeight() / 2.0;
            screen.mouseDragged(new MouseButtonEvent(10, 10, new MouseButtonInfo(0, 0)), 0, half);
        });
        Shots.mouse(context, 2, 2);
        context.waitTicks(10);
        context.takeScreenshot("gui_enderface");
        Shots.closeScreen(context);
    }
}
