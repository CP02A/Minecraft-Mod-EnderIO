package com.enderio.enderio.client.foundation.model;

import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Matrix4fc;
import org.joml.Vector3fc;

/**
 * Baked block-model geometry used by custom item models, like vanilla's {@link CuboidItemModelWrapper} does it.
 */
public record ItemGeometry(QuadCollection quads, ItemQuads itemQuads, ModelRenderProperties properties,
        Vector3fc[] extents, Matrix4fc transformation) {

    public static ItemGeometry bake(ItemModel.BakingContext context, Identifier model, Matrix4fc transformation) {
        ModelBaker baker = context.blockModelBaker();
        ResolvedModel resolvedModel = baker.getModel(model);
        TextureSlots textureSlots = resolvedModel.getTopTextureSlots();
        QuadCollection quads = resolvedModel.bakeTopGeometry(textureSlots, baker, BlockModelRotation.IDENTITY);
        ModelRenderProperties properties = ModelRenderProperties.fromResolvedModel(baker, resolvedModel, textureSlots);
        return new ItemGeometry(quads, ItemQuads.split(quads.getAll()), properties,
                CuboidItemModelWrapper.computeExtents(quads.getAll()), transformation);
    }

    /**
     * Add a layer with this geometry's transforms and the given quads.
     */
    public ItemStackRenderState.LayerRenderState addLayer(ItemStackRenderState output, ItemDisplayContext displayContext,
            ItemQuads quads) {
        ItemStackRenderState.LayerRenderState layer = output.newLayer();
        Vector3fc[] layerExtents = extents;
        layer.setExtents(() -> layerExtents);
        layer.setLocalTransform(transformation);
        properties.applyToLayer(layer, displayContext);
        layer.setQuads(quads);
        return layer;
    }

    public ItemStackRenderState.LayerRenderState addLayer(ItemStackRenderState output, ItemDisplayContext displayContext) {
        return addLayer(output, displayContext, itemQuads);
    }
}
