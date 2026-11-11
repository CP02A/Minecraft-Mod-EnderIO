package com.enderio.enderio.client.content.paint.model;

import com.enderio.enderio.EnderIO;
import com.enderio.enderio.content.paint.BlockPaintData;
import com.enderio.enderio.init.EIODataComponents;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4fc;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntUnaryOperator;

/**
 * Item model of painted blocks: the geometry of the reference block's item model, retextured with the paint stored
 * in the {@link EIODataComponents#BLOCK_PAINT} component.
 * <p>
 * Item model JSON:
 * <pre>{@code
 * {"model": {"type": "enderio:painted_block", "model": "minecraft:block/oak_fence_inventory", "item_texture_rotation": "north"}}
 * }</pre>
 * {@code item_texture_rotation} is optional and is used to fix stairs.
 */
public class PaintedItemModel implements ItemModel {
    public static final Identifier ID = EnderIO.rl("painted_block");

    private final QuadCollection shape;
    private final ItemQuads unpainted;
    private final ModelRenderProperties properties;
    private final Matrix4fc transformation;
    private final Vector3fc[] extents;
    @Nullable
    private final Direction rotateItemTo;
    private final Map<Block, ItemQuads> paintedCache = new ConcurrentHashMap<>();

    public PaintedItemModel(QuadCollection shape, ModelRenderProperties properties, Matrix4fc transformation,
            @Nullable Direction rotateItemTo) {
        this.shape = shape;
        this.unpainted = ItemQuads.split(shape.getAll());
        this.properties = properties;
        this.transformation = transformation;
        this.rotateItemTo = rotateItemTo;
        this.extents = CuboidItemModelWrapper.computeExtents(shape.getAll());
    }

    @Override
    public void update(ItemStackRenderState output, ItemStack item, ItemModelResolver resolver,
            ItemDisplayContext displayContext, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        output.appendModelIdentityElement(this);
        ItemStackRenderState.LayerRenderState layer = output.newLayer();

        BlockPaintData paintData = item.get(EIODataComponents.BLOCK_PAINT);
        ItemQuads quads = unpainted;
        if (paintData != null) {
            Block paint = paintData.paint();
            output.appendModelIdentityElement(paint);
            quads = paintedCache.computeIfAbsent(paint, this::paint);

            BlockState paintState = paint.defaultBlockState();
            BlockTintSource tint = Minecraft.getInstance().getBlockColors().getTintSource(paintState, 0);
            if (tint != null) {
                int color = tint.color(paintState);
                layer.tintLayers().add(color);
                output.appendModelIdentityElement(color);
            }
        }

        layer.setExtents(() -> extents);
        layer.setLocalTransform(transformation);
        properties.applyToLayer(layer, displayContext);
        layer.setQuads(quads);
    }

    private ItemQuads paint(Block paint) {
        List<BakedQuad> result = new ArrayList<>(PaintRetexturer.paintQuads(paint, shape.getQuads(null), null,
                rotateItemTo, IntUnaryOperator.identity()));
        for (Direction side : Direction.values()) {
            result.addAll(PaintRetexturer.paintQuads(paint, shape.getQuads(side), side, rotateItemTo,
                    IntUnaryOperator.identity()));
        }
        return ItemQuads.split(result);
    }

    public record Unbaked(Identifier model, Optional<Direction> rotateItemTo) implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance
                .group(Identifier.CODEC.fieldOf("model").forGetter(Unbaked::model),
                        Direction.CODEC.optionalFieldOf("item_texture_rotation").forGetter(Unbaked::rotateItemTo))
                .apply(instance, Unbaked::new));

        @Override
        public void resolveDependencies(Resolver resolver) {
            resolver.markDependency(model);
        }

        @Override
        public ItemModel bake(BakingContext context, Matrix4fc transformation) {
            ModelBaker baker = context.blockModelBaker();
            ResolvedModel resolvedModel = baker.getModel(model);
            TextureSlots textureSlots = resolvedModel.getTopTextureSlots();
            QuadCollection quads = resolvedModel.bakeTopGeometry(textureSlots, baker, BlockModelRotation.IDENTITY);
            ModelRenderProperties properties = ModelRenderProperties.fromResolvedModel(baker, resolvedModel,
                    textureSlots);
            return new PaintedItemModel(quads, properties, transformation, rotateItemTo.orElse(null));
        }

        @Override
        public MapCodec<? extends ItemModel.Unbaked> type() {
            return MAP_CODEC;
        }
    }
}
