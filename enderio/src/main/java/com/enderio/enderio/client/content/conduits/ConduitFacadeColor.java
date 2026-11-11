package com.enderio.enderio.client.content.conduits;

import com.enderio.enderio.client.content.conduits.model.facades.ClientFacadeVisibility;
import com.enderio.enderio.content.conduits.bundle.ConduitBundleBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Tints for the conduit bundle block. Tint indices 0-15 are dye colours (IO channel markers); facade quads are moved to
 * {@link #FACADE_TINT_OFFSET} and up and use the facade block's tints.
 */
public final class ConduitFacadeColor {
    public static final int FACADE_TINT_OFFSET = DyeColor.values().length;
    private static final int FACADE_TINT_COUNT = 8;

    private ConduitFacadeColor() {
    }

    public static int moveTintIndex(int original) {
        return original + FACADE_TINT_OFFSET;
    }

    public static List<BlockTintSource> tintSources() {
        List<BlockTintSource> sources = new ArrayList<>();
        for (DyeColor color : DyeColor.values()) {
            int rgb = color.getTextureDiffuseColor();
            sources.add(state -> rgb);
        }

        for (int i = 0; i < FACADE_TINT_COUNT; i++) {
            sources.add(new FacadeTint(i));
        }
        return sources;
    }

    private record FacadeTint(int facadeTintIndex) implements BlockTintSource {
        @Override
        public int color(BlockState state) {
            return -1;
        }

        @Override
        public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
            BlockEntity entity = level.getBlockEntity(pos);
            if (entity instanceof ConduitBundleBlockEntity conduitBundleBlock && conduitBundleBlock.hasFacade()
                    && ClientFacadeVisibility.areFacadesVisible()) {
                BlockState facade = conduitBundleBlock.getFacadeBlock().defaultBlockState();
                BlockTintSource source = Minecraft.getInstance().getBlockColors().getTintSource(facade, facadeTintIndex);
                if (source != null) {
                    return source.colorInWorld(facade, level, pos);
                }
            }

            return -1;
        }
    }
}
