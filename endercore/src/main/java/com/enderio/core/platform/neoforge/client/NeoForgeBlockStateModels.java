package com.enderio.core.platform.neoforge.client;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;

/**
 * NeoForge view of block state model types registered with
 * {@link com.enderio.core.platform.client.PlatformClient#registerBlockStateModelType}, for NeoForge-only code such as
 * datagen ({@code CustomBlockStateModelBuilder}).
 */
public final class NeoForgeBlockStateModels {
    private NeoForgeBlockStateModels() {
    }

    /**
     * Wraps a shared model as the NeoForge custom model the registered type decodes to, so it encodes with the
     * registered {@code "type"} id.
     *
     * @param codec the codec the type was registered with.
     */
    public static <T extends BlockStateModel.Unbaked> CustomUnbakedBlockStateModel wrap(MapCodec<T> codec, T model) {
        return BlockStateModelAdapter.wrap(codec, model);
    }
}
