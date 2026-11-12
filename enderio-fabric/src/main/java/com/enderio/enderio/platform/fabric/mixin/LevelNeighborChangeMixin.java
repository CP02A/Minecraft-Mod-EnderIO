package com.enderio.enderio.platform.fabric.mixin;

import com.enderio.enderio.platform.fabric.FabricExtensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * NeoForge's {@code IBlockExtension#onNeighborChange}: when a block entity changes (and vanilla updates comparators
 * around it), the six neighbours are told. NeoForge calls it from the patched
 * {@code Level#updateNeighbourForOutputSignal}; here the blocks with an Ender IO override get the call before
 * vanilla's comparator updates. Ender IO uses it to refresh redstone and push target caches of machines.
 */
@Mixin(Level.class)
public abstract class LevelNeighborChangeMixin {
    @Inject(method = "updateNeighbourForOutputSignal", at = @At("HEAD"))
    private void enderio$onNeighborChange(BlockPos pos, Block changedBlock, CallbackInfo ci) {
        Level self = (Level) (Object) this;
        for (Direction direction : Direction.values()) {
            BlockPos neighbor = pos.relative(direction);
            if (self.hasChunkAt(neighbor)) {
                BlockState state = self.getBlockState(neighbor);
                FabricExtensions.neighborChange(state, self, neighbor, pos);
            }
        }
    }
}
