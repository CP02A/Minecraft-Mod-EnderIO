package com.enderio.enderio.foundation.network;

import com.enderio.enderio.api.EnderIOCapabilities;
import com.enderio.enderio.content.conduits.bundle.ConduitBundleBlockEntity;
import com.enderio.enderio.content.conduits.menu.ConduitMenu;
import com.enderio.enderio.content.conduits.probe.ConduitProbeItem;
import com.enderio.enderio.content.filters.redstone.DoubleRedstoneChannel;
import com.enderio.enderio.content.filters.redstone.RedstoneCountFilter;
import com.enderio.enderio.content.filters.redstone.RedstoneTimerFilter;
import com.enderio.enderio.foundation.network.packets.ServerboundCountFilterPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundDoubleChannelPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundOpenConduitFilterMenu;
import com.enderio.enderio.foundation.network.packets.ServerboundSyncProbeStatePacket;
import com.enderio.enderio.foundation.network.packets.ServerboundTimerFilterPacket;
import com.enderio.enderio.init.EIOItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class ConduitServerPayloadHandler {
    private static final ConduitServerPayloadHandler INSTANCE = new ConduitServerPayloadHandler();

    public static ConduitServerPayloadHandler getInstance() {
        return INSTANCE;
    }

    public void handleDoubleChannelFilter(ServerboundDoubleChannelPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            ItemStack mainHandItem = context.player().getMainHandItem();
            Object channels = EnderIOCapabilities.REDSTONE_INSERT_FILTER.find(mainHandItem, null);
            if (channels == null) {
                channels = EnderIOCapabilities.REDSTONE_EXTRACT_FILTER.find(mainHandItem, null);
            }

            if (channels instanceof DoubleRedstoneChannel doubleRedstoneChannel) {
                doubleRedstoneChannel.setChannels(packet.channel1(), packet.channel2());
            }
        });
    }

    public void handleTimerFilter(ServerboundTimerFilterPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> setTimerFilter(context.player(), packet));
    }

    public static void setTimerFilter(Player player, ServerboundTimerFilterPacket packet) {
        ItemStack mainHandItem = player.getMainHandItem();
        var channels = EnderIOCapabilities.REDSTONE_EXTRACT_FILTER.find(mainHandItem, null);
        if (channels instanceof RedstoneTimerFilter timer) {
            // Client input: values outside the codec's range would make the item unsaveable.
            int maxTicks = Math.max(1, packet.maxTicks());
            timer.setTimer(Math.clamp(packet.ticks(), 0, maxTicks), maxTicks);
        }
    }

    public void handleCountFilter(ServerboundCountFilterPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            ItemStack mainHandItem = context.player().getMainHandItem();
            var channels = EnderIOCapabilities.REDSTONE_INSERT_FILTER.find(mainHandItem, null);
            if (channels instanceof RedstoneCountFilter count) {
                count.setState(packet);
            }
        });
    }

    public void handle(ServerboundOpenConduitFilterMenu packet, IPayloadContext context) {
        context.enqueueWork(() -> openConduitFilterMenu(context.player(), packet));
    }

    public static void openConduitFilterMenu(Player player, ServerboundOpenConduitFilterMenu packet) {
        // TODO: Spectator viewing filter menus is broken lol
        if (packet.containerId() == player.containerMenu.containerId && !player.isSpectator()
            && player.containerMenu instanceof ConduitMenu menu && menu.stillValid(player)) {
            // tryOpenFilterMenu checks the slot index.
            menu.tryOpenFilterMenu(packet.slot());
        }
    }

    public void handle(ServerboundSyncProbeStatePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            ItemStack heldStack = context.player().getMainHandItem();

            // Sanity check before updating item
            if (heldStack.is(EIOItems.CONDUIT_PROBE)) {
                ConduitProbeItem.setState(context.player(), heldStack, packet.state());
            }
        });
    }
}
