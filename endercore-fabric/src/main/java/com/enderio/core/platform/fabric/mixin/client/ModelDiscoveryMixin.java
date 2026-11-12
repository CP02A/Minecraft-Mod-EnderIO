package com.enderio.core.platform.fabric.mixin.client;

import com.enderio.core.platform.fabric.client.model.FabricCompositeModel;
import net.minecraft.client.resources.model.ModelDiscovery;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/**
 * Vanilla discovers (and lets {@code ModelBaker#getModel} return) only roots and their {@code parent} chains. The
 * children of an {@link FabricCompositeModel} (NeoForge's composite loader) are other models, so they are added as
 * roots right after the loaded models are known. Only composite models are affected. Client only.
 */
@Mixin(ModelDiscovery.class)
abstract class ModelDiscoveryMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void endercore$discoverCompositeChildren(Map<Identifier, UnbakedModel> models, UnbakedModel missingModel,
        CallbackInfo ci) {
        ModelDiscovery discovery = (ModelDiscovery) (Object) this;
        for (UnbakedModel model : models.values()) {
            if (model instanceof FabricCompositeModel composite) {
                discovery.addRoot(resolver -> composite.dependencies().forEach(resolver::markDependency));
            }
        }
    }
}
