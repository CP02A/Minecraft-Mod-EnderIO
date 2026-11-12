package com.enderio.enderio.client.content.conduits;

import com.enderio.core.platform.client.ClientServices;
import com.enderio.enderio.content.conduits.probe.ConduitProbeItem;
import com.enderio.enderio.init.EIOItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

public class ConduitProbeScrollListener {
    public static void register() {
        ClientServices.CLIENT.onMouseScroll(ConduitProbeScrollListener::onMouseScroll);
    }

    /**
     * @return true to consume the scroll.
     */
    private static boolean onMouseScroll(double scrollDeltaX, double scrollDeltaY) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }

        // Supports vertical and horizontal scrolling
        if ((scrollDeltaX != 0 || scrollDeltaY != 0) && player.isShiftKeyDown()) {
            ItemStack mainHandStack = player.getMainHandItem();
            if (mainHandStack.is(EIOItems.CONDUIT_PROBE)) {
                ConduitProbeItem.switchState(player, mainHandStack);
                return true;
            }
        }

        return false;
    }
}
