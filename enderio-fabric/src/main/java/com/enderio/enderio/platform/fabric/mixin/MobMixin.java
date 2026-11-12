package com.enderio.enderio.platform.fabric.mixin;

import com.enderio.enderio.content.machines.obelisks.aversion.AversionObeliskManager;
import com.enderio.enderio.content.machines.obelisks.relocator.RelocatorObeliskManager;
import com.enderio.enderio.platform.fabric.SpawnCancellable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * NeoForge: {@code FinalizeSpawnEvent} (relocator and aversion obelisks). The hooks run when a mob is finalized for
 * spawning; a spawn the aversion obelisk cancels is marked and then refused by {@code ServerLevelMixin} when it is
 * added to the level.
 */
@Mixin(Mob.class)
public abstract class MobMixin implements SpawnCancellable {
    @Unique
    private boolean enderio$spawnCancelled;

    @Inject(method = "finalizeSpawn", at = @At("HEAD"))
    private void enderio$onFinalizeSpawn(ServerLevelAccessor levelAccessor, DifficultyInstance difficulty,
        EntitySpawnReason reason, @Nullable SpawnGroupData groupData, CallbackInfoReturnable<SpawnGroupData> cir) {
        Mob self = (Mob) (Object) this;
        ServerLevel level = levelAccessor.getLevel();
        if (AversionObeliskManager.onFinalizeSpawn(self, level, reason, self.getX(), self.getY(), self.getZ())) {
            enderio$spawnCancelled = true;
            return;
        }

        RelocatorObeliskManager.onFinalizeSpawn(self, level, reason, self.getX(), self.getY(), self.getZ());
    }

    @Override
    public boolean enderio$isSpawnCancelled() {
        return enderio$spawnCancelled;
    }
}
