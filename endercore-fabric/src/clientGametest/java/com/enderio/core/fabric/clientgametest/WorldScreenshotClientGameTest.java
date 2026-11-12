package com.enderio.core.fabric.clientgametest;

import com.enderio.enderio.screenshottests.check.ArgbImage;
import com.enderio.enderio.screenshottests.check.BlankImageDetector;
import com.enderio.enderio.screenshottests.check.MissingTextureDetector;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;

/**
 * Boots the Fabric client with endercore and the test content, renders a singleplayer world with the test block and
 * the test fluid, takes a screenshot and checks it with Ender IO's screenshot checks ({@code enderio/src/screenshotCheck}):
 * not blank, no missing textures, the tinted fluid is visible (so {@code ClientServices.CLIENT.registerFluidModel}
 * worked), and the model data block shows gold (level-aware block state model + model data, see
 * {@link ModelDataTestModel}). A second screenshot with the HUD shown checks the HUD layer registered through
 * {@code registerHudLayer}.
 * <p>
 * Seed for running Ender IO's screenshot scenarios on Fabric. Run with {@code ./gradlew :endercore-fabric:runClientGametest}
 * (needs a GPU; the screenshot is written to {@code endercore-fabric/runs/clientGametest/screenshots}).
 */
public class WorldScreenshotClientGameTest implements FabricClientGameTest {
    /** The fluid's tint (EnderCoreGameTestMod.TEST_FLUID, 0x40C0FF) on grey textures: clearly blue pixels. */
    private static final int MIN_FLUID_PIXELS = 500;
    /** The gold block shown by the model data block (endercore_gametest:model_data_block). */
    private static final int MIN_GOLD_PIXELS = 300;

    @Override
    public void runTest(ClientGameTestContext context) {
        // Flat, peaceful world with consistent settings (the builder's default).
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            var server = world.getServer();
            server.runCommand("time set noon");
            server.runCommand("weather clear");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamerule advance_weather false");
            // Superflat: the grass surface is at y = -61.
            server.runCommand("fill -3 -60 2 5 -60 9 minecraft:stone");
            server.runCommand("setblock 0 -59 4 endercore_gametest:machine");
            // Level-aware model showing the gold block from its block entity's model data.
            server.runCommand("setblock 2 -59 4 endercore_gametest:model_data_block");
            // A glass basin with four source blocks of the test fluid.
            server.runCommand("fill -2 -59 6 3 -59 8 minecraft:glass");
            server.runCommand("fill -1 -59 7 2 -59 7 endercore_gametest:test_fluid");
            // Looking south, slightly down: the horizon stays in the upper third of the screen. The player does not
            // fly, so an (invisible) barrier keeps the camera at this height; without it the player falls two blocks
            // and the scene moves up out of the region the checks scan.
            server.runCommand("setblock 0 -59 0 minecraft:barrier");
            server.runCommand("tp @p 0.5 -58 0.5 0 15");

            // F1: hide the HUD.
            context.runOnClient(client -> {
                if (!client.gui.hud.isHidden()) {
                    client.gui.hud.toggle();
                }
            });
            world.getConnection().waitForChunksRender();
            // Let the fluid spread and the client receive the block updates.
            context.waitTicks(40);
            world.getConnection().waitForChunksRender();

            Path screenshot = context.takeScreenshot("endercore_fabric_world");
            verify(screenshot);

            // F1 again: the HUD with the test layer (registerHudLayer -> HudElementRegistry).
            context.runOnClient(client -> client.gui.hud.toggle());
            context.waitTicks(5);
            Path hudScreenshot = context.takeScreenshot("endercore_fabric_hud");
            verifyHud(hudScreenshot);
        }
    }

    private static ArgbImage read(Path screenshot) {
        try {
            return ArgbImage.read(screenshot);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void verify(Path screenshot) {
        ArgbImage image = read(screenshot);

        var blank = BlankImageDetector.DEFAULT.analyze(image);
        if (blank.blank()) {
            throw new AssertionError("Screenshot " + screenshot + " is blank: " + blank.describe());
        }

        var missing = MissingTextureDetector.DEFAULT.analyze(image);
        if (missing.detected()) {
            throw new AssertionError("Screenshot " + screenshot + " shows missing textures: " + missing.describe());
        }

        // Below the horizon only, so the (also blue) sky does not count.
        int fluidPixels = 0;
        for (int y = image.height() * 2 / 5; y < image.height(); y++) {
            for (int x = 0; x < image.width(); x++) {
                if (isFluidBlue(image.get(x, y))) {
                    fluidPixels++;
                }
            }
        }

        if (fluidPixels < MIN_FLUID_PIXELS) {
            throw new AssertionError("Screenshot " + screenshot + " shows " + fluidPixels
                + " tinted fluid pixels, expected at least " + MIN_FLUID_PIXELS + " (fluid model not registered?)");
        }

        // The model data block renders the gold block's model only if the model data reached the level-aware model.
        int goldPixels = 0;
        for (int y = image.height() * 2 / 5; y < image.height(); y++) {
            for (int x = 0; x < image.width(); x++) {
                if (isGold(image.get(x, y))) {
                    goldPixels++;
                }
            }
        }

        if (goldPixels < MIN_GOLD_PIXELS) {
            throw new AssertionError("Screenshot " + screenshot + " shows " + goldPixels + " gold pixels, expected at least "
                + MIN_GOLD_PIXELS + " (level-aware model, model data or the blockstate type key not working?)");
        }
    }

    private static void verifyHud(Path screenshot) {
        if (EnderCoreClientGameTestMod.HUD_LAYER_CALLS.get() == 0) {
            throw new AssertionError("The HUD layer registered through ClientServices.CLIENT was never drawn");
        }

        // The square is placed in GUI coordinates; the screenshot is scaled by the GUI scale (at least 1).
        ArgbImage image = read(screenshot);
        int squarePixels = 0;
        for (int y = 0; y < image.height() / 3; y++) {
            for (int x = 0; x < image.width() / 3; x++) {
                if ((image.get(x, y) & 0xFFFFFF) == (EnderCoreClientGameTestMod.HUD_SQUARE_COLOR & 0xFFFFFF)) {
                    squarePixels++;
                }
            }
        }

        int expected = EnderCoreClientGameTestMod.HUD_SQUARE_SIZE * EnderCoreClientGameTestMod.HUD_SQUARE_SIZE;
        if (squarePixels < expected) {
            throw new AssertionError("Screenshot " + screenshot + " shows " + squarePixels
                + " pixels of the HUD test square, expected at least " + expected);
        }
    }

    /** The gold block texture: bright yellow. */
    private static boolean isGold(int argb) {
        int r = argb >> 16 & 0xFF;
        int g = argb >> 8 & 0xFF;
        int b = argb & 0xFF;
        return r > 150 && g > 110 && b < 90 && r > b * 2;
    }

    /** Grey texture (170-235) times the tint 0x40C0FF, with lighting: much more blue than red, some green. */
    private static boolean isFluidBlue(int argb) {
        int r = argb >> 16 & 0xFF;
        int g = argb >> 8 & 0xFF;
        int b = argb & 0xFF;
        return b > 90 && b > r * 2 && g > r && g < b;
    }
}
