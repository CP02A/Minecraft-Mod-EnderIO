package com.enderio.enderio.screenshottests.scenarios;

import com.enderio.enderio.content.machines.capacitor_bank.CapacitorTier;
import com.enderio.enderio.content.machines.solar_panel.SolarPanelTier;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.api.ScreenshotScenario;
import com.enderio.enderio.screenshottests.scene.Scene;
import com.enderio.enderio.screenshottests.scene.Shots;
import net.minecraft.core.Direction;

import java.util.List;

/** Capacitor banks (single and multiblock), solar panel arrays and chargers. */
public final class PowerScenario implements ScreenshotScenario {

    @Override
    public String name() {
        return "power";
    }

    @Override
    public List<String> screenshots() {
        return List.of("power");
    }

    @Override
    public void run(ClientTestContext context) {
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();

            // Capacitor banks: a 2x2x2 basic multiblock, a single advanced and a 1x2 vibrant tower.
            var basic = EIOBlocks.CAPACITOR_BANKS.get(CapacitorTier.BASIC).get();
            for (int x = -7; x <= -6; x++) {
                for (int y = 0; y <= 1; y++) {
                    for (int z = 0; z <= 1; z++) {
                        scene.block(x, y, z, basic, Direction.SOUTH);
                    }
                }
            }

            scene.block(-4, 0, 1, EIOBlocks.CAPACITOR_BANKS.get(CapacitorTier.ADVANCED).get(), Direction.SOUTH);
            scene.block(-2, 0, 1, EIOBlocks.CAPACITOR_BANKS.get(CapacitorTier.VIBRANT).get(), Direction.SOUTH);
            scene.block(-2, 1, 1, EIOBlocks.CAPACITOR_BANKS.get(CapacitorTier.VIBRANT).get(), Direction.SOUTH);

            // Solar panels: a 3x3 array per tier so the connected edges show.
            int x0 = 1;
            for (SolarPanelTier tier : SolarPanelTier.values()) {
                for (int x = 0; x < 3; x++) {
                    for (int z = -1; z <= 1; z++) {
                        scene.block(x0 + x, 0, z, EIOBlocks.SOLAR_PANELS.get(tier).get());
                    }
                }

                x0 += 4;
            }

            scene.block(-4, 0, 4, EIOBlocks.CREATIVE_POWER.get(), Direction.SOUTH);
            scene.block(-2, 0, 4, EIOBlocks.WIRED_CHARGER.get(), Direction.SOUTH);
            scene.block(0, 0, 4, EIOBlocks.WIRELESS_CHARGER.get(), Direction.SOUTH);
        });

        Shots.hud(context, false);
        context.waitTicks(20);

        Scene scene = context.computeOnServer(Scene::of);
        Shots.camera(context, scene.center(1, 6, 11), scene.center(1, 0, 1), "spectator");
        context.waitForChunksRendered();
        context.takeScreenshot("power");
    }
}
