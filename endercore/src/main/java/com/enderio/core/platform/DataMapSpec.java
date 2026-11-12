package com.enderio.core.platform;

import com.mojang.serialization.Codec;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Describes a data map: a value of type {@code T} attached to registry entries of type {@code R} by data packs, read
 * from {@code data/<id namespace>/data_maps/<registry path>/<id path>.json} (the NeoForge data map format, see
 * {@link PlatformDataMaps}).
 *
 * @param id            the data map id, in the mod's own namespace.
 * @param registry      the registry whose entries carry the values.
 * @param codec         the codec of a value in the JSON files.
 * @param networkCodec  the codec used to sync values to clients, or null if the map is server-only.
 * @param mandatorySync whether clients must know the map to connect (only with a network codec).
 * @param removable     whether files may remove values with targeted removers ({@code "remove": {"id": {}}}); this
 *                      is the NeoForge {@code AdvancedDataMapType} with the default remover. Plain removals of whole
 *                      entries ({@code "remove": ["id"]}) work either way.
 */
public record DataMapSpec<R, T>(Identifier id, ResourceKey<Registry<R>> registry, Codec<T> codec,
    @Nullable Codec<T> networkCodec, boolean mandatorySync, boolean removable) {

    public DataMapSpec {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(registry, "registry");
        Objects.requireNonNull(codec, "codec");
    }

    public static <R, T> DataMapSpec<R, T> of(Identifier id, ResourceKey<Registry<R>> registry, Codec<T> codec) {
        return new DataMapSpec<>(id, registry, codec, null, false, false);
    }

    /**
     * Syncs the values to clients.
     */
    public DataMapSpec<R, T> synced(Codec<T> networkCodec, boolean mandatory) {
        return new DataMapSpec<>(id, registry, codec, networkCodec, mandatory, removable);
    }

    /**
     * Allows targeted removals with the default remover (see {@link #removable()}).
     */
    public DataMapSpec<R, T> withRemover() {
        return new DataMapSpec<>(id, registry, codec, networkCodec, mandatorySync, true);
    }
}
