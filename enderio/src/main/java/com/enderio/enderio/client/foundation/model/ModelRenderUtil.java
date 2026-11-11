package com.enderio.enderio.client.foundation.model;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import org.joml.Vector3f;


public class ModelRenderUtil {
    /**
     * Helper to create vertices for a quad face. Simplifies a lot.
     */
    // TODO: Make these correspond with the center 0.5,0.5,0.5
    public static Vector3f[] createQuadVerts(Direction face, float leftEdge, float rightEdge, float elevation) {
        return switch (face) {
        case DOWN -> new Vector3f[] {
            new Vector3f(leftEdge, 1 - elevation, leftEdge),
            new Vector3f(rightEdge, 1 - elevation, leftEdge),
            new Vector3f(rightEdge, 1 - elevation, rightEdge),
            new Vector3f(leftEdge, 1 - elevation, rightEdge)
        };
        case UP -> new Vector3f[] {
            new Vector3f(leftEdge, elevation, leftEdge),
            new Vector3f(leftEdge, elevation, rightEdge),
            new Vector3f(rightEdge, elevation, rightEdge),
            new Vector3f(rightEdge, elevation, leftEdge)
        };
        case NORTH -> new Vector3f[] {
            new Vector3f(rightEdge, rightEdge, 1 - elevation),
            new Vector3f(rightEdge, leftEdge, 1 - elevation),
            new Vector3f(leftEdge, leftEdge, 1 - elevation),
            new Vector3f(leftEdge, rightEdge, 1 - elevation)
        };
        case SOUTH -> new Vector3f[] {
            new Vector3f(leftEdge, rightEdge, elevation),
            new Vector3f(leftEdge, leftEdge, elevation),
            new Vector3f(rightEdge, leftEdge, elevation),
            new Vector3f(rightEdge, rightEdge, elevation)
        };
        case WEST -> new Vector3f[] {
            new Vector3f(1 - elevation, rightEdge, leftEdge),
            new Vector3f(1 - elevation, leftEdge, leftEdge),
            new Vector3f(1 - elevation, leftEdge, rightEdge),
            new Vector3f(1 - elevation, rightEdge, rightEdge)
        };
        case EAST -> new Vector3f[] {
            new Vector3f(elevation, rightEdge, rightEdge),
            new Vector3f(elevation, leftEdge, rightEdge),
            new Vector3f(elevation, leftEdge, leftEdge),
            new Vector3f(elevation, rightEdge, leftEdge)
        };
        };
    }

    public static BakedQuad createQuad(Vector3f[] verts, TextureAtlasSprite sprite) {
        return Quads.create(verts, sprite, ChunkSectionLayer.CUTOUT);
    }
}
