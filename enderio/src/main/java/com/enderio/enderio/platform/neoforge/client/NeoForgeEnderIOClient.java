package com.enderio.enderio.platform.neoforge.client;

import com.enderio.enderio.client.EnderIOClient;
import com.enderio.enderio.client.content.conduits.ConduitBundleClientEffects;
import com.enderio.enderio.init.EIOBlocks;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.extensions.common.IClientBlockExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/**
 * enderio's NeoForge client setup, called by {@code NeoForgeEnderIO} on the physical client after the shared
 * construction (previously the {@code @Mod(dist = CLIENT)} class {@code EnderIOClient}). Shared client registrations
 * are in {@link EnderIOClient#init}; this adds the NeoForge-only client extensions.
 */
public final class NeoForgeEnderIOClient {

    private NeoForgeEnderIOClient() {
    }

    public static void init(ModContainer modContainer, IEventBus modEventBus) {
        // TODO: Re-enable after config rework.
//        modContainer.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        EnderIOClient.init();
        modEventBus.addListener(NeoForgeEnderIOClient::registerClientExtensions);
    }

    private static void registerClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerBlock(ConduitBundleExtension.INSTANCE, EIOBlocks.CONDUIT_BUNDLE);
    }

    /**
     * Conduit bundle hit and break effects ({@link ConduitBundleClientEffects}).
     */
    private static final class ConduitBundleExtension implements IClientBlockExtensions {
        static final ConduitBundleExtension INSTANCE = new ConduitBundleExtension();

        @Override
        public boolean addHitEffects(BlockState state, Level level, BlockPos pos, Direction face, ParticleEngine manager) {
            return ConduitBundleClientEffects.addHitEffects(state, level, pos, face);
        }

        @Override
        public boolean addDestroyEffects(BlockState state, Level level, BlockPos pos, ParticleEngine manager) {
            return ConduitBundleClientEffects.addDestroyEffects(state, level, pos);
        }

        @Override
        public boolean playBreakSound(BlockState state, Level level, BlockPos pos) {
            return ConduitBundleClientEffects.playBreakSound(state, level, pos);
        }
    }
}
