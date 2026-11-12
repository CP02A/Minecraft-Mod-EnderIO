package com.enderio.enderio.fabric.test;

import com.enderio.core.platform.EnderModelData;
import com.enderio.core.platform.EnderModelDataProvider;
import com.enderio.core.platform.client.ClientServices;
import com.enderio.core.platform.fabric.client.FabricBlockModelSubmit;
import com.enderio.core.platform.fabric.client.FabricModelData;
import com.enderio.core.platform.fabric.client.FabricQuads;
import com.enderio.enderio.api.conduits.bundle.ConduitBundle;
import com.enderio.enderio.client.content.conduits.model.bundle.ConduitBundleModel;
import com.enderio.enderio.client.content.conduits.model.bundle.ConduitBundleRenderState;
import com.enderio.enderio.client.content.machines.IOOverlayBlockStateModel;
import com.enderio.enderio.client.foundation.model.Quads;
import com.mojang.math.Transformation;
import net.minecraft.SharedConstants;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Headless checks of enderio's client model logic on Fabric, with the real Fabric {@code PlatformClient} behind
 * {@code ClientServices} (quads are plain vanilla quads there): painted-block retexturing ({@link Quads#retexture},
 * what {@code PaintRetexturer} does per shape quad), the conduit bundle transforms (rotation about the block centre,
 * which used NeoForge's {@code Transformation#applyOrigin}), and the model data path from a block entity's render
 * data to the level-aware models ({@link ConduitBundleModel}, {@link IOOverlayBlockStateModel}). Nothing here needs
 * a window, textures or the model manager.
 */
public class ClientModelLogicTests {
    private static final float EPSILON = 1e-5f;

    @BeforeAll
    public static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    // region Fixtures

    /** A sprite covering [u0, u1] x [v0, v1] of an atlas, without textures (allocated without its constructor). */
    static final class FakeSprite extends TextureAtlasSprite {
        float fakeU0;
        float fakeU1;
        float fakeV0;
        float fakeV1;

        @SuppressWarnings("DataFlowIssue")
        private FakeSprite() {
            super(null, null, 0, 0, 0, 0, 0);
            throw new AssertionError("allocated without the constructor");
        }

        static FakeSprite of(float u0, float u1, float v0, float v1) {
            try {
                Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
                Field field = unsafeClass.getDeclaredField("theUnsafe");
                field.setAccessible(true);
                Object unsafe = field.get(null);
                FakeSprite sprite = (FakeSprite) unsafeClass.getMethod("allocateInstance", Class.class)
                    .invoke(unsafe, FakeSprite.class);
                sprite.fakeU0 = u0;
                sprite.fakeU1 = u1;
                sprite.fakeV0 = v0;
                sprite.fakeV1 = v1;
                return sprite;
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        public float getU0() {
            return fakeU0;
        }

        @Override
        public float getU1() {
            return fakeU1;
        }

        @Override
        public float getV0() {
            return fakeV0;
        }

        @Override
        public float getV1() {
            return fakeV1;
        }

        @Override
        public float getU(float offset) {
            return fakeU0 + (fakeU1 - fakeU0) * offset;
        }

        @Override
        public float getV(float offset) {
            return fakeV0 + (fakeV1 - fakeV0) * offset;
        }

        @Override
        public String toString() {
            return "FakeSprite[" + fakeU0 + ".." + fakeU1 + ", " + fakeV0 + ".." + fakeV1 + "]";
        }
    }

    private static BakedQuad.MaterialInfo material(@Nullable TextureAtlasSprite sprite, int tintIndex) {
        return new BakedQuad.MaterialInfo(sprite, null, null, null, null, tintIndex, null, 0);
    }

    /** The north face of a full block with UVs at the corners of {@code sprite}. */
    private static BakedQuad northFace(TextureAtlasSprite sprite, int tintIndex) {
        return FabricQuads.create(new Vector3f(0, 0, 0), new Vector3f(0, 1, 0), new Vector3f(1, 1, 0),
            new Vector3f(1, 0, 0), UVPair.pack(sprite.getU0(), sprite.getV1()), UVPair.pack(sprite.getU0(), sprite.getV0()),
            UVPair.pack(sprite.getU1(), sprite.getV0()), UVPair.pack(sprite.getU1(), sprite.getV1()), Direction.NORTH,
            material(sprite, tintIndex));
    }

    /** The down face of a full block: y = 0. */
    private static BakedQuad downFace() {
        return FabricQuads.create(new Vector3f(0, 0, 1), new Vector3f(0, 0, 0), new Vector3f(1, 0, 0),
            new Vector3f(1, 0, 1), 0L, 0L, 0L, 0L, Direction.DOWN, material(null, -1));
    }

    /** A level whose block entity render data (Fabric's FabricBlockGetter) at every position is {@code renderData}. */
    private static BlockAndTintGetter levelWithRenderData(@Nullable Object renderData) {
        return (BlockAndTintGetter) Proxy.newProxyInstance(ClientModelLogicTests.class.getClassLoader(),
            new Class<?>[] { BlockAndTintGetter.class }, (proxy, method, args) -> {
                if (method.getName().equals("getBlockEntityRenderData")) {
                    return renderData;
                }
                if (method.getName().equals("getBlockState")) {
                    return Blocks.AIR.defaultBlockState();
                }
                throw new UnsupportedOperationException(method.toString());
            });
    }

    /** A conduit bundle without conduits or facade. */
    private static ConduitBundle emptyBundle() {
        return (ConduitBundle) Proxy.newProxyInstance(ClientModelLogicTests.class.getClassLoader(),
            new Class<?>[] { ConduitBundle.class }, (proxy, method, args) -> {
                Class<?> type = method.getReturnType();
                if (type == List.class) {
                    return List.of();
                }
                if (type == Map.class) {
                    return Map.of();
                }
                if (type == boolean.class) {
                    return false;
                }
                return null;
            });
    }

    private static void assertVector(float x, float y, float z, Vector3fc actual) {
        assertEquals(x, actual.x(), EPSILON, "x of " + actual);
        assertEquals(y, actual.y(), EPSILON, "y of " + actual);
        assertEquals(z, actual.z(), EPSILON, "z of " + actual);
    }

    // endregion

    // region Painted block retexturing

    @Test
    public void retextureMovesUvsIntoTheNewSprite() {
        FakeSprite shape = FakeSprite.of(0.0f, 0.25f, 0.0f, 0.25f);
        FakeSprite paint = FakeSprite.of(0.5f, 0.75f, 0.25f, 0.5f);
        BakedQuad quad = northFace(shape, -1);

        BakedQuad painted = Quads.retexture(quad, paint, false);

        assertSame(paint, painted.materialInfo().sprite());
        assertEquals(-1, painted.materialInfo().tintIndex());
        assertEquals(0.5f, UVPair.unpackU(painted.packedUV0()), EPSILON);
        assertEquals(0.5f, UVPair.unpackV(painted.packedUV0()), EPSILON);
        assertEquals(0.75f, UVPair.unpackU(painted.packedUV2()), EPSILON);
        assertEquals(0.25f, UVPair.unpackV(painted.packedUV2()), EPSILON);
        // Positions and direction are the shape's.
        assertSame(quad.position1(), painted.position1());
        assertEquals(Direction.NORTH, painted.direction());
    }

    @Test
    public void retextureKeepsRelativeUvsOfPartialFaces() {
        FakeSprite shape = FakeSprite.of(0.0f, 1.0f, 0.0f, 1.0f);
        FakeSprite paint = FakeSprite.of(0.5f, 0.75f, 0.0f, 0.25f);
        // A slab-like face: the lower half of the shape sprite.
        BakedQuad half = FabricQuads.create(new Vector3f(0, 0, 0), new Vector3f(0, 0.5f, 0), new Vector3f(1, 0.5f, 0),
            new Vector3f(1, 0, 0), UVPair.pack(0, 1), UVPair.pack(0, 0.5f), UVPair.pack(1, 0.5f), UVPair.pack(1, 1),
            Direction.NORTH, material(shape, -1));

        BakedQuad painted = Quads.retexture(half, paint, false);

        assertEquals(0.125f, UVPair.unpackV(painted.packedUV1()), EPSILON);
        assertEquals(0.25f, UVPair.unpackV(painted.packedUV0()), EPSILON);
    }

    @Test
    public void tintedPaintGetsTintIndexZeroThenTheMapper() {
        FakeSprite sprite = FakeSprite.of(0, 1, 0, 1);
        BakedQuad painted = Quads.retexture(northFace(sprite, -1), sprite, true);
        assertEquals(0, painted.materialInfo().tintIndex());
        // Painted slabs move the bottom paint's tints (PaintedBlockColor::moveTintIndex).
        BakedQuad moved = Quads.tintIndex(i -> i + 10).apply(painted);
        assertEquals(10, moved.materialInfo().tintIndex());
        // Untinted paint drops the shape's tint.
        assertEquals(-1, Quads.retexture(northFace(sprite, 3), sprite, false).materialInfo().tintIndex());
    }

    @Test
    public void colouredQuadsKeepTheirColourThroughRetexturing() {
        FakeSprite sprite = FakeSprite.of(0, 1, 0, 1);
        BakedQuad ghost = Quads.color(0x80FFFFFF).apply(northFace(sprite, -1));
        assertEquals(0x80FFFFFF, FabricQuads.colorOf(Quads.retexture(ghost, FakeSprite.of(0, 0.5f, 0, 0.5f), false)));
        // What FabricBlockModelSubmit draws for it (no tint layer).
        assertEquals(0x80FFFFFF, FabricBlockModelSubmit.quadColor(-1, FabricQuads.colorOf(ghost), new int[0]));
        // With a tint layer: the layer times the quad's colour, as vanilla's BlockModelFeatureRenderer.
        assertEquals(ARGB.multiply(0xFF102030, 0x80FFFFFF),
            FabricBlockModelSubmit.quadColor(0, 0x80FFFFFF, new int[] { 0xFF102030 }));
        assertEquals(0xFF102030, FabricBlockModelSubmit.quadColor(0, null, new int[] { 0xFF102030 }));
    }

    // endregion

    // region Conduit bundle transforms

    @Test
    public void applyOriginRotatesAboutTheBlockCentre() {
        Transformation rotation = new Transformation(null, new Quaternionf().rotationY((float) Math.toRadians(90)), null, null);
        Transformation centred = Quads.applyOrigin(rotation, new Vector3f(0.5f, 0.5f, 0.5f));
        Vector3f corner = centred.getMatrix().transformPosition(new Vector3f(0, 0, 0), new Vector3f());
        // 90 degrees about +Y maps (x, z) to (z, -x) about the centre: (0, 0) -> (0, 1).
        assertVector(0, 0, 1, corner);
        assertSame(Transformation.IDENTITY, Quads.applyOrigin(Transformation.IDENTITY, new Vector3f(0.5f, 0.5f, 0.5f)));
    }

    @Test
    public void connectionModelsPointDownAndAreRotatedToEachSide() {
        for (Direction side : Direction.values()) {
            BakedQuad rotated = Quads.transform(ConduitBundleModel.rotateTransformation(side)).apply(downFace());
            // The down face of the unrotated connection ends up on the face towards the connection.
            assertEquals(side, rotated.direction(), "direction for " + side);
            Vector3f centre = new Vector3f(rotated.position0()).add(rotated.position2()).mul(0.5f);
            Vector3f expected = new Vector3f(0.5f, 0.5f, 0.5f).add(side.getStepX() * 0.5f, side.getStepY() * 0.5f,
                side.getStepZ() * 0.5f);
            assertVector(expected.x, expected.y, expected.z, centre);
        }
    }

    // endregion

    // region Model data from block entity render data

    @Test
    public void conduitBundleModelReadsItsStateFromTheRenderData() {
        ConduitBundleRenderState bundleState = ConduitBundleRenderState.of(emptyBundle());
        EnderModelData data = EnderModelData.of(ConduitBundleRenderState.PROPERTY, bundleState);
        EnderModelDataProvider provider = () -> data;
        BlockAndTintGetter level = levelWithRenderData(FabricModelData.renderData(provider));

        // The path ConduitBundleModel uses.
        assertSame(bundleState, ClientServices.CLIENT.getModelData(level, BlockPos.ZERO).get(ConduitBundleRenderState.PROPERTY));

        // No conduits and no facade: nothing to draw (and no model manager needed).
        List<BlockStateModelPart> parts = new ArrayList<>();
        new ConduitBundleModel().collectParts(level, BlockPos.ZERO, Blocks.AIR.defaultBlockState(), RandomSource.create(1),
            parts);
        assertTrue(parts.isEmpty(), parts.toString());

        // Without render data (e.g. before the block entity synced) the model draws nothing either.
        new ConduitBundleModel().collectParts(levelWithRenderData(null), BlockPos.ZERO, Blocks.AIR.defaultBlockState(),
            RandomSource.create(1), parts);
        assertTrue(parts.isEmpty(), parts.toString());
        assertNull(FabricModelData.renderData(() -> EnderModelData.EMPTY));
    }

    @Test
    public void ioOverlayModelKeepsTheWrappedPartsWithoutIoConfig() {
        BlockStateModelPart part = (BlockStateModelPart) Proxy.newProxyInstance(
            ClientModelLogicTests.class.getClassLoader(), new Class<?>[] { BlockStateModelPart.class },
            (proxy, method, args) -> method.getName().equals("toString") ? "wrapped part" : null);
        BlockStateModel wrapped = new BlockStateModel() {
            @Override
            public void collectParts(RandomSource random, List<BlockStateModelPart> parts) {
                parts.add(part);
            }

            @Override
            public Material.Baked particleMaterial() {
                return null;
            }

            @Override
            public int materialFlags() {
                return 0;
            }
        };

        // A vanilla (not level-aware) wrapped model: PlatformClient#collectParts falls back to its plain parts.
        List<BlockStateModelPart> parts = new ArrayList<>();
        new IOOverlayBlockStateModel(wrapped).collectParts(levelWithRenderData(null), BlockPos.ZERO,
            Blocks.AIR.defaultBlockState(), RandomSource.create(1), parts);
        assertEquals(List.of(part), parts);
    }

    // endregion
}
