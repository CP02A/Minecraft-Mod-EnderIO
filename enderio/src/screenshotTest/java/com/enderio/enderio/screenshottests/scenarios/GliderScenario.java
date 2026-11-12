package com.enderio.enderio.screenshottests.scenarios;

import com.enderio.enderio.client.content.tools.GliderModels;
import com.enderio.enderio.content.tools.hang_glider.PlayerMovementHandler;
import com.enderio.enderio.init.EIOItems;
import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.api.ScreenshotScenario;
import com.enderio.enderio.screenshottests.check.ArgbImage;
import com.enderio.enderio.screenshottests.scene.Scene;
import com.enderio.enderio.screenshottests.scene.Shots;
import net.minecraft.client.CameraType;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/**
 * A player with an equipped hang glider gliding in third person: the player renderer with the glider render layer,
 * the 3D glider model ({@code models/enderio_glider/glider.json}, from datagen) and {@code GliderRotationMixin}
 * (gliding pose), seen from behind and from the front.
 * <p>
 * The glider was invisible for a long time without anything failing (the model file did not exist), so besides the
 * reference images the scenario asserts that the model is loaded and that each frame shows enough glider-coloured
 * pixels (the orange-brown wing texture) in the part of the screen where the glider is drawn.
 */
public final class GliderScenario implements ScreenshotScenario {

    // Glider wing pixels (item/glider_wing.png: c65c35, 9e492a, 542716, darkened by lighting) that must show in the
    // checked region. The glider covers several thousand pixels at 854x480; without it the region has none.
    private static final int MIN_GLIDER_PIXELS = 600;
    private static final float FRONT_PITCH = 25;

    @Override
    public String name() {
        return "glider";
    }

    @Override
    public List<String> screenshots() {
        return List.of("glider_gliding", "glider_gliding_front");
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

        // A missing model file still bakes (as the missing model: a cube with the missing texture), so check the sprites.
        String sprites = context.computeOnClient(mc -> {
            QuadCollection model = GliderModels.get(EIOItems.GLIDER.get());
            if (model == null) {
                return null;
            }
            Set<String> names = new TreeSet<>();
            model.getAll().forEach(quad -> names.add(quad.materialInfo().sprite().contents().name().toString()));
            return model.getAll().size() + " quads, sprites " + names;
        });
        context.check("glider-model", sprites != null && !sprites.startsWith("0 ")
                && !sprites.contains(MissingTextureAtlasSprite.getLocation().toString()),
            "the glider's 3D model " + GliderModels.modelId(EIOItems.GLIDER.get()) + " is loaded without missing textures ("
                + (sprites == null ? "not registered" : sprites) + ")");

        context.runCommand("gamemode survival @a");
        // Falling with the glider: after 12 ticks of falling it glides. The camera looks slightly upwards so the
        // background is mostly sky while the player sinks.
        Shots.cameraType(context, CameraType.THIRD_PERSON_BACK);
        context.runCommand(String.format(Locale.ROOT, "tp @a %d %d %d 180 -15",
            scene.origin().getX(), scene.origin().getY() + 40, scene.origin().getZ()));
        context.waitFor(mc -> mc.player.getY() > scene.origin().getY() + 30, 100, "player in the air");
        context.waitFor(mc -> PlayerMovementHandler.isGliding(mc.player), 100, "player gliding");
        context.waitTicks(20);
        context.takeScreenshot("glider_gliding");
        checkGliderVisible(context, "glider_gliding");

        // From the front, looking down a little (the client owns its rotation), so the camera is below the glider's
        // nose and shows the player under the wings.
        Shots.cameraType(context, CameraType.THIRD_PERSON_FRONT);
        context.runOnClient(mc -> mc.player.setXRot(FRONT_PITCH));
        context.waitTicks(5);
        context.takeScreenshot("glider_gliding_front");
        checkGliderVisible(context, "glider_gliding_front");

        Shots.cameraType(context, CameraType.FIRST_PERSON);
        context.runOnServer(server -> Scene.of(server).player().setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY));
        context.runCommand("gamemode creative @a");
        context.waitFor(mc -> mc.gameMode != null && mc.gameMode.getPlayerMode() == GameType.CREATIVE, 100, "creative mode");
    }

    /**
     * Counts glider-coloured pixels in the middle of the frame (the player and the glider above it; the camera
     * follows the player, so this region does not move) and fails the run if the glider is missing.
     */
    private static void checkGliderVisible(ClientTestContext context, String shot) {
        ArgbImage frame = Shots.capture(context);
        int x0 = frame.width() / 5;
        int x1 = frame.width() * 4 / 5;
        int y0 = 0;
        int y1 = frame.height();
        int count = 0;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                if (isGliderColour(frame.get(x, y))) {
                    count++;
                }
            }
        }

        // Per-cell counts (3x3 over the frame) in the log, to see where the glider is if this ever fails.
        StringBuilder grid = new StringBuilder();
        for (int cy = 0; cy < 3; cy++) {
            for (int cx = 0; cx < 3; cx++) {
                int cell = 0;
                for (int y = cy * frame.height() / 3; y < (cy + 1) * frame.height() / 3; y++) {
                    for (int x = cx * frame.width() / 3; x < (cx + 1) * frame.width() / 3; x++) {
                        if (isGliderColour(frame.get(x, y))) {
                            cell++;
                        }
                    }
                }
                grid.append(cell).append(cx < 2 ? " " : cy < 2 ? " / " : "");
            }
        }

        context.check(shot + "-glider-visible", count >= MIN_GLIDER_PIXELS, String.format(Locale.ROOT,
            "%d glider-coloured pixels around the player (need %d; per third of the frame, rows: %s)", count,
            MIN_GLIDER_PIXELS, grid));
    }

    /**
     * The wing texture's orange-brown: red clearly above green, green above blue. Sky, stone and the default player
     * skins (skin tones have red/green below 1.5) do not match.
     */
    static boolean isGliderColour(int argb) {
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        return r >= 40 && r * 10 >= g * 17 && g >= b;
    }
}
