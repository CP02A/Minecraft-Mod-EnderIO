package com.enderio.enderio.screenshottests.scenarios;

import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOItems;
import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.api.ScreenshotScenario;
import com.enderio.enderio.screenshottests.scene.Scene;
import com.enderio.enderio.screenshottests.scene.Shots;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.function.Supplier;

/** Two rows of machines facing the camera, one of them running. */
public final class MachinesScenario implements ScreenshotScenario {

    private static final List<Supplier<? extends Block>> FRONT_ROW = List.of(
        EIOBlocks.ALLOY_SMELTER, EIOBlocks.SAG_MILL, EIOBlocks.STIRLING_GENERATOR, EIOBlocks.PAINTING_MACHINE,
        EIOBlocks.SLICE_AND_SPLICE, EIOBlocks.SOUL_BINDER, EIOBlocks.CRAFTER);

    private static final List<Supplier<? extends Block>> BACK_ROW = List.of(
        EIOBlocks.VAT, EIOBlocks.POWERED_SPAWNER, EIOBlocks.ENCHANTER, EIOBlocks.FLUID_TANK, EIOBlocks.DRAIN,
        EIOBlocks.IMPULSE_HOPPER, EIOBlocks.FARMING_STATION, EIOBlocks.XP_OBELISK);

    @Override
    public String name() {
        return "machines";
    }

    @Override
    public List<String> screenshots() {
        return List.of("machines_front", "machines_angle");
    }

    @Override
    public void run(ClientTestContext context) {
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();
            for (int i = 0; i < FRONT_ROW.size(); i++) {
                scene.block(-6 + 2 * i, 0, 0, FRONT_ROW.get(i).get(), Direction.SOUTH);
            }

            for (int i = 0; i < BACK_ROW.size(); i++) {
                scene.block(-7 + 2 * i, 0, -3, BACK_ROW.get(i).get(), Direction.SOUTH);
            }

            // Run the stirling generator so its "on" model and front are rendered.
            scene.insert(-2, 0, 0, new ItemStack(EIOItems.BASIC_CAPACITOR.get()));
            scene.insert(-2, 0, 0, new ItemStack(Items.COAL, 16));
        });

        Shots.hud(context, false);
        context.waitTicks(10);

        Scene scene = context.computeOnServer(Scene::of);
        Shots.camera(context, scene.center(0, 2, 8), scene.center(0, 0, -1), "spectator");
        context.waitForChunksRendered();
        context.takeScreenshot("machines_front");

        Shots.camera(context, scene.center(-9, 4, 6), scene.center(-2, 0, -1), "spectator");
        context.waitForChunksRendered();
        context.takeScreenshot("machines_angle");
    }
}
