package com.enderio.enderio;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

public class AlphaWarning {
    /**
     * Registered for physical clients only (integrated server), as before the platform split.
     */
    public static void playerJoin(ServerPlayer player) {
        player.sendSystemMessage(Component
            .literal("[Warning] Ender IO is in alpha - expect bugs and take backups often!")
            .withStyle(ChatFormatting.YELLOW));
    }
}
