package com.enderio.enderio.content.machines.obelisks.aversion;

import net.minecraft.world.entity.Mob;
import com.enderio.enderio.content.machines.obelisks.ObeliskAreaManager;
import com.enderio.enderio.init.EIOAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;

import java.util.Set;

public class AversionObeliskManager extends ObeliskAreaManager<AversionObeliskBlockEntity> {

    public static AversionObeliskManager getManager(ServerLevel serverLevel) {
        return serverLevel.getData(EIOAttachments.AVERSION_OBELISK_MANAGER);
    }

    /**
     * Called when a mob finishes spawning.
     *
     * @return true if an obelisk handled the spawn (the spawn must be cancelled).
     */
    public static boolean onFinalizeSpawn(Mob entity, ServerLevel level, EntitySpawnReason spawnType, double x, double y,
        double z) {
        // Only affects natural spawns
        if (spawnType != EntitySpawnReason.NATURAL) {
            return false;
        }

        // If there is no obelisk manager, there is nothing to do.
        if (!level.hasData(EIOAttachments.AVERSION_OBELISK_MANAGER)) {
            return false;
        }

        var pos = new BlockPos((int) x, (int) y, (int) z);
        var obeliskManager = getManager(level);

        Set<AversionObeliskBlockEntity> obelisks = obeliskManager.getObelisksFor(pos);
        if (obelisks.isEmpty()) {
            return false;
        }

        for (AversionObeliskBlockEntity obelisk : obelisks) {
            if (obelisk.handleSpawnEvent(entity, x, y, z)) {
                return true;
            }
        }

        return false;
    }
}
