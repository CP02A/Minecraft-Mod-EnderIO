package com.enderio.enderio.compat.jade;

import com.enderio.enderio.EnderIO;
import com.enderio.enderio.api.conduits.bundle.ConduitBundle;
import com.enderio.enderio.client.content.conduits.model.facades.FacadeUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

@WailaPlugin
public class EIOJadePlugin implements IWailaPlugin {

    public static final Identifier SOUL_BOUND_COMPONENT = EnderIO.rl("soul_bound");

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        // Jade 26.x always uses the picked result (clone item stack) for block names, so the conduit bundle no longer
        // needs registration.usePickedResult.

        // Completely replace the block accessor with the facade block if it exists.
        // This prevents any special widgets (such as exposed capabilities like energy) from appearing when covered by a facade.
        registration.addRayTraceCallback((hitResult, accessor, originalAccessor) -> {
            if (accessor instanceof BlockAccessor blockAccessor) {
                if (blockAccessor.getBlockEntity() instanceof ConduitBundle conduitBundle && conduitBundle.hasFacade()
                    && FacadeUtil.areFacadesVisible(blockAccessor.getPlayer())) {
                    // Jade 26.x removed fakeBlock: show the facade's block state without a block entity instead.
                    return registration.blockAccessor()
                        .from(blockAccessor)
                        .blockState(conduitBundle.getFacadeBlock().defaultBlockState())
                        .blockEntity(() -> null)
                        .build();
                }
            }
            return accessor;
        });

        registration.registerBlockComponent(SoulBoundComponentProvider.INSTANCE, Block.class);
    }

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(SoulBoundComponentProvider.Data.INSTANCE, Block.class);
    }
}
