package com.enderio.core.common.util;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.storage.TagValueOutput;

/**
 * Helpers for working with entity data as NBT now that entities save through {@link net.minecraft.world.level.storage.ValueOutput}.
 */
public final class EntityNBT {
    private EntityNBT() {
    }

    /**
     * Save an entity's data, without its type id.
     */
    public static CompoundTag saveWithoutId(Entity entity) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, entity.registryAccess());
        entity.saveWithoutId(output);
        return output.buildResult();
    }
}
