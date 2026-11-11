package com.enderio.enderio.api.conduits.model;

import com.enderio.enderio.api.conduits.Conduit;
import com.enderio.enderio.api.conduits.bundle.ConduitBundle;
import com.enderio.enderio.api.conduits.network.node.ConduitNode;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public interface ConduitModelModifier {

    /**
     * Create additional quads to be rendered at the point of conduit connection.
     * The quads are rotated and moved into place by the conduit bundle model; their render layer comes from the
     * quad itself.
     *
     * @param facing the cull face being collected, or {@code null} for unculled quads.
     */
    default List<BakedQuad> createConnectionQuads(Holder<Conduit<?, ?>> conduit, @Nullable CompoundTag extraWorldData,
            @Nullable Direction facing, Direction connectionDirection, RandomSource rand) {
        return List.of();
    }

    /**
     * Gets the conduit texture to display, given the data.
     * @param extraWorldData client data from {@link Conduit#getExtraWorldData(ConduitBundle, ConduitNode)}.
     */
    default Identifier getTexture(Holder<Conduit<?, ?>> conduit, @Nullable CompoundTag extraWorldData) {
        return conduit.value().texture();
    }

    /**
     * @return ids of block models this modifier needs. They are loaded as standalone model parts and can be fetched
     *         with {@code ConduitAdditionalModels.modelOf(id)} on the client.
     */
    default List<Identifier> getModelDependencies() {
        return List.of();
    }
}
