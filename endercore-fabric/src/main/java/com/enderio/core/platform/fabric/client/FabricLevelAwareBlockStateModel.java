package com.enderio.core.platform.fabric.client;

import com.enderio.core.platform.client.LevelAwareBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.model.FabricBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.model.ModelHelper;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.ShadeMode;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Adapts a shared {@link LevelAwareBlockStateModel} to Fabric's renderer API: {@link FabricBlockStateModel#emitQuads}
 * collects the parts <em>with the level</em> (Fabric's default collects them without it) and emits them like Fabric's
 * default, plus the colours of quads coloured through {@code PlatformClient#colorQuad} ({@link FabricQuads#colorOf}).
 * The level-aware particle material and material flags are forwarded too.
 * <p>
 * Wraps the baked model in {@link BlockStateModelAdapter}, so the model seen by the game is this wrapper (shared code
 * does not check the class of baked models; the wrapper is still a {@link LevelAwareBlockStateModel}).
 */
public final class FabricLevelAwareBlockStateModel implements LevelAwareBlockStateModel {
    private final LevelAwareBlockStateModel delegate;

    private FabricLevelAwareBlockStateModel(LevelAwareBlockStateModel delegate) {
        this.delegate = delegate;
    }

    /**
     * @return {@code model} wrapped if it is level-aware (and not wrapped yet), otherwise {@code model}.
     */
    public static BlockStateModel wrap(BlockStateModel model) {
        if (model instanceof LevelAwareBlockStateModel levelAware && !(model instanceof FabricLevelAwareBlockStateModel)) {
            return new FabricLevelAwareBlockStateModel(levelAware);
        }
        return model;
    }

    public LevelAwareBlockStateModel delegate() {
        return delegate;
    }

    // region Fabric renderer API

    @Override
    public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state,
        RandomSource random, Predicate<@Nullable Direction> cullTest) {
        // As FabricBlockStateModel's default: leaves render solid when cutout leaves are off.
        boolean forceOpaque = ModelBlockRenderer.forceOpaque(Minecraft.getInstance().options.cutoutLeaves().get(), state);
        if (forceOpaque) {
            emitter.pushTransform(quad -> {
                quad.chunkLayer(ChunkSectionLayer.SOLID);
                return true;
            });
        }

        List<BlockStateModelPart> parts = new ArrayList<>();
        delegate.collectParts(level, pos, state, random, parts);
        for (BlockStateModelPart part : parts) {
            emitPart(part, emitter, cullTest);
        }

        if (forceOpaque) {
            emitter.popTransform();
        }
    }

    /**
     * Fabric's own part encoding, unless a quad of the part has a colour from {@link FabricQuads#color}: then the
     * same encoding as Fabric's {@code VanillaBlockModelPartEncoder} with the vertex colours set.
     */
    static void emitPart(BlockStateModelPart part, QuadEmitter emitter, Predicate<@Nullable Direction> cullTest) {
        if (!FabricQuads.hasColoredQuads() || !hasColoredQuad(part)) {
            part.emitQuads(emitter, cullTest);
            return;
        }

        TriState ambientOcclusion = part.useAmbientOcclusion() ? TriState.DEFAULT : TriState.FALSE;
        for (int i = 0; i <= ModelHelper.NULL_FACE_ID; i++) {
            Direction cullFace = ModelHelper.faceFromIndex(i);
            if (cullTest.test(cullFace)) {
                continue;
            }

            for (BakedQuad quad : part.getQuads(cullFace)) {
                emitter.cullFace(cullFace);
                emitter.fromBakedQuad(quad);
                emitter.ambientOcclusion(ambientOcclusion);
                emitter.shadeMode(ShadeMode.VANILLA);
                Integer color = FabricQuads.colorOf(quad);
                if (color != null) {
                    for (int vertex = 0; vertex < 4; vertex++) {
                        emitter.color(vertex, color);
                    }
                }
                emitter.emit();
            }
        }
    }

    private static boolean hasColoredQuad(BlockStateModelPart part) {
        for (int i = 0; i <= ModelHelper.NULL_FACE_ID; i++) {
            for (BakedQuad quad : part.getQuads(ModelHelper.faceFromIndex(i))) {
                if (FabricQuads.colorOf(quad) != null) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    @Nullable
    public Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        // The geometry depends on the level (model data), so it is never shared.
        return null;
    }

    @Override
    public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        return delegate.materialFlags(level, pos, state);
    }

    // endregion

    // region LevelAwareBlockStateModel / BlockStateModel

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
        List<BlockStateModelPart> parts) {
        delegate.collectParts(level, pos, state, random, parts);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void collectParts(RandomSource random, List<BlockStateModelPart> parts) {
        delegate.collectParts(random, parts);
    }

    @Override
    public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        return delegate.particleMaterial(level, pos, state);
    }

    @Override
    public Material.Baked particleMaterial() {
        return delegate.particleMaterial();
    }

    @Override
    public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        return delegate.materialFlags(level, pos, state);
    }

    @Override
    public int materialFlags() {
        return delegate.materialFlags();
    }

    @Override
    public boolean hasMaterialFlag(int flag) {
        return delegate.hasMaterialFlag(flag);
    }

    // endregion

    @Override
    public String toString() {
        return "FabricLevelAwareBlockStateModel[" + delegate + "]";
    }
}
