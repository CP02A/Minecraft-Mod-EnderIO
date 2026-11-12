package com.enderio.enderio.mixin;

import com.enderio.enderio.foundation.migration.RetiredFeatureFlags;
import com.mojang.serialization.Dynamic;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Drops Ender IO's retired feature flags from {@code level.dat} before vanilla reads the world's data configuration
 * (see {@link RetiredFeatureFlags}).
 */
@Mixin(LevelStorageSource.class)
public class LevelStorageSourceMixin {

    @ModifyVariable(method = "readDataConfig", at = @At("HEAD"), argsOnly = true)
    private static Dynamic<?> enderio$dropRetiredFeatureFlags(Dynamic<?> levelData) {
        return RetiredFeatureFlags.strip(levelData);
    }
}
