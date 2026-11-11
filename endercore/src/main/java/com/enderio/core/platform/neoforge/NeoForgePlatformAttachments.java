package com.enderio.core.platform.neoforge;

import com.enderio.core.platform.AttachmentSpec;
import com.enderio.core.platform.EnderAttachment;
import com.enderio.core.platform.PendingRegistrations;
import com.enderio.core.platform.PlatformAttachments;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import org.jetbrains.annotations.Nullable;

/**
 * Builds the NeoForge {@link AttachmentType} right away and registers it in {@code RegisterEvent}
 * (see {@link NeoForgeModBusHooks}).
 */
public final class NeoForgePlatformAttachments implements PlatformAttachments {
    static final PendingRegistrations<EnderAttachment<?>> ATTACHMENTS = new PendingRegistrations<>("attachment types");

    @Override
    public <T> EnderAttachment<T> register(AttachmentSpec<T> spec) {
        AttachmentType.Builder<T> builder = AttachmentType.builder(spec.defaultValue());
        if (spec.serializer() != null) {
            builder.serialize(spec.serializer());
        }

        if (spec.copyOnDeath()) {
            builder.copyOnDeath();
        }

        if (spec.syncCodec() != null) {
            builder.sync(spec.syncCodec());
        }

        var attachment = new EnderAttachment<>(spec, builder.build());
        ATTACHMENTS.add(attachment);
        return attachment;
    }

    @Override
    public <T> T get(Object holder, EnderAttachment<T> type) {
        return holder(holder).getData(type(type));
    }

    @Override
    public <T> @Nullable T getExisting(Object holder, EnderAttachment<T> type) {
        return holder(holder).getExistingDataOrNull(type(type));
    }

    @Override
    public boolean has(Object holder, EnderAttachment<?> type) {
        return holder(holder).hasData(type(type));
    }

    @Override
    public <T> @Nullable T set(Object holder, EnderAttachment<T> type, T value) {
        return holder(holder).setData(type(type), value);
    }

    @Override
    public <T> @Nullable T remove(Object holder, EnderAttachment<T> type) {
        return holder(holder).removeData(type(type));
    }

    @SuppressWarnings("unchecked")
    static <T> AttachmentType<T> type(EnderAttachment<T> attachment) {
        return (AttachmentType<T>) attachment.platformType();
    }

    private static IAttachmentHolder holder(Object holder) {
        if (holder instanceof IAttachmentHolder attachmentHolder) {
            return attachmentHolder;
        }

        throw new IllegalArgumentException(holder.getClass().getName() + " cannot hold data attachments");
    }
}
