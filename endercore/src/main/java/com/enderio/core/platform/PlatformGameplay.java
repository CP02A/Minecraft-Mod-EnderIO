package com.enderio.core.platform;

import com.mojang.authlib.GameProfile;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Gameplay hooks that only exist as loader extensions: fake players, loader plantables and mob spawn events.
 */
public interface PlatformGameplay {

    /**
     * Creates a fake player for machines that act like a player (farming, mob attraction).
     * <p>
     * NeoForge: {@code new FakePlayer(level, profile)} (a new instance per call). Fabric: {@code FakePlayer.get(level,
     * profile)}. Callers keep the returned player and must not add it to the level.
     */
    ServerPlayer createFakePlayer(ServerLevel level, GameProfile profile);

    /**
     * @return whether the item can plant itself without being a {@code BlockItem} (NeoForge {@code SpecialPlantable}).
     *         Fabric: always false (there is no equivalent; such items are block items there).
     */
    boolean isSpecialPlantable(Item item);

    /**
     * Fires the loader's spawn events for a mob spawned by a spawner-like block entity, before it is added to the
     * level.
     * <p>
     * NeoForge: {@code EventHooks.finalizeMobSpawnSpawner} with {@code spawner} as owner and without the default
     * finalization; if not cancelled and {@code finalizeSpawn}, {@code EventHooks.finalizeMobSpawn} (another
     * {@code FinalizeSpawnEvent}, then {@code Mob#finalizeSpawn}) with the values the first event left. Fabric: no
     * event; if {@code finalizeSpawn}, {@code mob.finalizeSpawn(level, difficulty, reason, null)}.
     *
     * @return false if another mod cancelled the spawn.
     */
    boolean finalizeSpawnerSpawn(Mob mob, ServerLevel level, DifficultyInstance difficulty, EntitySpawnReason reason,
        BlockEntity spawner, boolean finalizeSpawn);
}
