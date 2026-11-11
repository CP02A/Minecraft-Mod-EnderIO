package com.enderio.modded_conduits.common.modules.appeng;

import appeng.api.networking.IManagedGridNode;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

/**
 * AE2 26.x serializes managed grid nodes through {@code ValueInput}/{@code ValueOutput}. The conduit data codecs keep
 * the node as a {@link CompoundTag}, so these helpers convert between the two.
 */
final class ManagedNodeTags {
    private ManagedNodeTags() {
    }

    static CompoundTag save(IManagedGridNode node) {
        // The codec that calls this has no registry access; the managed node only stores plain values.
        TagValueOutput output = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
        node.serialize(output);
        return output.buildResult();
    }

    static void load(IManagedGridNode node, CompoundTag tag, HolderLookup.Provider registries) {
        node.deserialize(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
    }
}
