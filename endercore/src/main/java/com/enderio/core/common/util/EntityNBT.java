package com.enderio.core.common.util;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import org.slf4j.Logger;

import java.util.Optional;

/**
 * Helpers for working with entity data as NBT now that entities save through {@link net.minecraft.world.level.storage.ValueOutput}.
 */
public final class EntityNBT {
    private static final Logger LOGGER = LogUtils.getLogger();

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

    /**
     * Create an entity from NBT that contains its type id ({@code "id"}), like the old {@code EntityType.create(CompoundTag, Level)}.
     * Spawn checks (e.g. peaceful difficulty) are skipped, matching the old behaviour.
     */
    public static Optional<Entity> create(CompoundTag tagWithId, Level level, EntitySpawnReason reason) {
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(LOGGER)) {
            return EntityType.create(TagValueInput.create(reporter, level.registryAccess(), tagWithId), level,
                    new EntitySpawnRequest(reason, true));
        }
    }
}
