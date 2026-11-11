package com.enderio.enderio.client.content.paint.model;

import com.enderio.enderio.client.foundation.ClientSprites;
import com.enderio.enderio.client.foundation.model.Quads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

/**
 * Retextures the quads of a "shape" model (the block that is painted) with the textures of the paint block.
 */
public final class PaintRetexturer {
    private PaintRetexturer() {
    }

    public static BlockStateModel blockModel(BlockState state) {
        return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
    }

    public static List<BlockStateModelPart> parts(BlockState state, long seed) {
        List<BlockStateModelPart> parts = new ArrayList<>();
        blockModel(state).collectParts(RandomSource.create(seed), parts);
        return parts;
    }

    /**
     * Replicate the painted block state as the reference block.
     */
    public static BlockState replicateState(Block reference, @Nullable BlockState selfState) {
        BlockState toState = reference.defaultBlockState();
        if (selfState == null) {
            return toState;
        }

        for (Property<?> property : selfState.getProperties()) {
            if (property instanceof BooleanProperty booleanProperty && toState.hasProperty(booleanProperty)) {
                toState = toState.setValue(booleanProperty, selfState.getValue(booleanProperty));
            }

            // noinspection rawtypes,unchecked
            if (property instanceof EnumProperty enumProperty && toState.hasProperty(enumProperty)) {
                // noinspection unchecked
                toState = toState.setValue(enumProperty, selfState.getValue(enumProperty));
            }
        }

        return toState;
    }

    public static BlockState paintWithRotation(Block paint, @Nullable Direction rotation) {
        BlockState state = paint.defaultBlockState();
        if (rotation != null) {
            for (Property<?> property : state.getProperties()) {
                if (property instanceof EnumProperty<?> enumProperty && enumProperty.getValueClass() == Direction.class
                        && enumProperty.getPossibleValues().contains(rotation)) {
                    // noinspection unchecked
                    state = state.setValue((EnumProperty<Direction>) enumProperty, rotation);
                }
            }
        }
        return state;
    }

    /**
     * @return the facing of the block state (opposite of any direction property), or null.
     */
    @Nullable
    public static Direction facingOf(BlockState state) {
        Direction direction = null;
        for (Property<?> property : state.getProperties()) {
            if (property instanceof EnumProperty<?> enumProperty && enumProperty.getValueClass() == Direction.class) {
                direction = ((Direction) state.getValue(enumProperty)).getOpposite();
            }
        }
        return direction;
    }

    private record SpriteData(TextureAtlasSprite sprite, boolean tinted) {
    }

    @Nullable
    private static SpriteData firstSprite(List<BlockStateModelPart> paintParts, @Nullable Direction side) {
        for (BlockStateModelPart part : paintParts) {
            List<BakedQuad> quads = part.getQuads(side);
            if (!quads.isEmpty()) {
                BakedQuad quad = quads.getFirst();
                return new SpriteData(quad.materialInfo().sprite(), quad.materialInfo().isTinted());
            }
        }
        return null;
    }

    /**
     * Paint the shape quads (all on the same cull side).
     *
     * @param tintMapper applied to the tint index of tinted painted quads (which start out at 0).
     */
    public static List<BakedQuad> paintQuads(Block paint, List<BakedQuad> shape, @Nullable Direction side,
            @Nullable Direction rotation, IntUnaryOperator tintMapper) {
        if (shape.isEmpty()) {
            return List.of();
        }

        BlockState paintState = paintWithRotation(paint, rotation);
        List<BlockStateModelPart> paintParts = parts(paintState, 42L);
        SpriteData sideData = firstSprite(paintParts, side);

        List<BakedQuad> result = new ArrayList<>(shape.size());
        for (BakedQuad shapeQuad : shape) {
            SpriteData data = sideData;
            if (data == null) {
                // Fallback: e.g. faces that are not on a full block side have no cull face; use the quad direction.
                data = firstSprite(paintParts, shapeQuad.direction());
            }
            if (data == null) {
                data = new SpriteData(ClientSprites.missing(), false);
            }

            BakedQuad painted = Quads.retexture(shapeQuad, data.sprite(), data.tinted());
            if (data.tinted()) {
                painted = Quads.tintIndex(tintMapper).apply(painted);
            }
            result.add(painted);
        }
        return result;
    }
}
