package com.enderio.core.platform.fabric.mixin.client;

import com.enderio.core.platform.fabric.client.FabricClientHooks;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.object.skull.SkullModelBase;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.world.level.block.SkullBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * {@code PlatformClient#registerSkullModel}: models of registered (modded) skull types, where NeoForge's
 * {@code ClientHooks.getModdedSkullModel} is called. Vanilla types are never registered, so they are unaffected.
 * The textures go into the public {@code SkullBlockRenderer.SKIN_BY_TYPE} map. Client only.
 */
@Mixin(SkullBlockRenderer.class)
abstract class SkullBlockRendererMixin {
    @Inject(method = "createModel", at = @At("HEAD"), cancellable = true)
    private static void endercore$createModdedSkullModel(EntityModelSet modelSet, SkullBlock.Type type,
        CallbackInfoReturnable<SkullModelBase> cir) {
        SkullModelBase model = FabricClientHooks.createSkullModel(modelSet, type);
        if (model != null) {
            cir.setReturnValue(model);
        }
    }
}
