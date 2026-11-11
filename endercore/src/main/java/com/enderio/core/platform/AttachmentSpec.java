package com.enderio.core.platform;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Loader-independent description of a data attachment type.
 *
 * @param id           registry id, in the mod's own namespace.
 * @param defaultValue creates the value when a holder without one is read.
 * @param serializer   saves the value with the holder, or null for transient data. A {@link MapCodec} so the
 *                     NeoForge save format stays the same (NeoForge writes the map fields directly; Fabric uses
 *                     {@code serializer.codec()}).
 * @param copyOnDeath  copy the value to the new player entity on respawn.
 * @param syncCodec    syncs the value to clients tracking the holder, or null for server-only data.
 */
public record AttachmentSpec<T>(Identifier id, Supplier<T> defaultValue, @Nullable MapCodec<T> serializer,
    boolean copyOnDeath, @Nullable StreamCodec<? super RegistryFriendlyByteBuf, T> syncCodec) {

    public AttachmentSpec {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(defaultValue, "defaultValue");
        if (copyOnDeath && serializer == null) {
            // NeoForge copies through the serializer, Fabric requires persistence for copyOnDeath.
            throw new IllegalArgumentException("Attachment " + id + ": copyOnDeath needs a serializer");
        }
    }

    public static <T> Builder<T> builder(Identifier id, Supplier<T> defaultValue) {
        return new Builder<>(id, defaultValue);
    }

    public static final class Builder<T> {
        private final Identifier id;
        private final Supplier<T> defaultValue;
        @Nullable
        private MapCodec<T> serializer;
        private boolean copyOnDeath;
        @Nullable
        private StreamCodec<? super RegistryFriendlyByteBuf, T> syncCodec;

        private Builder(Identifier id, Supplier<T> defaultValue) {
            this.id = id;
            this.defaultValue = defaultValue;
        }

        public Builder<T> serialize(MapCodec<T> serializer) {
            this.serializer = serializer;
            return this;
        }

        public Builder<T> copyOnDeath() {
            this.copyOnDeath = true;
            return this;
        }

        public Builder<T> sync(StreamCodec<? super RegistryFriendlyByteBuf, T> syncCodec) {
            this.syncCodec = syncCodec;
            return this;
        }

        public AttachmentSpec<T> build() {
            return new AttachmentSpec<>(id, defaultValue, serializer, copyOnDeath, syncCodec);
        }
    }
}
