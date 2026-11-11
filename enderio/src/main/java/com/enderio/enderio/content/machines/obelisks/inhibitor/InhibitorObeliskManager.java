package com.enderio.enderio.content.machines.obelisks.inhibitor;

import net.minecraft.world.entity.Entity;
import com.enderio.enderio.content.machines.obelisks.ObeliskAreaManager;
import com.enderio.enderio.init.EIOAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.Set;

public class InhibitorObeliskManager extends ObeliskAreaManager<InhibitorObeliskBlockEntity> {

    public static InhibitorObeliskManager getManager(ServerLevel level) {
        return level.getData(EIOAttachments.INHIBITOR_OBELISK_MANAGER);
    }

    /**
     * Called before an entity teleports.
     *
     * @param command whether a command (/tp, /spreadplayers) teleports the entity; obelisks ignore those.
     * @return true if an inhibitor obelisk blocks the teleport.
     */
    public static boolean shouldCancelTeleport(Entity entity, boolean command, double prevX, double prevY, double prevZ,
        double targetX, double targetY, double targetZ) {
        if (!(entity.level() instanceof ServerLevel serverLevel)) {
            return false;
        }

        // don't work on server commands
        if (command) {
            return false;
        }

        // If there is no obelisk manager, there is nothing to do.
        if (!serverLevel.hasData(EIOAttachments.INHIBITOR_OBELISK_MANAGER)) {
            return false;
        }

        var target = new BlockPos((int) targetX, (int) targetY, (int) targetZ);

        var obeliskManager = getManager(serverLevel);

        Set<InhibitorObeliskBlockEntity> obelisks = obeliskManager.getObelisksFor(target);
        if (obelisks.isEmpty()) {
            var prev = new BlockPos((int) prevX, (int) prevY, (int) prevZ);
            obelisks = obeliskManager.getObelisksFor(prev);
            if (obelisks.isEmpty()) {
                return false;
            }
        }

        for (InhibitorObeliskBlockEntity obelisk : obelisks) {
            if (obelisk.shouldCancelTeleport(prevX, prevY, prevZ, targetX, targetY, targetZ)) {
                return true;
            }
        }

        return false;
    }
}
