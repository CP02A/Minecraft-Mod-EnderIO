package com.enderio.core.platform.neoforge;

import com.enderio.core.platform.PlatformGameplay;
import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Either;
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
import net.neoforged.neoforge.common.SpecialPlantable;
import net.neoforged.neoforge.common.extensions.IOwnedSpawner;
import net.neoforged.neoforge.common.loot.NeoForgeLootContextParams;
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

    @Override
    public BlockState onFluidPlaceBlock(LevelAccessor level, BlockPos pos, BlockPos liquidPos, BlockState state) {
        return EventHooks.fireFluidPlaceBlockEvent(level, pos, liquidPos, state);
    }

    @Override
    public boolean isIgnitedByLava(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        return state.ignitedByLava(level, pos, face);
    }

    @Override
    public LootParams.Builder withQueriedStack(LootParams.Builder builder, ItemStack stack) {
        return builder.withOptionalParameter(NeoForgeLootContextParams.QUERIED_STACK, stack);
    }
}
