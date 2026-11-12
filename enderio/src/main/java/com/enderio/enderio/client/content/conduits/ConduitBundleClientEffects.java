package com.enderio.enderio.client.content.conduits;

import com.enderio.enderio.platform.EnderIOServices;
import net.minecraft.core.Direction;
import com.enderio.enderio.api.conduits.bundle.ConduitBundle;
import com.enderio.enderio.client.content.conduits.model.facades.ClientFacadeVisibility;
import com.enderio.enderio.content.conduits.bundle.ConduitBundleBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Hit and break effects of the conduit bundle block: particles of the conduit that was hit, and the facade's sounds.
 * Loader hooks: NeoForge {@code IClientBlockExtensions} ({@code platform.neoforge.client.NeoForgeEnderIOClient}).
 * Each method returns true if it replaced the vanilla effect.
 */
public final class ConduitBundleClientEffects {

    private ConduitBundleClientEffects() {
    }

    public static boolean addHitEffects(BlockState state, Level level, BlockPos pos, Direction face) {
        // The hit position is no longer passed in; use the client's current hit result.
        HitResult target = Minecraft.getInstance().hitResult;
        if (!(target instanceof BlockHitResult blockHitResult) || !blockHitResult.getBlockPos().equals(pos)) {
            return false;
        }

        if (level.getBlockEntity(blockHitResult.getBlockPos()) instanceof ConduitBundleBlockEntity conduitBundle) {
            if (conduitBundle.hasFacade() && ClientFacadeVisibility.areFacadesVisible()) {
                return false;
            }

            var conduit = conduitBundle.getShape().getConduit(blockHitResult.getBlockPos(), target);
            if (conduit != null) {
                ConduitBreakParticle.addCrackEffects(blockHitResult.getBlockPos(), state, conduit.value(),
                        blockHitResult.getDirection());
            }

            return true;
        }

        return false;
    }

    public static boolean addDestroyEffects(BlockState state, Level level, BlockPos pos) {
        // Use vanilla particles if we have a visible facade.
        // Conduit break particles are handled by the BE.
        if (level.getBlockEntity(pos) instanceof ConduitBundle conduitBundle) {
            return !(conduitBundle.hasFacade() && ClientFacadeVisibility.areFacadesVisible());
        }

        // Not a bundle
        return false;
    }

    public static boolean playBreakSound(BlockState state, Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof ConduitBundleBlockEntity conduitBundle) {
            // Get default conduit sound
            var player = Minecraft.getInstance().player;
            SoundType soundType = EnderIOServices.EXTENSIONS.getSoundType(state, level, pos, player);

            // Get facade sound.
            if (conduitBundle.hasFacade()) {
                var facadeBlock = conduitBundle.getFacadeBlock();
                if (ClientFacadeVisibility.areFacadesVisible()) {
                    soundType = EnderIOServices.EXTENSIONS.getSoundType(facadeBlock.defaultBlockState(), level, pos, player);
                }
            }

            level.playSound(player, pos, soundType.getBreakSound(), SoundSource.BLOCKS,
                (soundType.getVolume() + 1.0F) / 2.0F, soundType.getPitch() * 0.8F);
            return true;
        }

        return false;
    }
}
