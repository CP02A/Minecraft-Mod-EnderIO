package com.enderio.enderio.client.foundation.renderer;

import com.enderio.enderio.client.foundation.ClientSprites;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;

/**
 * Render types for geometry that block entity renderers and similar draw by hand from block atlas sprites.
 * Replaces the 1.21 chunk render types ({@code RenderType.cutout()}, {@code Sheets.translucentCullBlockSheet()}),
 * which can no longer be used outside of chunk meshing.
 * <p>
 * All of these use the entity vertex format (position, colour, uv, overlay, light, normal), which is what
 * {@link com.enderio.core.client.RenderUtil} writes.
 */
public final class EIORenderTypes {
    private EIORenderTypes() {
    }

    /**
     * Cutout geometry using the block atlas.
     */
    public static RenderType blockCutout() {
        return RenderTypes.entityCutout(ClientSprites.BLOCK_ATLAS);
    }

    /**
     * Translucent geometry using the block atlas (fluids and similar). Sorted, and works with Fabulous graphics.
     */
    public static RenderType blockTranslucent() {
        return RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
    }
}
