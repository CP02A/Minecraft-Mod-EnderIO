package com.enderio.enderio.gametests.network;

import com.enderio.enderio.api.io.IOConfigurable;
import com.enderio.enderio.content.storage.crafter.CrafterBlockEntity;
import com.enderio.enderio.content.storage.crafter.CrafterMenu;
import com.enderio.enderio.foundation.network.MachinePayloadHandler;
import com.enderio.enderio.foundation.network.packets.ServerboundCycleIOConfigPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundTransferItemsPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundUpdateCrafterTemplatePacket;
import com.enderio.enderio.gametests.util.EnderGameTestHelper;
import com.enderio.enderio.init.EIOBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.StructureTemplateBuilder;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Serverbound packets are client input: the server handlers must not let a modified client create, duplicate or move
 * items it could not move through the menu, or reach blocks out of range.
 */
@ForEachTest(groups = "network.validation")
public class ServerboundPacketValidationTests {
    // EnderGameTestHelper shifts positions up by one block.
    private static final BlockPos MACHINE = new BlockPos(0, 1, 0);

    private static Player playerAtCrafter(EnderGameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(helper.absolutePos(MACHINE)).add(0, 1, 0));
        var crafter = helper.getBlockEntity(MACHINE, CrafterBlockEntity.class);
        player.containerMenu = new CrafterMenu(1, player.getInventory(), crafter);
        return player;
    }

    @GameTest
    @TestHolder(description = "The crafter template packet only writes single items into the ghost slots.")
    public static void crafterTemplateOnlyWritesGhostSlots(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 1, 1)
            .set(0, 0, 0, EIOBlocks.CRAFTER.get().defaultBlockState()));

        test.onGameTest(EnderGameTestHelper.class, helper -> {
            var player = playerAtCrafter(helper);
            var menu = (CrafterMenu) player.containerMenu;

            // Nine ghost slots, the preview slot, then the player's inventory.
            var stacks = Collections.nCopies(CrafterMenu.INPUT_COUNT + 4, new ItemStack(Items.DIAMOND, 64));
            MachinePayloadHandler.Server.updateCrafterTemplate(player, new ServerboundUpdateCrafterTemplatePacket(stacks));

            helper.assertValueEqual(player.getInventory().countItem(Items.DIAMOND), 0, "diamonds in the player's inventory");
            helper.assertValueEqual(menu.getSlot(CrafterMenu.INPUTS_INDEX).getItem().getCount(), 1, "ghost slot count");
            helper.succeed();
        });
    }

    @GameTest
    @TestHolder(description = "The JEI transfer packet does not take items out of ghost slots.")
    public static void transferItemsDoesNotTakeFromGhostSlots(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 1, 1)
            .set(0, 0, 0, EIOBlocks.CRAFTER.get().defaultBlockState()));

        test.onGameTest(EnderGameTestHelper.class, helper -> {
            var player = playerAtCrafter(helper);
            var menu = (CrafterMenu) player.containerMenu;
            menu.getSlot(CrafterMenu.INPUTS_INDEX).set(new ItemStack(Items.DIAMOND));
            player.getInventory().add(new ItemStack(Items.DIAMOND));

            // Fill the first crafter input (slot 1) from the player's inventory.
            var packet = new ServerboundTransferItemsPacket(List.of(Optional.of(Ingredient.of(Items.DIAMOND))), 1, 2, false);
            MachinePayloadHandler.Server.transferItems(player, packet);

            helper.assertValueEqual(menu.getSlot(1).getItem().getCount(), 1, "diamonds in the crafter input");
            helper.assertValueEqual(player.getInventory().countItem(Items.DIAMOND), 0,
                "diamonds left in the player's inventory (taken from there, not from the ghost slot)");
            helper.assertValueEqual(menu.getSlot(CrafterMenu.INPUTS_INDEX).getItem().getCount(), 1, "ghost slot");

            // Slot ranges outside the menu are ignored rather than throwing.
            MachinePayloadHandler.Server.transferItems(player, new ServerboundTransferItemsPacket(List.of(), -1, 1, true));
            MachinePayloadHandler.Server.transferItems(player, new ServerboundTransferItemsPacket(List.of(), 0, 1000, true));
            helper.succeed();
        });
    }

    @GameTest
    @TestHolder(description = "IO config changes from players far away from the machine are ignored.")
    public static void cycleIOConfigChecksDistance(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 1, 1)
            .set(0, 0, 0, EIOBlocks.ALLOY_SMELTER.get().defaultBlockState()));

        test.onGameTest(EnderGameTestHelper.class, helper -> {
            var configurable = (IOConfigurable) helper.getLevel().getBlockEntity(helper.absolutePos(MACHINE));
            var before = configurable.getIOMode(Direction.NORTH);
            var packet = new ServerboundCycleIOConfigPacket(helper.absolutePos(MACHINE), Direction.NORTH);

            var farPlayer = helper.makeMockPlayer(GameType.SURVIVAL);
            farPlayer.setPos(Vec3.atCenterOf(helper.absolutePos(MACHINE)).add(200, 0, 0));
            MachinePayloadHandler.Server.cycleIOConfig(farPlayer, packet);
            helper.assertValueEqual(configurable.getIOMode(Direction.NORTH), before, "IO mode after a far request");

            var nearPlayer = helper.makeMockPlayer(GameType.SURVIVAL);
            nearPlayer.setPos(Vec3.atCenterOf(helper.absolutePos(MACHINE)).add(2, 0, 0));
            MachinePayloadHandler.Server.cycleIOConfig(nearPlayer, packet);
            helper.assertTrue(configurable.getIOMode(Direction.NORTH) != before, "IO mode changed by a near request");
            helper.succeed();
        });
    }
}
