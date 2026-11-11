package com.enderio.enderio.client.foundation;

import net.minecraft.client.Minecraft;
import net.minecraft.data.AtlasIds;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;

/**
 * Sprite lookups. Replaces {@code Minecraft#getTextureAtlas(InventoryMenu.BLOCK_ATLAS)} and
 * {@code ModelManager#getAtlas}, which were removed in 26.x.
 */
public final class ClientSprites {
    /** Texture location of the block atlas (for render types). */
    public static final Identifier BLOCK_ATLAS = TextureAtlas.LOCATION_BLOCKS;

    private ClientSprites() {
    }

    public static TextureAtlas blockAtlas() {
        // The atlas manager is keyed by atlas id (minecraft:blocks), not by texture location.
        return Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
    }

    /**
     * @param texture texture id without the {@code textures/} prefix and {@code .png} suffix, e.g. {@code enderio:block/foo}.
     */
    public static TextureAtlasSprite block(Identifier texture) {
        return blockAtlas().getSprite(texture);
    }

    public static TextureAtlasSprite missing() {
        return blockAtlas().missingSprite();
    }

    public static boolean isMissing(TextureAtlasSprite sprite) {
        return sprite == missing();
    }
}
