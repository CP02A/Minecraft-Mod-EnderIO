package com.enderio.enderio.client.content.conduits.model;

import com.enderio.enderio.EnderIO;
import com.enderio.enderio.api.EnderIODataComponents;
import com.enderio.enderio.api.conduits.Conduit;
import com.enderio.enderio.client.foundation.ClientSprites;
import com.enderio.enderio.client.foundation.model.ItemGeometry;
import com.enderio.enderio.client.foundation.model.Quads;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4fc;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Conduit item model: the conduit item geometry retextured with the texture of the conduit in the
 * {@link EnderIODataComponents#CONDUIT} component.
 * <p>
 * Item model JSON: {@code {"model": {"type": "enderio:conduit", "model": "enderio:item/conduit"}}}, where the
 * geometry is a plain block model (the 1.21 {@code enderio:conduit_item} loader is gone).
 */
public class ConduitItemModel implements ItemModel {
    public static final Identifier ID = EnderIO.rl("conduit");

    private final ItemGeometry geometry;
    private final Map<Holder<Conduit<?, ?>>, ItemQuads> cache = new ConcurrentHashMap<>();

    public ConduitItemModel(ItemGeometry geometry) {
        this.geometry = geometry;
    }

    @Override
    public void update(ItemStackRenderState output, ItemStack item, ItemModelResolver resolver,
            ItemDisplayContext displayContext, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        output.appendModelIdentityElement(this);
        Holder<Conduit<?, ?>> conduit = item.get(EnderIODataComponents.CONDUIT);
        ItemQuads quads;
        if (conduit == null) {
            quads = geometry.itemQuads();
        } else {
            output.appendModelIdentityElement(conduit);
            quads = cache.computeIfAbsent(conduit, c -> ItemQuads.split(
                    Quads.retexture(ClientSprites.block(c.value().texture())).process(geometry.quads().getAll())));
        }

        geometry.addLayer(output, displayContext, quads);
    }

    public record Unbaked(Identifier model) implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance
                .group(Identifier.CODEC.fieldOf("model").forGetter(Unbaked::model))
                .apply(instance, Unbaked::new));

        @Override
        public void resolveDependencies(Resolver resolver) {
            resolver.markDependency(model);
        }

        @Override
        public ItemModel bake(BakingContext context, Matrix4fc transformation) {
            return new ConduitItemModel(ItemGeometry.bake(context, model, transformation));
        }

        @Override
        public MapCodec<? extends ItemModel.Unbaked> type() {
            return MAP_CODEC;
        }
    }
}
