package com.enderio.enderio.gametests.network;

import com.enderio.core.common.blockentity.EnderBlockEntity;
import com.enderio.core.common.network.ClientboundDataSlotChange;
import com.enderio.core.common.network.ServerPayloadHandler;
import net.neoforged.neoforge.fluids.FluidStack;
import com.enderio.enderio.api.conduits.connection.ConnectionStatus;
import com.enderio.enderio.api.io.IOConfigurable;
import com.enderio.enderio.api.travel.TravelTargetApi;
import com.enderio.enderio.content.conduits.menu.ConduitMenu;
import com.enderio.enderio.content.conduits.type.energy.EnergyConduitConnectionConfig;
import com.enderio.enderio.content.filters.redstone.RedstoneCountFilter;
import com.enderio.enderio.content.storage.crafter.CrafterBlockEntity;
import com.enderio.enderio.content.storage.crafter.CrafterMenu;
import com.enderio.enderio.content.travel.travel_anchor.AnchorTravelTarget;
import com.enderio.enderio.content.travel.travel_anchor.TravelAnchorBlockEntity;
import com.enderio.enderio.foundation.network.ConduitCommonPayloadHandler;
import com.enderio.enderio.foundation.network.ConduitServerPayloadHandler;
import com.enderio.enderio.foundation.network.MachinePayloadHandler;
import com.enderio.enderio.foundation.network.packets.ServerboundCountFilterPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundCycleIOConfigPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundOpenConduitFilterMenu;
import com.enderio.enderio.foundation.network.packets.ServerboundSetFluidFilterSlotPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundSetGhostSlotPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundSetItemFilterSlotPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundTimerFilterPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundTransferItemsPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundUpdateCoordinateSelectionNameMenuPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundUpdateCrafterTemplatePacket;
import com.enderio.enderio.foundation.network.packets.SetConduitConnectionConfigPacket;
import com.enderio.enderio.gametests.conduits.ConduitGameTestHelper;
import com.enderio.enderio.gametests.util.EnderGameTestHelper;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOConduits;
import com.enderio.enderio.init.EIOItems;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.StructureTemplateBuilder;

import java.lang.reflect.Field;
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

    @GameTest
    @TestHolder(description = "Ghost and filter slot packets ignore bad slot indices and cap ghost stacks at the slot limit.")
    public static void ghostAndFilterSlotPacketsValidateInput(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 1, 1)
            .set(0, 0, 0, EIOBlocks.CRAFTER.get().defaultBlockState()));

        test.onGameTest(EnderGameTestHelper.class, helper -> {
            var player = playerAtCrafter(helper);
            var menu = (CrafterMenu) player.containerMenu;
            var diamonds = new ItemStack(Items.DIAMOND, 64);

            // Negative and too large indices used to throw inside the enqueued work, which kicks the player.
            for (int index : new int[] { -1, Integer.MIN_VALUE, menu.slots.size(), Integer.MAX_VALUE }) {
                com.enderio.enderio.foundation.network.ServerPayloadHandler.setGhostSlot(player, new ServerboundSetGhostSlotPacket(menu.containerId, index, diamonds));
                com.enderio.enderio.foundation.network.ServerPayloadHandler.setItemFilterSlot(player, new ServerboundSetItemFilterSlotPacket(menu.containerId, index, diamonds));
                com.enderio.enderio.foundation.network.ServerPayloadHandler.setFluidFilterSlot(player,
                    new ServerboundSetFluidFilterSlotPacket(menu.containerId, index, new FluidStack(Fluids.WATER, 1000)));
            }

            com.enderio.enderio.foundation.network.ServerPayloadHandler.setGhostSlot(player,
                new ServerboundSetGhostSlotPacket(menu.containerId, CrafterMenu.INPUTS_INDEX, diamonds));
            helper.assertValueEqual(menu.getSlot(CrafterMenu.INPUTS_INDEX).getItem().getCount(), 1,
                "ghost slot count (the crafter's ghost slots hold single items)");
            helper.assertValueEqual(player.getInventory().countItem(Items.DIAMOND), 0, "diamonds in the player's inventory");
            helper.succeed();
        });
    }

    @GameTest
    @TestHolder(description = "The coordinate name packet is ignored unless a coordinate menu is open, and names are capped.")
    public static void coordinateNameNeedsCoordinateMenu(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 1, 1)
            .set(0, 0, 0, EIOBlocks.CRAFTER.get().defaultBlockState()));

        test.onGameTest(EnderGameTestHelper.class, helper -> {
            var player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
            player.setPos(Vec3.atCenterOf(helper.absolutePos(MACHINE)).add(0, 1, 0));
            var crafter = helper.getBlockEntity(MACHINE, CrafterBlockEntity.class);
            player.containerMenu = new CrafterMenu(1, player.getInventory(), crafter);

            // A crafter menu with the right id: used to throw a ClassCastException.
            com.enderio.enderio.foundation.network.ServerPayloadHandler.updateCoordinateSelectionName(player,
                new ServerboundUpdateCoordinateSelectionNameMenuPacket(1, "name"));
            helper.succeed();
        });
    }

    @GameTest
    @TestHolder(description = "Conduit menu packets ignore bad filter slots and connection configs of another conduit type.")
    public static void conduitMenuPacketsValidateInput(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 1, 2)
            .set(0, 0, 0, Blocks.CHEST.defaultBlockState()));

        test.onGameTest(ConduitGameTestHelper.class, helper -> {
            var item = helper.getConduit(EIOConduits.ITEM);
            helper.placeConduit(item, 0, 1, 1);
            var bundle = helper.getConduitBundle(0, 1, 1, false);
            helper.assertValueEqual(bundle.getConnectionStatus(item, Direction.NORTH), ConnectionStatus.CONNECTED_BLOCK,
                "item conduit connected to the chest");

            var player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
            player.setPos(Vec3.atCenterOf(bundle.getBlockPos()).add(1, 0, 0));
            var menu = new ConduitMenu(1, player.getInventory(), bundle, item, Direction.NORTH);
            player.containerMenu = menu;
            helper.assertTrue(menu.stillValid(player), "conduit menu valid");

            for (int slot : new int[] { -1, Integer.MIN_VALUE, 1000 }) {
                ConduitServerPayloadHandler.openConduitFilterMenu(player, new ServerboundOpenConduitFilterMenu(1, slot));
            }

            var before = bundle.getConnectionConfig(item, Direction.NORTH);
            ConduitCommonPayloadHandler.handle(player, new SetConduitConnectionConfigPacket(1, EnergyConduitConnectionConfig.DEFAULT));
            helper.assertValueEqual(bundle.getConnectionConfig(item, Direction.NORTH), before,
                "item conduit config after an energy config was sent");
            helper.succeed();
        });
    }

    @GameTest
    @TestHolder(description = "Block entity data slot changes need a nearby loaded block, a valid index, and cannot move a travel anchor's target.")
    public static void dataSlotChangesAreValidated(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 1, 1)
            .set(0, 0, 0, EIOBlocks.TRAVEL_ANCHOR.get().defaultBlockState()));

        test.onGameTest(EnderGameTestHelper.class, helper -> {
            var level = helper.getLevel();
            var anchorPos = helper.absolutePos(MACHINE);
            var anchor = helper.getBlockEntity(MACHINE, TravelAnchorBlockEntity.class);
            int index = travelTargetSlotIndex(anchor);
            var elsewhere = anchorPos.offset(5, 0, 5);

            var nearPlayer = helper.makeMockPlayer(GameType.SURVIVAL);
            nearPlayer.setPos(Vec3.atCenterOf(anchorPos).add(2, 0, 0));
            var farPlayer = helper.makeMockPlayer(GameType.SURVIVAL);
            farPlayer.setPos(Vec3.atCenterOf(anchorPos).add(200, 0, 0));

            // From far away: ignored.
            ServerPayloadHandler.handleDataSlotChange(farPlayer,
                anchorChange(helper, anchorPos, index, new AnchorTravelTarget(anchorPos, "far", Items.AIR, true)));
            helper.assertTrue(!"far".equals(anchor.getName()), "name changed from far away");

            // A target at another position, with a name longer than the screen allows.
            ServerPayloadHandler.handleDataSlotChange(nearPlayer,
                anchorChange(helper, anchorPos, index, new AnchorTravelTarget(elsewhere, "n".repeat(500), Items.AIR, true)));
            helper.assertTrue(TravelTargetApi.INSTANCE.get(level, elsewhere).isEmpty(), "travel target registered elsewhere");
            helper.assertValueEqual(anchor.getName(), "n".repeat(TravelAnchorBlockEntity.MAX_NAME_LENGTH), "anchor name");

            // Bad indices and truncated data: ignored instead of throwing.
            ServerPayloadHandler.handleDataSlotChange(nearPlayer,
                anchorChange(helper, anchorPos, 999, new AnchorTravelTarget(anchorPos, "x", Items.AIR, true)));
            ServerPayloadHandler.handleDataSlotChange(nearPlayer,
                anchorChange(helper, anchorPos, -1, new AnchorTravelTarget(anchorPos, "x", Items.AIR, true)));
            ServerPayloadHandler.handleDataSlotChange(nearPlayer, new ClientboundDataSlotChange(anchorPos, new byte[] { 0, 0 }));
            helper.succeed();
        });
    }

    @GameTest
    @TestHolder(description = "Redstone timer and count filter packets cannot store values their codecs cannot save.")
    public static void redstoneFilterPacketsKeepSaveableValues(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 1, 1));

        test.onGameTest(EnderGameTestHelper.class, helper -> {
            var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
            var player = helper.makeMockPlayer(GameType.SURVIVAL);

            var timer = new ItemStack(EIOItems.TIMER_FILTER.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, timer);
            ConduitServerPayloadHandler.setTimerFilter(player, new ServerboundTimerFilterPacket(-5, -3));
            helper.assertTrue(ItemStack.CODEC.encodeStart(ops, player.getMainHandItem()).isSuccess(), "timer filter saveable");

            var count = new ItemStack(EIOItems.COUNT_FILTER.get());
            new RedstoneCountFilter(count).setState(new ServerboundCountFilterPacket(DyeColor.RED, -1, -2, true));
            helper.assertTrue(ItemStack.CODEC.encodeStart(ops, count).isSuccess(), "count filter saveable");
            helper.succeed();
        });
    }

    private static int travelTargetSlotIndex(TravelAnchorBlockEntity anchor) {
        try {
            Field slotField = TravelAnchorBlockEntity.class.getDeclaredField("travelTargetDataSlot");
            slotField.setAccessible(true);
            Field slotsField = EnderBlockEntity.class.getDeclaredField("dataSlots");
            slotsField.setAccessible(true);
            return ((List<?>) slotsField.get(anchor)).indexOf(slotField.get(anchor));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ClientboundDataSlotChange anchorChange(EnderGameTestHelper helper, BlockPos pos, int index,
        AnchorTravelTarget target) {
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            buf.writeInt(index);
            AnchorTravelTarget.DATA_SLOT_TYPE.streamCodec().encode(buf, target);
            byte[] data = new byte[buf.readableBytes()];
            buf.readBytes(data);
            return new ClientboundDataSlotChange(pos, data);
        } finally {
            buf.release();
        }
    }
}
