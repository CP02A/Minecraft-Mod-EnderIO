package com.enderio.enderio.fabric.clientgametest;

import com.enderio.core.common.registries.FluidDeferredHolders;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOFluids;
import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.api.ScreenshotScenario;
import com.enderio.enderio.screenshottests.scene.Scene;
import com.enderio.enderio.screenshottests.scene.Shots;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * Fabric-only: the NeoForge model loaders endercore-fabric re-implements, which no shared scenario shows.
 * {@code fabric_models_inventory}: every Ender IO bucket ({@code neoforge:fluid_container} item models, the fluid's
 * texture in the bucket mask) next to vanilla's water and lava buckets, and the enchanter and powered spawner items
 * ({@code neoforge:composite} block models). {@code fabric_models_world}: the composite blocks placed.
 */
final class FabricModelsScenario implements ScreenshotScenario {

    @Override
    public String name() {
        return "fabric_models";
    }

    @Override
    public List<String> screenshots() {
        return List.of("fabric_models_inventory", "fabric_models_world");
    }

    @Override
    public void run(ClientTestContext context) {
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();
            var inventory = scene.player().getInventory();
            inventory.clearContent();
            List<ItemStack> items = new ArrayList<>();
            items.add(new ItemStack(Items.WATER_BUCKET));
            items.add(new ItemStack(Items.LAVA_BUCKET));
            for (FluidDeferredHolders fluid : List.of(EIOFluids.NUTRIENT_DISTILLATION, EIOFluids.DEW_OF_THE_VOID,
                EIOFluids.VAPOR_OF_LEVITY, EIOFluids.HOOTCH, EIOFluids.ROCKET_FUEL, EIOFluids.FIRE_WATER, EIOFluids.XP_JUICE,
                EIOFluids.LIQUID_SUNSHINE, EIOFluids.LIQUID_DARKNESS, EIOFluids.CLOUD_SEED, EIOFluids.CLOUD_SEED_CONCENTRATED)) {
                if (fluid.bucket() != null) {
                    items.add(new ItemStack(fluid.bucket().get()));
                }
            }
            items.add(new ItemStack(EIOBlocks.ENCHANTER.get()));
            items.add(new ItemStack(EIOBlocks.POWERED_SPAWNER.get()));
            for (int i = 0; i < items.size(); i++) {
                inventory.setItem(9 + i, items.get(i));
            }

            scene.block(-1, 0, 0, EIOBlocks.ENCHANTER.get(), Direction.SOUTH);
            scene.block(1, 0, 0, EIOBlocks.POWERED_SPAWNER.get(), Direction.SOUTH);
        });

        Scene scene = context.computeOnServer(Scene::of);
        Shots.hud(context, false);
        Shots.camera(context, scene.center(0, 1.6, 3), scene.center(0, 0.3, 0), "spectator");
        context.waitForChunksRendered();
        context.waitTicks(5);
        context.takeScreenshot("fabric_models_world");

        // Survival: the creative inventory would show the creative tabs instead.
        Shots.camera(context, scene.center(0, 1.6, 3), scene.center(0, 0.3, 0), "survival");
        Shots.hud(context, true);
        Shots.openScreen(context, mc -> new InventoryScreen(mc.player));
        Shots.mouse(context, 1, 1);
        context.takeScreenshot("fabric_models_inventory");
        Shots.closeScreen(context);
        Shots.hud(context, false);
        Shots.camera(context, scene.center(0, 1.6, 3), scene.center(0, 0.3, 0), "creative");
        context.runOnServer(server -> Scene.of(server).player().getInventory().clearContent());
    }
}
