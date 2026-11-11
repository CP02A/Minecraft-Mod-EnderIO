package com.enderio.enderio.client.content.paint.model;

import com.enderio.enderio.EnderIO;
import com.enderio.enderio.client.content.paint.PaintedBlockColor;
import com.enderio.enderio.client.foundation.ClientSprites;
import com.enderio.enderio.content.paint.block.entity.DoublePaintedBlockEntity;
import com.enderio.enderio.content.paint.block.entity.SinglePaintedBlockEntity;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;
import net.neoforged.neoforge.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.IntUnaryOperator;

/**
 * Block state model of painted blocks: the shape of a reference block (e.g. an oak fence) with the textures of the
 * paint stored in the block entity.
 * <p>
 * Blockstate JSON: {@code {"variants": {"": {"type": "enderio:painted_block", "reference": "minecraft:oak_fence"}}}}.
 * Replaces the 1.21 {@code enderio:painted_block} block model loader.
 */
public class PaintedBlockModel implements DynamicBlockStateModel {
    public static final Identifier ID = EnderIO.rl("painted_block");

    /**
     * The block whose model we retexture.
     */
    private final Block reference;

    public PaintedBlockModel(Block reference) {
        this.reference = reference;
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
            List<BlockStateModelPart> parts) {
        ModelData data = level.getModelData(pos);
        BlockState replicaState = PaintRetexturer.replicateState(reference, state);
        long seed = random.nextLong();

        if (state.hasProperty(SlabBlock.TYPE)) {
            // Support slabs with different textures on top and bottom
            SlabType slabType = state.getValue(SlabBlock.TYPE);

            // Bottom slab
            if (slabType == SlabType.BOTTOM || slabType == SlabType.DOUBLE) {
                Block paint = data.get(DoublePaintedBlockEntity.PAINT);
                addPainted(parts, paint, replicaState.setValue(SlabBlock.TYPE, SlabType.BOTTOM), seed, null,
                        PaintedBlockColor::moveTintIndex);
            }

            // Top slab
            if (slabType == SlabType.TOP || slabType == SlabType.DOUBLE) {
                Block paint = data.get(DoublePaintedBlockEntity.PAINT2);
                addPainted(parts, paint, replicaState.setValue(SlabBlock.TYPE, SlabType.TOP), seed, null,
                        IntUnaryOperator.identity());
            }
        } else {
            // Simple model
            addPainted(parts, data.get(SinglePaintedBlockEntity.PAINT), replicaState, seed,
                    PaintRetexturer.facingOf(state), IntUnaryOperator.identity());
        }
    }

    private static void addPainted(List<BlockStateModelPart> output, @Nullable Block paint, BlockState shapeState,
            long seed, @Nullable Direction rotation, IntUnaryOperator tintMapper) {
        if (paint == null) {
            return;
        }

        Material.Baked particle = particleOf(paint);
        for (BlockStateModelPart shapePart : PaintRetexturer.parts(shapeState, seed)) {
            QuadCollection.Builder builder = new QuadCollection.Builder();
            PaintRetexturer.paintQuads(paint, shapePart.getQuads(null), null, rotation, tintMapper)
                    .forEach(builder::addUnculledFace);
            for (Direction side : Direction.values()) {
                for (var quad : PaintRetexturer.paintQuads(paint, shapePart.getQuads(side), side, rotation, tintMapper)) {
                    builder.addCulledFace(side, quad);
                }
            }
            output.add(new SimpleModelWrapper(builder.build(), shapePart.useAmbientOcclusion(), particle));
        }
    }

    private static Material.Baked particleOf(Block paint) {
        return PaintRetexturer.blockModel(paint.defaultBlockState()).particleMaterial();
    }

    @Override
    public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        ModelData data = level.getModelData(pos);
        Block paint = data.get(SinglePaintedBlockEntity.PAINT);
        if (paint != null) {
            Material.Baked material = particleOf(paint);
            if (!ClientSprites.isMissing(material.sprite())) {
                return material;
            }
        }

        if (data.has(DoublePaintedBlockEntity.PAINT2)) {
            paint = data.get(DoublePaintedBlockEntity.PAINT2);
            if (paint != null) {
                return particleOf(paint);
            }
        }

        return particleMaterial();
    }

    @Override
    public Material.Baked particleMaterial() {
        return new Material.Baked(ClientSprites.missing(), false);
    }

    @Override
    public int materialFlags() {
        // Paints may be translucent (e.g. glass), and the paint is only known in the world.
        return 1;
    }

    @Override
    public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        ModelData data = level.getModelData(pos);
        int flags = 0;
        for (var property : List.of(SinglePaintedBlockEntity.PAINT, DoublePaintedBlockEntity.PAINT2)) {
            Block paint = data.get(property);
            if (paint != null) {
                flags |= PaintRetexturer.blockModel(paint.defaultBlockState()).materialFlags();
            }
        }
        return flags;
    }

    public record Unbaked(Block reference) implements CustomUnbakedBlockStateModel {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance
                .group(BuiltInRegistries.BLOCK.byNameCodec().fieldOf("reference").forGetter(Unbaked::reference))
                .apply(instance, Unbaked::new));

        @Override
        public BlockStateModel bake(ModelBaker baker) {
            return new PaintedBlockModel(reference);
        }

        @Override
        public void resolveDependencies(Resolver resolver) {
        }

        @Override
        public MapCodec<? extends CustomUnbakedBlockStateModel> codec() {
            return MAP_CODEC;
        }
    }
}
