package com.enderio.enderio.datagen.client.models.block;

import com.enderio.core.platform.neoforge.client.NeoForgeBlockStateModels;
import com.enderio.enderio.client.content.machines.IOOverlayBlockStateModel;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.renderer.block.dispatch.VariantMutator;
import net.neoforged.neoforge.client.model.generators.blockstate.CustomBlockStateModelBuilder;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;
import net.neoforged.neoforge.client.model.generators.blockstate.UnbakedMutator;

/**
 * Block state model {@code {"type": "enderio:io_overlay", "model": <wrapped variant>}}.
 * <p>
 * Rotations from the block state dispatch (e.g. {@code ROTATION_HORIZONTAL_FACING}) apply to the wrapped model only; the
 * IO overlay itself is drawn per world side.
 */
public class IOOverlayModelBuilder extends CustomBlockStateModelBuilder {
    private final MultiVariant model;

    public IOOverlayModelBuilder(MultiVariant model) {
        this.model = model;
    }

    public static MultiVariant wrap(MultiVariant model) {
        return MultiVariant.of(new IOOverlayModelBuilder(model));
    }

    @Override
    public IOOverlayModelBuilder with(VariantMutator variantMutator) {
        return new IOOverlayModelBuilder(model.with(variantMutator));
    }

    @Override
    public IOOverlayModelBuilder with(UnbakedMutator variantMutator) {
        return new IOOverlayModelBuilder(model.with(variantMutator));
    }

    @Override
    public CustomUnbakedBlockStateModel toUnbaked() {
        return NeoForgeBlockStateModels.wrap(IOOverlayBlockStateModel.Unbaked.MAP_CODEC,
            new IOOverlayBlockStateModel.Unbaked(model.toUnbaked()));
    }
}
