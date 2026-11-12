package com.enderio.core.platform.fabric.mixin.client;

import com.enderio.core.platform.fabric.client.BlockStateTypeKeys;
import com.google.gson.JsonElement;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.resources.model.BlockStateModelLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Shared (NeoForge-generated) blockstate files name endercore-registered custom model types with {@code "type"};
 * Fabric reads {@code "fabric:type"}. See {@link BlockStateTypeKeys}. Client only.
 */
@Mixin(BlockStateModelLoader.class)
abstract class BlockStateModelLoaderMixin {
    @ModifyExpressionValue(method = "lambda$loadBlockStates$2", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/util/StrictJsonParser;parse(Ljava/io/Reader;)Lcom/google/gson/JsonElement;"))
    private static JsonElement endercore$neoForgeTypeKeys(JsonElement json) {
        return BlockStateTypeKeys.toFabric(json);
    }
}
