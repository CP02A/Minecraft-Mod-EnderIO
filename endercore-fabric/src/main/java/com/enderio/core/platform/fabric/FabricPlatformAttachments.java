package com.enderio.core.platform.fabric;

import com.enderio.core.platform.AttachmentSpec;
import com.enderio.core.platform.EnderAttachment;
import com.enderio.core.platform.PlatformAttachments;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import org.jetbrains.annotations.Nullable;

/**
 * Data attachments on Fabric's data attachment API. Same ids and the same {@code MapCodec} (as a codec) as on
 * NeoForge. Synced attachments sync to every player tracking the holder ({@link AttachmentSyncPredicate#all()}).
 * <p>
 * Behaviour differences: Fabric keeps level attachments only on server levels, and persists values with
 * {@code serializer.codec()} (a nested object) where NeoForge writes the map fields flat.
 */
public final class FabricPlatformAttachments implements PlatformAttachments {
    @Override
    public <T> EnderAttachment<T> register(AttachmentSpec<T> spec) {
        AttachmentType<T> type = AttachmentRegistry.create(spec.id(), builder -> {
            builder.initializer(spec.defaultValue());
            if (spec.serializer() != null) {
                builder.persistent(spec.serializer().codec());
            }

            if (spec.copyOnDeath()) {
                builder.copyOnDeath();
            }

            if (spec.syncCodec() != null) {
                builder.syncWith(spec.syncCodec(), AttachmentSyncPredicate.all());
            }
        });

        return new EnderAttachment<>(spec, type);
    }

    @Override
    public <T> T get(Object holder, EnderAttachment<T> type) {
        return target(holder).getAttachedOrCreate(type(type));
    }

    @Override
    public <T> @Nullable T getExisting(Object holder, EnderAttachment<T> type) {
        return target(holder).getAttached(type(type));
    }

    @Override
    public boolean has(Object holder, EnderAttachment<?> type) {
        return target(holder).hasAttached(type(type));
    }

    @Override
    public <T> @Nullable T set(Object holder, EnderAttachment<T> type, T value) {
        return target(holder).setAttached(type(type), value);
    }

    @Override
    public <T> @Nullable T remove(Object holder, EnderAttachment<T> type) {
        return target(holder).removeAttached(type(type));
    }

    @SuppressWarnings("unchecked")
    static <T> AttachmentType<T> type(EnderAttachment<T> attachment) {
        return (AttachmentType<T>) attachment.platformType();
    }

    private static AttachmentTarget target(Object holder) {
        if (holder instanceof AttachmentTarget target) {
            return target;
        }

        throw new IllegalArgumentException(holder.getClass().getName() + " cannot hold data attachments");
    }
}
