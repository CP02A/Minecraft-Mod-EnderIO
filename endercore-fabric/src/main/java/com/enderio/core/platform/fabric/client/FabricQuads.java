package com.enderio.core.platform.fabric.client;

import com.google.common.collect.MapMaker;
import com.mojang.math.Transformation;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;

import java.util.Map;

/**
 * The quad helpers of {@code PlatformClient} on Fabric, where {@link BakedQuad} is the vanilla record (positions, UVs,
 * direction, material) without NeoForge's baked normals and colours.
 * <ul>
 *     <li>Normals: vanilla derives them from the positions, so transforming the positions is enough and the normal
 *     passed to {@link #create} is not stored.</li>
 *     <li>Colours: a quad coloured with {@link #color} is a new instance whose colour is kept in a weak identity map
 *     ({@link #colorOf}). Ender IO's level-aware models apply it when they emit their quads
 *     ({@link FabricLevelAwareBlockStateModel}); other renderers that draw such a quad directly draw it white.</li>
 * </ul>
 * Pure functions on plain data, so they are unit tested without a client.
 */
public final class FabricQuads {
    /** Identity keys (weak), so equal quads with and without a colour do not share an entry. */
    private static final Map<BakedQuad, Integer> COLORS = new MapMaker().weakKeys().concurrencyLevel(4).makeMap();

    private FabricQuads() {
    }

    public static BakedQuad copy(BakedQuad quad, long packedUV0, long packedUV1, long packedUV2, long packedUV3,
        Direction direction, BakedQuad.MaterialInfo materialInfo) {
        BakedQuad copy = new BakedQuad(quad.position0(), quad.position1(), quad.position2(), quad.position3(),
            packedUV0, packedUV1, packedUV2, packedUV3, direction, materialInfo);
        return keepColor(quad, copy);
    }

    /**
     * Transforms the positions as points ({@code w = 1}, divided by the resulting {@code w}), as NeoForge's
     * {@code QuadTransforms.applyTransformation}; the direction is unchanged.
     */
    public static BakedQuad transform(BakedQuad quad, Transformation transformation) {
        if (transformation.equals(Transformation.IDENTITY)) {
            return quad;
        }

        Vector4f temp = new Vector4f();
        BakedQuad transformed = new BakedQuad(
            transformPosition(temp, quad.position0(), transformation),
            transformPosition(temp, quad.position1(), transformation),
            transformPosition(temp, quad.position2(), transformation),
            transformPosition(temp, quad.position3(), transformation),
            quad.packedUV0(), quad.packedUV1(), quad.packedUV2(), quad.packedUV3(), quad.direction(),
            quad.materialInfo());
        return keepColor(quad, transformed);
    }

    private static Vector3fc transformPosition(Vector4f temp, Vector3fc position, Transformation transformation) {
        temp.set(position.x(), position.y(), position.z(), 1);
        transformation.getMatrix().transform(temp);
        temp.div(temp.w);
        return new Vector3f(temp.x(), temp.y(), temp.z());
    }

    /**
     * A copy of {@code quad} whose vertices all have the colour {@code argb} (replacing an earlier one).
     */
    public static BakedQuad color(BakedQuad quad, int argb) {
        BakedQuad colored = new BakedQuad(quad.position0(), quad.position1(), quad.position2(), quad.position3(),
            quad.packedUV0(), quad.packedUV1(), quad.packedUV2(), quad.packedUV3(), quad.direction(),
            quad.materialInfo());
        COLORS.put(colored, argb);
        return colored;
    }

    public static BakedQuad create(Vector3fc position0, Vector3fc position1, Vector3fc position2,
        Vector3fc position3, long packedUV0, long packedUV1, long packedUV2, long packedUV3, Direction direction,
        BakedQuad.MaterialInfo materialInfo) {
        return new BakedQuad(position0, position1, position2, position3, packedUV0, packedUV1, packedUV2, packedUV3,
            direction, materialInfo);
    }

    /**
     * @return the ARGB colour {@link #color} gave this quad (or a copy made by {@link #copy}/{@link #transform}), or
     * null for the default (white).
     */
    @Nullable
    public static Integer colorOf(BakedQuad quad) {
        return COLORS.isEmpty() ? null : COLORS.get(quad);
    }

    static boolean hasColoredQuads() {
        return !COLORS.isEmpty();
    }

    private static BakedQuad keepColor(BakedQuad from, BakedQuad to) {
        Integer color = colorOf(from);
        if (color != null) {
            COLORS.put(to, color);
        }
        return to;
    }
}
