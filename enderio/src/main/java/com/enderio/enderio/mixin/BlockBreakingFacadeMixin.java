package com.enderio.enderio.mixin;

import com.enderio.enderio.content.conduits.bundle.ConduitBundleBlockEntity;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Makes the block breaking overlay of a conduit bundle with a facade use the facade's model. Without this, it would
 * use the model of the conduit bundle, which renders nothing when the level is not available (and is invisible in
 * most cases anyway).
 */
@Mixin(LevelExtractor.class)
public class BlockBreakingFacadeMixin {
    @Shadow
    @Nullable
    private ClientLevel level;

    @ModifyExpressionValue(method = "extractBlockDestroyAnimation", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState enderio$useFacadeState(BlockState original, @com.llamalad7.mixinextras.sugar.Local BlockPos pos) {
        ClientLevel clientLevel = this.level;
        if (clientLevel == null) {
            return original;
        }

        var facadesForDim = ConduitBundleBlockEntity.FACADES.get(clientLevel.dimension());
        if (facadesForDim != null) {
            BlockState facadeState = facadesForDim.get(pos.asLong());
            if (facadeState != null) {
                return facadeState;
            }
        }

        return original;
    }
}
