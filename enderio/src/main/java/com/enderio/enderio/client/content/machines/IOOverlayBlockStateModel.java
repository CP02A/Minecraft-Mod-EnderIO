package com.enderio.enderio.client.content.machines;

import com.enderio.enderio.EnderIO;
import com.enderio.enderio.api.io.IOConfigurable;
import com.enderio.enderio.api.io.IOMode;
import com.enderio.enderio.client.foundation.ClientSprites;
import com.enderio.enderio.client.foundation.model.ModelRenderUtil;
import com.enderio.enderio.foundation.block.entity.legacy.LegacyMachineBlockEntity;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;
import net.neoforged.neoforge.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.EnumMap;
import java.util.List;

/**
 * Wraps a machine's block state model and adds the IO configuration overlay on top.
 * <p>
 * Blockstate JSON ({@code "type": "enderio:io_overlay"}):
 * <pre>{@code
 * "facing=east,powered=false": {"type": "enderio:io_overlay", "model": {"model": "enderio:block/painting_machine", "y": 90}}
 * }</pre>
 * Replaces the 1.21 {@code neoforge:composite} block model with an {@code enderio:io_overlay} geometry child.
 */
public class IOOverlayBlockStateModel implements DynamicBlockStateModel {
    public static final Identifier ID = EnderIO.rl("io_overlay");

    public static final Identifier TEX_DISABLED = EnderIO.rl("block/overlay/disabled");
    public static final Identifier TEX_PULL = EnderIO.rl("block/overlay/pull");
    public static final Identifier TEX_PUSH = EnderIO.rl("block/overlay/push");
    public static final Identifier TEX_PUSH_PULL = EnderIO.rl("block/overlay/push_pull");

    private static final EnumMap<Direction, Vector3f[]> QUADS = new EnumMap<>(Direction.class);

    static {
        for (Direction dir : Direction.values()) {
            QUADS.put(dir, ModelRenderUtil.createQuadVerts(dir, 0.0625f, 1 - 0.0625f, 1.0001f));
        }
    }

    private final BlockStateModel wrapped;

    public IOOverlayBlockStateModel(BlockStateModel wrapped) {
        this.wrapped = wrapped;
    }

    @Nullable
    private static TextureAtlasSprite getTexture(IOMode state) {
        Identifier tex = switch (state) {
        case NONE -> null;
        case PUSH -> TEX_PUSH;
        case PULL -> TEX_PULL;
        case BOTH -> TEX_PUSH_PULL;
        case DISABLED -> TEX_DISABLED;
        };

        return tex == null ? null : ClientSprites.block(tex);
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
            List<BlockStateModelPart> parts) {
        wrapped.collectParts(level, pos, state, random, parts);

        ModelData modelData = level.getModelData(pos);
        IOConfigurable config = modelData.get(LegacyMachineBlockEntity.IO_CONFIG_PROPERTY);
        if (config == null || !config.shouldRenderIOConfigOverlay()) {
            return;
        }

        QuadCollection.Builder quads = new QuadCollection.Builder();
        boolean any = false;
        for (Direction dir : Direction.values()) {
            TextureAtlasSprite sprite = getTexture(config.getIOMode(dir));
            if (sprite != null) {
                BakedQuad quad = ModelRenderUtil.createQuad(QUADS.get(dir), sprite);
                quads.addUnculledFace(quad);
                any = true;
            }
        }

        if (any) {
            parts.add(new SimpleModelWrapper(quads.build(), true, wrapped.particleMaterial(level, pos, state)));
        }
    }

    @Override
    public Material.Baked particleMaterial() {
        return wrapped.particleMaterial();
    }

    @Override
    public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        return wrapped.particleMaterial(level, pos, state);
    }

    @Override
    public int materialFlags() {
        return wrapped.materialFlags();
    }

    public record Unbaked(BlockStateModel.Unbaked model) implements CustomUnbakedBlockStateModel {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance
                .group(BlockStateModel.Unbaked.CODEC.fieldOf("model").forGetter(Unbaked::model))
                .apply(instance, Unbaked::new));

        @Override
        public BlockStateModel bake(ModelBaker baker) {
            return new IOOverlayBlockStateModel(model.bake(baker));
        }

        @Override
        public void resolveDependencies(Resolver resolver) {
            model.resolveDependencies(resolver);
        }

        @Override
        public MapCodec<? extends CustomUnbakedBlockStateModel> codec() {
            return MAP_CODEC;
        }
    }
}
