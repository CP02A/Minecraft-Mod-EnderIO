package com.enderio.core.platform;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Render data a block entity hands to its block state model (e.g. the paint of a painted block), loader-neutral.
 * <p>
 * Block entities provide it by implementing {@link EnderModelDataProvider}; client models read it with
 * {@code ClientServices.CLIENT.getModelData(level, pos)}. NeoForge passes it inside its {@code ModelData}
 * (through its model data manager, so section rebuilds read a thread-safe snapshot); Fabric as the block entity's
 * render data ({@code RenderDataBlockEntity}). Same semantics as NeoForge's {@code ModelData}: immutable, keys are
 * compared by identity, {@link #has} is true for a key set to {@code null}, and no equality beyond identity.
 */
public final class EnderModelData {
    public static final EnderModelData EMPTY = new EnderModelData(Map.of());

    private final Map<EnderModelProperty<?>, Object> properties;

    private EnderModelData(Map<EnderModelProperty<?>, Object> properties) {
        this.properties = properties;
    }

    public static Builder builder() {
        return new Builder(null);
    }

    public static <T> EnderModelData of(EnderModelProperty<T> property, @Nullable T value) {
        return builder().with(property, value).build();
    }

    public Builder derive() {
        return new Builder(this);
    }

    public boolean isEmpty() {
        return properties.isEmpty();
    }

    public boolean has(EnderModelProperty<?> property) {
        return properties.containsKey(property);
    }

    @Nullable
    @SuppressWarnings("unchecked")
    public <T> T get(EnderModelProperty<T> property) {
        return (T) properties.get(property);
    }

    @Override
    public String toString() {
        return "EnderModelData" + properties;
    }

    public static final class Builder {
        private final Map<EnderModelProperty<?>, Object> properties;

        private Builder(@Nullable EnderModelData parent) {
            properties = parent == null ? new IdentityHashMap<>() : new IdentityHashMap<>(parent.properties);
        }

        @Contract("_, _ -> this")
        public <T> Builder with(EnderModelProperty<T> property, @Nullable T value) {
            properties.put(property, value);
            return this;
        }

        /**
         * @return the data, or {@link #EMPTY} if nothing was set.
         */
        public EnderModelData build() {
            return properties.isEmpty() ? EMPTY : new EnderModelData(new IdentityHashMap<>(properties));
        }
    }
}
