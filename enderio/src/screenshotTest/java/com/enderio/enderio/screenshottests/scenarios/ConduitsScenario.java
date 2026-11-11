package com.enderio.enderio.screenshottests.scenarios;

import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOConduits;
import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.api.ScreenshotScenario;
import com.enderio.enderio.screenshottests.scene.Scene;
import com.enderio.enderio.screenshottests.scene.Shots;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/** Conduit bundles with several conduit types, a branch, connections to a chest and a machine, single-type lines. */
public final class ConduitsScenario implements ScreenshotScenario {

    @Override
    public String name() {
        return "conduits";
    }

    @Override
    public List<String> screenshots() {
        return List.of("conduits", "conduits_close");
    }

    @Override
    public void run(ClientTestContext context) {
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();

            scene.block(-4, 0, 0, Blocks.CHEST, Direction.SOUTH);
            scene.block(4, 0, 0, EIOBlocks.ALLOY_SMELTER.get(), Direction.SOUTH);

            // Main bundle: four conduit types side by side.
            for (int x = -3; x <= 3; x++) {
                scene.conduits(x, 0, 0, EIOConduits.ITEM, EIOConduits.FLUID, EIOConduits.ENERGY, EIOConduits.REDSTONE);
            }

            // Vertical branch with two types.
            for (int y = 1; y <= 2; y++) {
                scene.conduits(0, y, 0, EIOConduits.ITEM, EIOConduits.ENERGY);
            }

            // Single-type lines of the upgraded tiers.
            for (int x = -3; x <= 3; x++) {
                scene.conduits(x, 0, -2, EIOConduits.VIBRANT_ENERGY);
                scene.conduits(x, 0, 2, EIOConduits.ENERGETIC_FLUID, EIOConduits.ENERGETIC_ITEM);
            }
        });

        Shots.hud(context, false);
        context.waitTicks(10);

        Scene scene = context.computeOnServer(Scene::of);
        Shots.camera(context, scene.center(3, 3, 7), scene.center(0, 0, 0), "spectator");
        context.waitForChunksRendered();
        context.takeScreenshot("conduits");

        Shots.camera(context, scene.center(1, 1, 2), scene.center(0, 0, 0), "spectator");
        context.waitForChunksRendered();
        context.takeScreenshot("conduits_close");
    }
}
