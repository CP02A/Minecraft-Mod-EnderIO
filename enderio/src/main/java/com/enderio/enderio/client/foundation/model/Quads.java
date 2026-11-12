package com.enderio.enderio.client.foundation.model;

import com.enderio.core.platform.client.ClientServices;
import com.mojang.math.Transformation;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

/**
 * Helpers for the 26.x immutable {@link BakedQuad} record. Replaces the NeoForge 1.21 {@code IQuadTransformer} and
 * {@code QuadTransformers} utilities, which mutated vertex arrays in place.
 * <p>
 * Quads are copied and created through {@link ClientServices#CLIENT}, because loaders add components to the record
 * (NeoForge: baked normals and colours).
 */
public final class Quads {
    private Quads() {
    }

    @FunctionalInterface
    public interface Transform {
        Transform IDENTITY = quad -> quad;

        BakedQuad apply(BakedQuad quad);

        default Transform andThen(Transform next) {
            return quad -> next.apply(apply(quad));
        }

        default List<BakedQuad> process(List<BakedQuad> quads) {
            if (quads.isEmpty()) {
                return List.of();
            }

            List<BakedQuad> result = new ArrayList<>(quads.size());
            for (BakedQuad quad : quads) {
                result.add(apply(quad));
            }
            return result;
        }
    }

    /**
     * Apply a transformation to positions and normals, and rotate the quad's direction with it.
     */
    public static Transform transform(Transformation transformation) {
        if (Transformation.IDENTITY.equals(transformation)) {
            return Transform.IDENTITY;
        }

        return quad -> {
            BakedQuad transformed = ClientServices.CLIENT.transformQuad(quad, transformation);
            Direction direction = Direction.rotate(transformation.getMatrix(), quad.direction());
            return withDirection(transformed, direction);
        };
    }

    /**
     * {@code transformation} about {@code origin} instead of the block corner (as NeoForge's
     * {@code Transformation#applyOrigin}, which vanilla lacks).
     */
    public static Transformation applyOrigin(Transformation transformation, Vector3fc origin) {
        if (Transformation.IDENTITY.equals(transformation)) {
            return Transformation.IDENTITY;
        }

        Matrix4f matrix = new Matrix4f().translation(origin.x(), origin.y(), origin.z())
                .mul(transformation.getMatrix())
                .translate(-origin.x(), -origin.y(), -origin.z());
        return new Transformation(matrix);
    }

    public static BakedQuad withDirection(BakedQuad quad, Direction direction) {
        if (quad.direction() == direction) {
            return quad;
        }

        return ClientServices.CLIENT.copyQuad(quad, quad.packedUV0(), quad.packedUV1(), quad.packedUV2(),
                quad.packedUV3(), direction, quad.materialInfo());
    }

    public static BakedQuad withMaterial(BakedQuad quad, BakedQuad.MaterialInfo info) {
        return ClientServices.CLIENT.copyQuad(quad, quad.packedUV0(), quad.packedUV1(), quad.packedUV2(),
                quad.packedUV3(), quad.direction(), info);
    }

    public static BakedQuad.MaterialInfo withSprite(BakedQuad.MaterialInfo info, TextureAtlasSprite sprite) {
        return ClientServices.CLIENT.materialInfo(info, sprite, info.layer(), info.itemRenderType(),
                info.itemGlintRenderType(), info.itemGlintSpecialRenderType(), info.tintIndex(),
                info.shadeDirectionOverride(), info.lightEmission());
    }

    public static BakedQuad.MaterialInfo withTintIndex(BakedQuad.MaterialInfo info, int tintIndex) {
        return ClientServices.CLIENT.materialInfo(info, info.sprite(), info.layer(), info.itemRenderType(),
                info.itemGlintRenderType(), info.itemGlintSpecialRenderType(), tintIndex,
                info.shadeDirectionOverride(), info.lightEmission());
    }

    public static BakedQuad.MaterialInfo withLayer(BakedQuad.MaterialInfo info, ChunkSectionLayer layer) {
        return ClientServices.CLIENT.materialInfo(info, info.sprite(), layer, info.itemRenderType(),
                info.itemGlintRenderType(), info.itemGlintSpecialRenderType(), info.tintIndex(),
                info.shadeDirectionOverride(), info.lightEmission());
    }

    /**
     * Swap the sprite and move the texture coordinates from the old sprite's atlas area to the new one.
     */
    public static Transform retexture(TextureAtlasSprite sprite) {
        return quad -> retexture(quad, sprite, quad.materialInfo().isTinted());
    }

    /**
     * Swap the sprite and move the texture coordinates; set the tint index to 0 or -1.
     */
    public static BakedQuad retexture(BakedQuad quad, TextureAtlasSprite sprite, boolean tinted) {
        TextureAtlasSprite old = quad.materialInfo().sprite();
        BakedQuad.MaterialInfo info = withTintIndex(withSprite(quad.materialInfo(), sprite),
                tinted ? Math.max(0, quad.materialInfo().tintIndex()) : -1);
        if (old == sprite) {
            return withMaterial(quad, info);
        }

        return ClientServices.CLIENT.copyQuad(quad, moveUv(quad.packedUV0(), old, sprite),
                moveUv(quad.packedUV1(), old, sprite), moveUv(quad.packedUV2(), old, sprite),
                moveUv(quad.packedUV3(), old, sprite), quad.direction(), info);
    }

    private static long moveUv(long packedUv, TextureAtlasSprite from, TextureAtlasSprite to) {
        float u = UVPair.unpackU(packedUv);
        float v = UVPair.unpackV(packedUv);
        float relU = (u - from.getU0()) / (from.getU1() - from.getU0());
        float relV = (v - from.getV0()) / (from.getV1() - from.getV0());
        return UVPair.pack(to.getU(relU), to.getV(relV));
    }

    public static Transform tintIndex(IntUnaryOperator mapper) {
        return quad -> {
            int tint = quad.materialInfo().tintIndex();
            int mapped = mapper.applyAsInt(tint);
            return mapped == tint ? quad : withMaterial(quad, withTintIndex(quad.materialInfo(), mapped));
        };
    }

    public static Transform lightEmission(int lightEmission) {
        return quad -> {
            BakedQuad.MaterialInfo info = quad.materialInfo();
            return withMaterial(quad, ClientServices.CLIENT.materialInfo(info, info.sprite(), info.layer(),
                    info.itemRenderType(), info.itemGlintRenderType(), info.itemGlintSpecialRenderType(),
                    info.tintIndex(), info.shadeDirectionOverride(), lightEmission));
        };
    }

    /**
     * Multiply the baked vertex colours with an ARGB colour.
     */
    public static Transform color(int argb) {
        return quad -> ClientServices.CLIENT.colorQuad(quad, argb);
    }

    /**
     * Create an untinted quad covering the whole sprite.
     */
    public static BakedQuad create(Vector3fc[] verts, TextureAtlasSprite sprite, ChunkSectionLayer layer) {
        Vector3f normal = new Vector3f(verts[2]).sub(verts[1]).cross(new Vector3f(verts[0]).sub(verts[1])).normalize();
        Direction direction = Direction.getApproximateNearest(normal.x, normal.y, normal.z);
        BakedQuad.MaterialInfo info = ClientServices.CLIENT.materialInfo(null, sprite, layer,
                layer == ChunkSectionLayer.TRANSLUCENT ? Sheets.translucentBlockItemSheet() : Sheets.cutoutBlockItemSheet(),
                layer == ChunkSectionLayer.TRANSLUCENT ? Sheets.translucentBlockItemGlintSheet() : Sheets.cutoutBlockItemGlintSheet(),
                layer == ChunkSectionLayer.TRANSLUCENT ? Sheets.translucentBlockItemGlintSpecialSheet() : Sheets.cutoutBlockItemGlintSpecialSheet(),
                -1, null, 0);
        return ClientServices.CLIENT.createQuad(new Vector3f(verts[0]), new Vector3f(verts[1]),
                new Vector3f(verts[2]), new Vector3f(verts[3]), UVPair.pack(sprite.getU(0), sprite.getV(0)),
                UVPair.pack(sprite.getU(0), sprite.getV(1)), UVPair.pack(sprite.getU(1), sprite.getV(1)),
                UVPair.pack(sprite.getU(1), sprite.getV(0)), direction, info, normal);
    }
}
