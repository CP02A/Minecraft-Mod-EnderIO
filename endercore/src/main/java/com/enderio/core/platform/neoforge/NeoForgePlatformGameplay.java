package com.enderio.core.platform.neoforge;

import com.enderio.core.platform.PlatformGameplay;
import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Either;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.SpecialPlantable;
import net.neoforged.neoforge.common.extensions.IOwnedSpawner;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

public final class NeoForgePlatformGameplay implements PlatformGameplay {
    @Override
    public ServerPlayer createFakePlayer(ServerLevel level, GameProfile profile) {
        return new FakePlayer(level, profile);
    }

    @Override
    public boolean isSpecialPlantable(Item item) {
        return item instanceof SpecialPlantable;
    }

    @Override
    public boolean finalizeSpawnerSpawn(Mob mob, ServerLevel level, DifficultyInstance difficulty,
        EntitySpawnReason reason, BlockEntity spawner, boolean finalizeSpawn) {
        IOwnedSpawner owner = () -> Either.left(spawner);
        FinalizeSpawnEvent event = EventHooks.finalizeMobSpawnSpawner(mob, level, difficulty, reason, null, owner,
            false);
        if (event.isSpawnCancelled()) {
            return false;
        }

        if (finalizeSpawn) {
            EventHooks.finalizeMobSpawn(mob, level, event.getDifficulty(), event.getSpawnType(), event.getSpawnData());
        }

        return true;
    }
}
