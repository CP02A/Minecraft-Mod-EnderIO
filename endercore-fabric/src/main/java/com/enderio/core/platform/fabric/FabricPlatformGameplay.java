package com.enderio.core.platform.fabric;

import com.enderio.core.platform.PlatformGameplay;
import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Fabric has no plantable extension and no spawn events: spawner spawns are never cancelled.
 */
public final class FabricPlatformGameplay implements PlatformGameplay {
    @Override
    public ServerPlayer createFakePlayer(ServerLevel level, GameProfile profile) {
        // Cached per level and profile by Fabric API (NeoForge creates a new instance per call).
        return FakePlayer.get(level, profile);
    }

    @Override
    public boolean isSpecialPlantable(Item item) {
        return false;
    }

    @Override
    public boolean finalizeSpawnerSpawn(Mob mob, ServerLevel level, DifficultyInstance difficulty,
        EntitySpawnReason reason, BlockEntity spawner, boolean finalizeSpawn) {
        if (finalizeSpawn) {
            mob.finalizeSpawn(level, difficulty, reason, null);
        }

        return true;
    }
}
