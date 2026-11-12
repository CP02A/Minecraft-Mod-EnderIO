package com.enderio.core.common.util;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import com.enderio.core.platform.Services;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Builds a {@link SavedDataType} for saved data that is written as a {@link CompoundTag}, keeping the pre-26.1 NBT format.
 * <p>
 * Note: since 26.1 saved data lives at {@code data/<namespace>/<path>.dat} rather than {@code data/<name>.dat}.
 * Ender IO moves its 1.21.1 files in {@code LegacySavedDataMigration}. The file keeps vanilla's {@code DataVersion}, but
 * no DataFixer runs on it (the type has no {@code DataFixTypes}).
 */
public final class NbtSavedDataType {
    private NbtSavedDataType() {
    }

    @FunctionalInterface
    public interface Loader<T> {
        T load(CompoundTag tag, HolderLookup.Provider registries);
    }

    @FunctionalInterface
    public interface Saver<T> {
        CompoundTag save(T data, CompoundTag tag, HolderLookup.Provider registries);
    }

    public static <T extends SavedData> SavedDataType<T> create(Identifier id, Supplier<T> constructor, Loader<T> loader, Saver<T> saver) {
        // Vanilla constructor (no data fixer): the registries come from the running server, as for global data
        // before. NeoForge's level-aware constructor is not available on other loaders.
        return new SavedDataType<>(id, constructor, CompoundTag.CODEC.xmap(
            tag -> loader.load(tag, registries(null)),
            data -> saver.save(data, new CompoundTag(), registries(null))), null);
    }

    private static HolderLookup.Provider registries(@Nullable ServerLevel level) {
        if (level != null) {
            return level.registryAccess();
        }

        return Objects.requireNonNull(Services.PLATFORM.currentServer(), "No server running").registryAccess();
    }
}
