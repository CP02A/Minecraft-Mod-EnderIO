package com.enderio.enderio.screenshottests.scenarios;

import com.enderio.enderio.init.EIOItems;
import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.api.ScreenshotScenario;
import com.enderio.enderio.screenshottests.scene.Scene;
import com.enderio.enderio.screenshottests.scene.Shots;
import net.minecraft.client.CameraType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/**
 * A player with an equipped hang glider falling in third person (player renderer with the glider render layer and
 * {@code GliderRotationMixin}). There are no 3D glider models ({@code models/enderio_glider/}) in this version, like
 * in 1.21.1 (the datagen for them is commented out), so the glider itself and the gliding pose are not drawn.
 */
public final class GliderScenario implements ScreenshotScenario {

    @Override
    public String name() {
        return "glider";
    }

    @Override
    public List<String> screenshots() {
        return List.of("glider_gliding");
    }

    @Override
    public void run(ClientTestContext context) {
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();
            for (int x = -2; x <= 2; x++) {
                scene.block(x, 0, -6, Blocks.STONE_BRICKS);
            }
            var player = scene.player();
            player.getInventory().clearContent();
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(EIOItems.GLIDER.get()));
        });

        Shots.hud(context, false);
        Scene scene = context.computeOnServer(Scene::of);

        context.runCommand("gamemode survival @a");
        // Falling with the glider: after 12 ticks of falling it glides. The camera looks slightly upwards so the
        // background is mostly sky while the player sinks.
        Shots.cameraType(context, CameraType.THIRD_PERSON_BACK);
        context.runCommand(String.format(java.util.Locale.ROOT, "tp @a %d %d %d 180 -15",
            scene.origin().getX(), scene.origin().getY() + 40, scene.origin().getZ()));
        context.waitFor(mc -> mc.player.getY() > scene.origin().getY() + 30, 100, "player in the air");
        context.waitTicks(30);
        context.takeScreenshot("glider_gliding");

        Shots.cameraType(context, CameraType.FIRST_PERSON);
        context.runOnServer(server -> Scene.of(server).player().setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY));
        context.runCommand("gamemode creative @a");
        context.waitFor(mc -> mc.gameMode != null && mc.gameMode.getPlayerMode() == GameType.CREATIVE, 100, "creative mode");
    }
}
