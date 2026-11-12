package com.enderio.core.platform.neoforge;

import java.util.Map;
import com.enderio.core.platform.DataMapSpec;
import com.enderio.core.platform.EnderDataMap;
import com.enderio.core.platform.PendingRegistrations;
import com.enderio.core.platform.PlatformDataMaps;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.registries.datamaps.AdvancedDataMapType;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Data maps are NeoForge {@link DataMapType}s, built when registered and queued for
 * {@link RegisterDataMapTypesEvent} (see {@link NeoForgeModBusHooks}).
 */
public final class NeoForgePlatformDataMaps implements PlatformDataMaps {
    static final PendingRegistrations<DataMapType<?, ?>> DATA_MAPS = new PendingRegistrations<>("data map types");

    @Override
    public <R, T> EnderDataMap<R, T> register(DataMapSpec<R, T> spec) {
        DataMapType<R, T> type = spec.removable() ? advanced(spec) : basic(spec);
        DATA_MAPS.add(type);
        return new NeoForgeDataMap<>(type);
    }

    private static <R, T> DataMapType<R, T> basic(DataMapSpec<R, T> spec) {
        var builder = DataMapType.builder(spec.id(), spec.registry(), spec.codec());
        if (spec.networkCodec() != null) {
            builder.synced(spec.networkCodec(), spec.mandatorySync());
        }

        return builder.build();
    }

    private static <R, T> DataMapType<R, T> advanced(DataMapSpec<R, T> spec) {
        var builder = AdvancedDataMapType.builder(spec.id(), spec.registry(), spec.codec());
        if (spec.networkCodec() != null) {
            builder.synced(spec.networkCodec(), spec.mandatorySync());
        }

        return builder.build();
    }

    /**
     * @return the NeoForge data map type behind {@code dataMap}, for NeoForge-only code (datagen, other mods' APIs).
     */
    @SuppressWarnings("unchecked")
    public static <R, T> DataMapType<R, T> type(EnderDataMap<R, T> dataMap) {
        return ((NeoForgeDataMap<R, T>) dataMap).type();
    }

    static void registerAll(RegisterDataMapTypesEvent event) {
        DATA_MAPS.replay(event::register);
    }

    private record NeoForgeDataMap<R, T>(DataMapType<R, T> type) implements EnderDataMap<R, T> {
        @Override
        public Identifier id() {
            return type.id();
        }

        @Override
        public ResourceKey<Registry<R>> registry() {
            return type.registryKey();
        }

        @Override
        public @Nullable T get(Holder<R> holder) {
            return holder.getData(type);
        }

        @Override
        public Map<ResourceKey<R>, T> all(Registry<R> registry) {
            return registry.getDataMap(type);
        }
    }
}
