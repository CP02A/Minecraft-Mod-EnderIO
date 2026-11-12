package com.enderio.core.platform.fabric.mixin;

import com.enderio.core.platform.fabric.FabricFeatureFlags;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.flag.FeatureFlagRegistry;
import net.minecraft.world.flag.FeatureFlags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Adds the custom feature flags mods declare ({@link FabricFeatureFlags}) to vanilla's {@code main} universe right
 * before {@code FeatureFlags.REGISTRY} is built, where NeoForge calls its {@code FeatureFlagLoader}.
 */
@Mixin(FeatureFlags.class)
public abstract class FeatureFlagsMixin {
    @WrapOperation(method = "<clinit>", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/flag/FeatureFlagRegistry$Builder;build()Lnet/minecraft/world/flag/FeatureFlagRegistry;"))
    private static FeatureFlagRegistry endercore$addModdedFlags(FeatureFlagRegistry.Builder builder,
        Operation<FeatureFlagRegistry> original) {
        FabricFeatureFlags.loadModdedFlags(builder);
        return original.call(builder);
    }
}
