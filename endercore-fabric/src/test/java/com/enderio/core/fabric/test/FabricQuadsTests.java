package com.enderio.core.fabric.test;

import com.enderio.core.platform.fabric.client.FabricQuads;
import com.mojang.math.Transformation;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * The Fabric quad helpers behind {@code PlatformClient#copyQuad/transformQuad/colorQuad/createQuad}, on plain quads
 * (no sprite or render types, no client needed). Expected values follow NeoForge's {@code QuadTransforms.applyTransformation}.
 */
public class FabricQuadsTests {
    private static final float EPSILON = 1e-5f;
    private static final BakedQuad.MaterialInfo MATERIAL =
        new BakedQuad.MaterialInfo(null, null, null, null, null, -1, null, 0);
    private static final BakedQuad.MaterialInfo OTHER_MATERIAL =
        new BakedQuad.MaterialInfo(null, null, null, null, null, 2, Direction.UP, 7);

    /** The north face of a full block: (0,0,0) (0,1,0) (1,1,0) (1,0,0). */
    private static BakedQuad northFace() {
        return FabricQuads.create(new Vector3f(0, 0, 0), new Vector3f(0, 1, 0), new Vector3f(1, 1, 0),
            new Vector3f(1, 0, 0), 1L, 2L, 3L, 4L, Direction.NORTH, MATERIAL);
    }

    @Test
    public void createKeepsAllComponents() {
        BakedQuad quad = northFace();
        assertVector(0, 1, 0, quad.position1());
        assertEquals(3L, quad.packedUV2());
        assertEquals(Direction.NORTH, quad.direction());
        assertSame(MATERIAL, quad.materialInfo());
        assertNull(FabricQuads.colorOf(quad));
    }

    @Test
    public void copyReplacesUvDirectionAndMaterialButKeepsPositions() {
        BakedQuad quad = northFace();
        BakedQuad copy = FabricQuads.copy(quad, 10L, 20L, 30L, 40L, Direction.UP, OTHER_MATERIAL);
        assertSame(quad.position0(), copy.position0());
        assertSame(quad.position3(), copy.position3());
        assertEquals(10L, copy.packedUV0());
        assertEquals(40L, copy.packedUV3());
        assertEquals(Direction.UP, copy.direction());
        assertSame(OTHER_MATERIAL, copy.materialInfo());
    }

    @Test
    public void identityTransformReturnsTheSameQuad() {
        BakedQuad quad = northFace();
        assertSame(quad, FabricQuads.transform(quad, Transformation.IDENTITY));
    }

    @Test
    public void translationMovesPositionsOnly() {
        BakedQuad quad = northFace();
        BakedQuad moved = FabricQuads.transform(quad,
            new Transformation(new Vector3f(0.5f, -1, 2), null, null, null));
        assertVector(0.5f, -1, 2, moved.position0());
        assertVector(1.5f, -1, 2, moved.position3());
        assertEquals(quad.packedUV1(), moved.packedUV1());
        // As NeoForge: the direction is not transformed (Ender IO's Quads.transform rotates it itself).
        assertEquals(Direction.NORTH, moved.direction());
        assertSame(MATERIAL, moved.materialInfo());
    }

    @Test
    public void rotationAboutTheYAxis() {
        // 90 degrees about +Y maps (x, y, z) to (z, y, -x).
        BakedQuad rotated = FabricQuads.transform(northFace(),
            new Transformation(null, new Quaternionf().rotationY((float) Math.toRadians(90)), null, null));
        assertVector(0, 1, -1, rotated.position2());
        assertVector(0, 0, -1, rotated.position3());
    }

    @Test
    public void scaleIsAppliedAsAPoint() {
        BakedQuad scaled = FabricQuads.transform(northFace(),
            new Transformation(null, null, new Vector3f(2, 3, 4), null));
        assertVector(2, 3, 0, scaled.position2());
    }

    @Test
    public void colorIsRememberedPerInstanceAndSurvivesCopiesAndTransforms() {
        BakedQuad quad = northFace();
        BakedQuad colored = FabricQuads.color(quad, 0x80FF0000);

        assertNotSame(quad, colored);
        // Records compare by value: the plain quad must still have no colour.
        assertEquals(quad, colored);
        assertNull(FabricQuads.colorOf(quad));
        assertEquals(0x80FF0000, FabricQuads.colorOf(colored));

        BakedQuad copy = FabricQuads.copy(colored, 1L, 1L, 1L, 1L, Direction.SOUTH, MATERIAL);
        assertEquals(0x80FF0000, FabricQuads.colorOf(copy));
        BakedQuad moved = FabricQuads.transform(colored, new Transformation(new Vector3f(1, 0, 0), null, null, null));
        assertEquals(0x80FF0000, FabricQuads.colorOf(moved));

        // Colouring again replaces the colour (NeoForge BakedColors.of replaces, too).
        assertEquals(0xFF00FF00, FabricQuads.colorOf(FabricQuads.color(colored, 0xFF00FF00)));
        assertEquals(0x80FF0000, FabricQuads.colorOf(colored));
    }

    private static void assertVector(float x, float y, float z, Vector3fc actual) {
        assertEquals(x, actual.x(), EPSILON, "x of " + actual);
        assertEquals(y, actual.y(), EPSILON, "y of " + actual);
        assertEquals(z, actual.z(), EPSILON, "z of " + actual);
    }
}
