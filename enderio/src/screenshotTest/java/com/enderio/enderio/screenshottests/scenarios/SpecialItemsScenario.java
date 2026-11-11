package com.enderio.enderio.screenshottests.scenarios;

import com.enderio.enderio.content.paint.BlockPaintData;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIODataComponents;
import com.enderio.enderio.init.EIOFluids;
import com.enderio.enderio.init.EIOItems;
import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.api.ScreenshotScenario;
import com.enderio.enderio.screenshottests.scene.Scene;
import com.enderio.enderio.screenshottests.scene.Shots;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

import java.util.List;

/**
 * Items with special item models: painted items with tinted paints (grass, leaves), filled fluid tanks, facades, the
 * enderman head and a travel anchor; in the hand and in the inventory screen.
 */
public final class SpecialItemsScenario implements ScreenshotScenario {

    /** Hotbar slot of the item held in the hand shot (the filled fluid tank). */
    private static final int HELD_SLOT = 0;

    @Override
    public String name() {
        return "special_items";
    }

    @Override
    public List<String> screenshots() {
        return List.of("special_items_hand", "special_items_inventory");
    }

    private static ItemStack painted(ItemLike item, Block paint) {
        ItemStack stack = new ItemStack(item);
        stack.set(EIODataComponents.BLOCK_PAINT, BlockPaintData.of(paint));
        return stack;
    }

    private static ItemStack tank(ItemLike tank, FluidStack fluid) {
        ItemStack stack = new ItemStack(tank);
        stack.set(EIODataComponents.ITEM_FLUID_CONTENT, SimpleFluidContent.copyOf(fluid));
        return stack;
    }

    @Override
    public void run(ClientTestContext context) {
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();
            scene.block(0, 0, -3, Blocks.STONE_BRICKS);

            List<ItemStack> hotbar = List.of(
                tank(EIOBlocks.FLUID_TANK.asItem(), new FluidStack(EIOFluids.FIRE_WATER.source().get(), 8_000)),
                tank(EIOBlocks.PRESSURIZED_FLUID_TANK.asItem(), new FluidStack(Fluids.WATER, 32_000)),
                new ItemStack(EIOBlocks.FLUID_TANK.asItem()),
                painted(EIOBlocks.PAINTED_GLOWSTONE, Blocks.GRASS_BLOCK),
                painted(EIOBlocks.PAINTED_SLAB, Blocks.OAK_LEAVES),
                painted(EIOBlocks.PAINTED_FENCE, Blocks.BIRCH_PLANKS),
                painted(EIOItems.CONDUIT_FACADE.get(), Blocks.GRASS_BLOCK),
                new ItemStack(EIOBlocks.ENDERMAN_HEAD.asItem()),
                new ItemStack(EIOBlocks.TRAVEL_ANCHOR.asItem()));

            var inventory = scene.player().getInventory();
            inventory.clearContent();
            for (int i = 0; i < hotbar.size(); i++) {
                inventory.setItem(i, hotbar.get(i));
            }

            List<ItemStack> more = List.of(
                painted(EIOItems.TRANSPARENT_CONDUIT_FACADE.get(), Blocks.GLASS),
                painted(EIOItems.HARDENED_CONDUIT_FACADE.get(), Blocks.STONE_BRICKS),
                new ItemStack(EIOItems.CONDUIT_FACADE.get()),
                painted(EIOBlocks.PAINTED_STAIRS, Blocks.SPRUCE_LEAVES),
                painted(EIOBlocks.PAINTED_WALL, Blocks.MOSS_BLOCK),
                painted(EIOBlocks.PAINTED_TRAPDOOR, Blocks.BIRCH_LEAVES),
                tank(EIOBlocks.FLUID_TANK.asItem(), new FluidStack(Fluids.LAVA, 16_000)),
                tank(EIOBlocks.FLUID_TANK.asItem(), new FluidStack(EIOFluids.XP_JUICE.source().get(), 2_000)),
                new ItemStack(EIOItems.GLIDER.get()));
            for (int i = 0; i < more.size(); i++) {
                inventory.setItem(9 + i, more.get(i));
            }
        });

        Scene scene = context.computeOnServer(Scene::of);
        Shots.camera(context, scene.center(0, 1.12, 1), scene.center(0, 0.5, -3), "creative");
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(HELD_SLOT));
        Shots.hud(context, true);
        context.waitTicks(20);
        context.waitForChunksRendered();
        context.takeScreenshot("special_items_hand");

        context.runCommand("gamemode survival @a");
        context.waitFor(mc -> mc.gameMode != null && mc.gameMode.getPlayerMode() == GameType.SURVIVAL, 100, "survival mode");
        context.runOnClient(mc -> mc.gui.setScreen(new InventoryScreen(mc.player)));
        context.waitFor(mc -> mc.gui.screen() instanceof InventoryScreen, 100, "inventory screen");
        // Keep the cursor off the slots (no hover highlight / tooltip).
        Shots.mouse(context, 5, 5);
        context.waitTicks(5);
        context.takeScreenshot("special_items_inventory");
        Shots.closeScreen(context);
        Shots.hud(context, false);
        context.runOnServer(server -> Scene.of(server).player().getInventory().clearContent());
    }
}
