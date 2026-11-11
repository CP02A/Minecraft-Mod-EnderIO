package com.enderio.enderio.screenshottests.scenarios;

import com.enderio.enderio.content.paint.BlockPaintData;
import com.enderio.enderio.content.travel.travel_anchor.TravelAnchorBlockEntity;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOConduits;
import com.enderio.enderio.init.EIODataComponents;
import com.enderio.enderio.init.EIOFluids;
import com.enderio.enderio.init.EIOItems;
import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.api.ScreenshotScenario;
import com.enderio.enderio.screenshottests.scene.Scene;
import com.enderio.enderio.screenshottests.scene.Shots;
import com.enderio.core.common.registries.FluidDeferredHolders;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.WallSkullBlock;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.function.Supplier;

/**
 * Block-entity and level renderers that only show up in the world: Ender IO fluids, fluid tank contents, facades,
 * travel anchor outlines, machine range boxes and the enderman head.
 */
public final class WorldRenderScenario implements ScreenshotScenario {

    private static final List<FluidDeferredHolders> FLUIDS = List.of(EIOFluids.NUTRIENT_DISTILLATION,
        EIOFluids.DEW_OF_THE_VOID, EIOFluids.VAPOR_OF_LEVITY, EIOFluids.HOOTCH, EIOFluids.ROCKET_FUEL,
        EIOFluids.FIRE_WATER, EIOFluids.XP_JUICE, EIOFluids.LIQUID_SUNSHINE, EIOFluids.LIQUID_DARKNESS,
        EIOFluids.CLOUD_SEED);

    @Override
    public String name() {
        return "world";
    }

    @Override
    public List<String> screenshots() {
        return List.of("world_fluids", "world_fluid_tanks", "world_facades", "world_facades_hidden",
            "world_travel_anchors", "world_range", "world_range_inside", "world_enderman_head");
    }

    @Override
    public void run(ClientTestContext context) {
        Shots.hud(context, false);
        fluids(context);
        fluidTanks(context);
        facades(context);
        travelAnchors(context);
        range(context);
        endermanHead(context);
    }

    /** Every Ender IO fluid as a source block in a stone basin, a glass pane in front of half of them. */
    private void fluids(ClientTestContext context) {
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();
            int startX = -FLUIDS.size();
            // Basin walls first so nothing flows: a 1-block deep row of cells between stone.
            for (int x = startX - 1; x <= startX + 2 * FLUIDS.size(); x++) {
                for (int z = -1; z <= 1; z++) {
                    scene.block(x, 0, z, Blocks.STONE_BRICKS);
                }
            }

            for (int i = 0; i < FLUIDS.size(); i++) {
                // A gold block under every fluid shows how translucent it is.
                scene.block(startX + 2 * i, -1, 0, Blocks.GOLD_BLOCK);
                scene.fluid(startX + 2 * i, 0, 0, FLUIDS.get(i).source().get());
            }
        });

        context.waitTicks(10);
        Scene scene = context.computeOnServer(Scene::of);
        Shots.camera(context, scene.center(0, 5, 3), scene.center(0, -0.5, -0.5), "spectator");
        context.waitForChunksRendered();
        context.takeScreenshot("world_fluids");
    }

    /** Fluid tanks with different fluids and fill levels (block entity renderer). */
    private void fluidTanks(ClientTestContext context) {
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();
            scene.block(-4, 0, 0, EIOBlocks.FLUID_TANK.get());
            scene.block(-2, 0, 0, EIOBlocks.FLUID_TANK.get());
            scene.block(0, 0, 0, EIOBlocks.FLUID_TANK.get());
            scene.block(2, 0, 0, EIOBlocks.PRESSURIZED_FLUID_TANK.get());
            scene.block(4, 0, 0, EIOBlocks.PRESSURIZED_FLUID_TANK.get());
            scene.fillTank(-4, 0, 0, new FluidStack(Fluids.WATER, 16_000));
            scene.fillTank(-2, 0, 0, new FluidStack(Fluids.LAVA, 8_000));
            scene.fillTank(0, 0, 0, new FluidStack(EIOFluids.FIRE_WATER.source().get(), 4_000));
            scene.fillTank(2, 0, 0, new FluidStack(EIOFluids.XP_JUICE.source().get(), 16_000));
            scene.fillTank(4, 0, 0, new FluidStack(EIOFluids.VAPOR_OF_LEVITY.source().get(), 24_000));
        });

        context.waitTicks(10);
        Scene scene = context.computeOnServer(Scene::of);
        Shots.camera(context, scene.center(0, 1.5, 4), scene.center(0, 0, 0), "spectator");
        context.waitForChunksRendered();
        context.takeScreenshot("world_fluid_tanks");
    }

    private static ItemStack facade(Supplier<? extends net.minecraft.world.item.Item> item, Block paint) {
        ItemStack stack = new ItemStack(item.get());
        stack.set(EIODataComponents.BLOCK_PAINT, BlockPaintData.of(paint));
        return stack;
    }

    /**
     * Conduit lines with facades of each type (one hides a bundle with several conduits), a grass facade (tinted), a
     * glass facade and the breaking overlay on a facade. The second shot holds a yeta wrench, which shows facades
     * translucent.
     */
    private void facades(ClientTestContext context) {
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();
            for (int x = -4; x <= 4; x++) {
                scene.conduits(x, 0, 0, EIOConduits.ITEM, EIOConduits.ENERGY, EIOConduits.FLUID);
            }

            scene.useItemOn(-4, 0, 0, facade(EIOItems.CONDUIT_FACADE, Blocks.OAK_PLANKS), Direction.SOUTH);
            scene.useItemOn(-2, 0, 0, facade(EIOItems.HARDENED_CONDUIT_FACADE, Blocks.STONE_BRICKS), Direction.SOUTH);
            scene.useItemOn(0, 0, 0, facade(EIOItems.CONDUIT_FACADE, Blocks.GRASS_BLOCK), Direction.SOUTH);
            scene.useItemOn(2, 0, 0, facade(EIOItems.TRANSPARENT_CONDUIT_FACADE, Blocks.GLASS), Direction.SOUTH);
            scene.useItemOn(4, 0, 0, facade(EIOItems.TRANSPARENT_HARDENED_CONDUIT_FACADE, Blocks.BRICKS), Direction.SOUTH);
            scene.breakingProgress(-4, 0, 0, 6);
            scene.player().getInventory().clearContent();
        });

        context.waitTicks(10);
        Scene scene = context.computeOnServer(Scene::of);
        Shots.camera(context, scene.center(0, 2.5, 5), scene.center(0, 0, 0), "spectator");
        context.waitForChunksRendered();
        context.takeScreenshot("world_facades");

        // Holding a yeta wrench hides facades (translucent) so the conduits behind them are visible.
        Shots.camera(context, scene.center(0, 2.5, 5), scene.center(0, 0, 0), "creative");
        context.runOnServer(server -> Scene.of(server).player().getInventory().setItem(0, new ItemStack(EIOItems.YETA_WRENCH.get())));
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
        context.waitTicks(10);
        context.waitForChunksRendered();
        context.takeScreenshot("world_facades_hidden");
        context.runOnServer(server -> {
            var scene2 = Scene.of(server);
            scene2.player().getInventory().clearContent();
            scene2.breakingProgress(-4, 0, 0, -1);
        });
    }

    /** Travel anchors drawn as glowing outlines while a travel staff is held: a plain one, a named one with an icon. */
    private void travelAnchors(ClientTestContext context) {
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();
            scene.block(-4, 0, -6, EIOBlocks.TRAVEL_ANCHOR.get());
            scene.block(0, 0, -8, EIOBlocks.TRAVEL_ANCHOR.get());
            scene.block(4, 0, -6, EIOBlocks.TRAVEL_ANCHOR.get());
            // A wall between camera and one anchor: the outline shows through blocks.
            for (int y = 0; y < 3; y++) {
                for (int x = 3; x <= 5; x++) {
                    scene.block(x, y, -4, Blocks.STONE_BRICKS);
                }
            }

            if (scene.level().getBlockEntity(scene.pos(0, 0, -8)) instanceof TravelAnchorBlockEntity anchor) {
                anchor.setName("Base");
                anchor.setIcon(Items.DIAMOND);
            }

            var inventory = scene.player().getInventory();
            inventory.clearContent();
            inventory.setItem(0, new ItemStack(EIOItems.TRAVEL_STAFF.get()));
        });

        Scene scene = context.computeOnServer(Scene::of);
        Shots.camera(context, scene.center(0, 1.62, 4), scene.center(0, 0.5, -6), "creative");
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
        context.waitTicks(10);
        context.waitForChunksRendered();
        context.takeScreenshot("world_travel_anchors");
        context.runOnServer(server -> Scene.of(server).player().getInventory().clearContent());
    }

    /**
     * Range boxes of an obelisk and a vacuum chest. The second shot is taken from inside the box with the obelisk behind
     * the camera: the box must still be drawn (particles used to be culled by their centre).
     */
    private void range(ClientTestContext context) {
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();
            // The obelisks' maximum range comes from the capacitor; without one it is 0.
            scene.block(-3, 0, 0, EIOBlocks.INHIBITOR_OBELISK.get());
            scene.insert(-3, 0, 0, new ItemStack(EIOItems.BASIC_CAPACITOR.get()));
            scene.showRange(-3, 0, 0, 2);
            scene.block(3, 0, 0, EIOBlocks.AVERSION_OBELISK.get());
            scene.insert(3, 0, 0, new ItemStack(EIOItems.BASIC_CAPACITOR.get()));
            scene.showRange(3, 0, 0, 1);
        });

        context.waitTicks(10);
        Scene scene = context.computeOnServer(Scene::of);
        Shots.camera(context, scene.center(0, 4, 9), scene.center(0, 0, 0), "spectator");
        context.waitForChunksRendered();
        context.waitTicks(5);
        context.takeScreenshot("world_range");

        // Inside the left box, looking away from its obelisk.
        Shots.camera(context, scene.center(-3, 1, 1.5), scene.center(-3, 1, 10), "spectator");
        context.waitForChunksRendered();
        context.waitTicks(5);
        context.takeScreenshot("world_range_inside");
    }

    /** The enderman head on the floor (rotated) and on a wall (skull block entity renderer). */
    private void endermanHead(ClientTestContext context) {
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();
            // Rotation 8 faces south (towards the camera); 10 turns it a little.
            scene.level().setBlock(scene.pos(-1, 0, 0), EIOBlocks.ENDERMAN_HEAD.get().defaultBlockState()
                .setValue(SkullBlock.ROTATION, 10), Block.UPDATE_ALL);
            scene.block(1, 0, -1, Blocks.STONE_BRICKS);
            scene.level().setBlock(scene.pos(1, 0, 0), EIOBlocks.WALL_ENDERMAN_HEAD.get().defaultBlockState()
                .setValue(WallSkullBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        });

        context.waitTicks(10);
        Scene scene = context.computeOnServer(Scene::of);
        Shots.camera(context, scene.center(0, 1, 2.5), scene.center(0, 0, 0), "spectator");
        context.waitForChunksRendered();
        context.takeScreenshot("world_enderman_head");
    }
}
