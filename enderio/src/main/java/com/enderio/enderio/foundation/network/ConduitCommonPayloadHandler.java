package com.enderio.enderio.foundation.network;

import com.enderio.enderio.content.conduits.menu.ConduitMenu;
import com.enderio.enderio.foundation.network.packets.SetConduitConnectionConfigPacket;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class ConduitCommonPayloadHandler {
    private static final ConduitCommonPayloadHandler INSTANCE = new ConduitCommonPayloadHandler();

    public void handle(SetConduitConnectionConfigPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> handle(context.player(), packet));
    }

    /**
     * Both directions: the server sends the config to the client's menu, the client sends edits back. On the server,
     * the menu must still be valid; {@link ConduitMenu#handleConnectionConfigUpdate} ignores configs of other conduit
     * types.
     */
    public static void handle(Player player, SetConduitConnectionConfigPacket packet) {
        if (packet.containerId() == player.containerMenu.containerId && !player.isSpectator()
            && player.containerMenu instanceof ConduitMenu menu && (player.level().isClientSide() || menu.stillValid(player))) {
            menu.handleConnectionConfigUpdate(packet);
        }
    }

    public static ConduitCommonPayloadHandler getInstance() {
        return INSTANCE;
    }
}
