package com.enderio.core.platform;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;

/**
 * Gameplay hooks that only exist as loader extensions: fake players, loader plantables, mob spawn events and the fire
 * spreading hooks of lava-like fluids.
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

    /**
     * Lets other mods change a block a fluid is about to place (fire from a lava-like fluid, stone from lava meeting
     * water), as vanilla's {@code LavaFluid} does on the loader.
     * <p>
     * NeoForge: {@code EventHooks.fireFluidPlaceBlockEvent} ({@code BlockEvent.FluidPlaceBlockEvent}). Fabric: no
     * event, returns {@code state}.
     *
     * @param pos       where the block is placed
     * @param liquidPos the fluid causing it
     * @return the block to place.
     */
    BlockState onFluidPlaceBlock(LevelAccessor level, BlockPos pos, BlockPos liquidPos, BlockState state);

    /**
     * Whether a face of a block can catch fire from lava.
     * <p>
     * NeoForge: the position- and face-aware {@code BlockState#ignitedByLava(level, pos, face)} extension. Fabric:
     * vanilla's {@code state.ignitedByLava()}.
     */
    boolean isIgnitedByLava(BlockState state, BlockGetter level, BlockPos pos, Direction face);

    /**
     * Adds the stack a loot context is evaluated for, where the loader has a parameter for it (fuel burn times,
     * conditions on the queried item).
     * <p>
     * NeoForge: {@code withOptionalParameter(NeoForgeLootContextParams.QUERIED_STACK, stack)}. Fabric: nothing (no
     * such parameter).
     *
     * @return {@code builder}.
     */
    LootParams.Builder withQueriedStack(LootParams.Builder builder, ItemStack stack);
}
