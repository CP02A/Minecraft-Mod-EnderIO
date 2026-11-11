package com.enderio.enderio.client.content.conduits.model.facades;

import com.enderio.enderio.EnderIO;
import com.enderio.enderio.client.foundation.model.ItemGeometry;
import com.enderio.enderio.init.EIODataComponents;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4fc;

/**
 * Facade item model: without paint it shows the plain facade model; with paint it shows the paint's item model with
 * the facade overlay on top.
 * <p>
 * Item model JSON:
 * <pre>{@code
 * {"model": {"type": "enderio:facade", "model": "enderio:block/conduit_facade", "overlay": "enderio:block/conduit_facade_overlay"}}
 * }</pre>
 */
public class FacadeItemModel implements ItemModel {
    public static final Identifier ID = EnderIO.rl("facade");

    private final ItemGeometry unpainted;
    private final ItemGeometry overlay;

    public FacadeItemModel(ItemGeometry unpainted, ItemGeometry overlay) {
        this.unpainted = unpainted;
        this.overlay = overlay;
    }

    @Override
    public void update(ItemStackRenderState output, ItemStack item, ItemModelResolver resolver,
            ItemDisplayContext displayContext, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        output.appendModelIdentityElement(this);
        var paintData = item.get(EIODataComponents.BLOCK_PAINT);
        if (paintData == null) {
            unpainted.addLayer(output, displayContext);
            return;
        }

        ItemStack paintStack = paintData.paint().asItem().getDefaultInstance();
        resolver.appendItemLayers(output, paintStack, displayContext, level, owner, seed);
        overlay.addLayer(output, displayContext);
    }

    public record Unbaked(Identifier model, Identifier overlay) implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance
                .group(Identifier.CODEC.fieldOf("model").forGetter(Unbaked::model),
                        Identifier.CODEC.fieldOf("overlay").forGetter(Unbaked::overlay))
                .apply(instance, Unbaked::new));

        @Override
        public void resolveDependencies(Resolver resolver) {
            resolver.markDependency(model);
            resolver.markDependency(overlay);
        }

        @Override
        public ItemModel bake(BakingContext context, Matrix4fc transformation) {
            return new FacadeItemModel(ItemGeometry.bake(context, model, transformation),
                    ItemGeometry.bake(context, overlay, transformation));
        }

        @Override
        public MapCodec<? extends ItemModel.Unbaked> type() {
            return MAP_CODEC;
        }
    }
}
