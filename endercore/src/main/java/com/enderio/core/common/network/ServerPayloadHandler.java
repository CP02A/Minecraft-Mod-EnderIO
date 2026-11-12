package com.enderio.core.common.network;

import com.enderio.core.common.blockentity.EnderBlockEntity;
import com.enderio.core.common.menu.BaseEnderMenu;
import com.enderio.core.common.network.menu.ServerboundSetSyncSlotDataPacket;
import io.netty.buffer.Unpooled;
import net.minecraft.network.RegistryFriendlyByteBuf;
import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.slf4j.Logger;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class ServerPayloadHandler {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final ServerPayloadHandler INSTANCE = new ServerPayloadHandler();

    public static ServerPayloadHandler getInstance() {
        return INSTANCE;
    }

    /**
     * How far beyond the player's block interaction range data slot changes are accepted. They come from machine
     * screens (IO config, redstone control, travel anchor settings), which the player opened near the block.
     */
    public static final double DATA_SLOT_CHANGE_RANGE = 16;

    public void handleDataSlotChange(ClientboundDataSlotChange change, IPayloadContext context) {
        context.enqueueWork(() -> handleDataSlotChange(context.player(), change));
    }

    /**
     * The position must be loaded and near the player (it used to load chunks and change block entities anywhere),
     * and a bad slot index or buffer from the client is ignored instead of throwing.
     */
    public static void handleDataSlotChange(Player player, ClientboundDataSlotChange change) {
        var level = player.level();
        if (!level.isLoaded(change.pos()) || !player.isWithinBlockInteractionRange(change.pos(), DATA_SLOT_CHANGE_RANGE)) {
            return;
        }

        BlockEntity be = level.getBlockEntity(change.pos());
        if (be instanceof EnderBlockEntity enderBlockEntity) {
            var buf = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(change.updateData()),
                    level.registryAccess());
            try {
                enderBlockEntity.serverHandleBufferChange(buf);
            } catch (RuntimeException e) {
                LOGGER.debug("Ignoring a bad data slot change from {} at {}", player.getName().getString(), change.pos(), e);
            } finally {
                buf.release(); // release the buffer safely
            }
        }
    }

    public void handleSetSyncSlotDataPacket(ServerboundSetSyncSlotDataPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu.containerId == packet.containerId()) {
                if (context.player().containerMenu instanceof BaseEnderMenu enderMenu) {
                    enderMenu.serverHandleIncomingPayload(packet.index(), packet.payload());
                }
            }
        });
    }
}
