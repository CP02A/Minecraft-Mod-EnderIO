package com.enderio.enderio.screenshottests.scenarios;

import com.enderio.enderio.api.EnderIORegistries;
import com.enderio.enderio.api.soul.Soul;
import com.enderio.enderio.content.conduits.ConduitBlockItem;
import com.enderio.enderio.content.glass.GlassBlocks;
import com.enderio.enderio.content.paint.BlockPaintData;
import com.enderio.enderio.content.tools.vials.SoulVialItem;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOConduits;
import com.enderio.enderio.init.EIODataComponents;
import com.enderio.enderio.init.EIOItems;
import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.api.ScreenshotScenario;
import com.enderio.enderio.screenshottests.scene.Scene;
import com.enderio.enderio.screenshottests.scene.Shots;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

import java.util.Comparator;
import java.util.List;

/** Ender IO items in the hotbar, in first-person hand and in the inventory screen. */
public final class ItemsScenario implements ScreenshotScenario {

    /** Hotbar slot of the item held in the hand shot (the dark steel sword). */
    private static final int HELD_SLOT = 3;

    @Override
    public String name() {
        return "items";
    }

    @Override
    public List<String> screenshots() {
        return List.of("items_hand", "items_inventory");
    }

    @Override
    public void run(ClientTestContext context) {
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();
            scene.block(0, 0, -3, EIOBlocks.ALLOY_SMELTER.get(), Direction.SOUTH);

            var conduits = scene.level().registryAccess().lookupOrThrow(EnderIORegistries.Keys.CONDUIT);
            var paintedFence = new ItemStack(EIOBlocks.PAINTED_FENCE.get());
            paintedFence.set(EIODataComponents.BLOCK_PAINT, BlockPaintData.of(Blocks.OAK_PLANKS));

            List<ItemStack> hotbar = List.of(
                SoulVialItem.forSoul(Soul.of(EntityTypes.PIG)),
                new ItemStack(EIOItems.YETA_WRENCH.get()),
                new ItemStack(EIOItems.TRAVEL_STAFF.get()),
                new ItemStack(EIOItems.DARK_STEEL_SWORD.get()),
                ConduitBlockItem.getStackFor(conduits.getOrThrow(EIOConduits.ITEM), 32),
                new ItemStack(EIOItems.BASIC_CAPACITOR.get()),
                new ItemStack(EIOBlocks.ALLOY_SMELTER.get()),
                new ItemStack(EIOBlocks.GLASS_BLOCKS.values().stream()
                    .min(Comparator.comparing((GlassBlocks g) -> g.getGlassIdentifier().glassName())).orElseThrow().CLEAR.get(), 16),
                paintedFence);

            var inventory = scene.player().getInventory();
            inventory.clearContent();
            for (int i = 0; i < hotbar.size(); i++) {
                inventory.setItem(i, hotbar.get(i));
            }

            inventory.setItem(9, new ItemStack(EIOItems.DARK_STEEL_INGOT.get(), 64));
            inventory.setItem(10, new ItemStack(EIOItems.ELECTROMAGNET.get()));
        });

        Scene scene = context.computeOnServer(Scene::of);
        // Creative: hand visible, no health/hunger bars in the hotbar shot.
        Shots.camera(context, scene.center(0, 1.12, 1), scene.center(0, 0.5, -3), "creative");
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(HELD_SLOT));
        Shots.hud(context, true);
        // The HUD vignette fades towards the light level only while the HUD is drawn (1 % per frame); give it time to
        // settle so the shot does not depend on how long the HUD was hidden before.
        context.waitTicks(200);
        context.waitForChunksRendered();
        context.takeScreenshot("items_hand");

        // In creative the player inventory opens the creative screen instead, so take this shot in survival.
        context.runCommand("gamemode survival @a");
        context.waitFor(mc -> mc.gameMode != null && mc.gameMode.getPlayerMode() == net.minecraft.world.level.GameType.SURVIVAL, 100, "survival mode");
        context.runOnClient(mc -> mc.gui.setScreen(new InventoryScreen(mc.player)));
        context.waitFor(mc -> mc.gui.screen() instanceof InventoryScreen, 100, "inventory screen");
        context.waitTicks(5);
        context.takeScreenshot("items_inventory");
        Shots.closeScreen(context);
        Shots.hud(context, false);
    }
}
