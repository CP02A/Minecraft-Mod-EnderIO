package com.enderio.core.platform;

import org.jetbrains.annotations.Nullable;

/**
 * Data attachments on block entities, entities, chunks and levels.
 * <p>
 * NeoForge: {@code AttachmentType} registered in {@code NeoForgeRegistries.ATTACHMENT_TYPES}.
 * Fabric: {@code AttachmentRegistry} ({@code persistent}, {@code copyOnDeath}, {@code syncWith}).
 * <p>
 * Shared code uses the typed methods on {@link EnderAttachment}; the holder methods here take {@code Object} so
 * that one implementation covers every holder kind. They throw {@link IllegalArgumentException} for objects that
 * cannot hold attachments.
 */
public interface PlatformAttachments {

    /**
     * Creates an attachment type and registers it with the loader. Call during mod construction (from a static
     * initializer is fine), before registries are filled.
     *
     * @throws IllegalStateException if registration has already happened or the id is taken.
     */
    <T> EnderAttachment<T> register(AttachmentSpec<T> spec);

    /**
     * Returns the value, creating and storing the default value if the holder has none.
     */
    <T> T get(Object holder, EnderAttachment<T> type);

    @Nullable
    <T> T getExisting(Object holder, EnderAttachment<T> type);

    boolean has(Object holder, EnderAttachment<?> type);

    /**
     * @return the previous value, or null if there was none.
     */
    @Nullable
    <T> T set(Object holder, EnderAttachment<T> type, T value);

    /**
     * @return the removed value, or null if there was none.
     */
    @Nullable
    <T> T remove(Object holder, EnderAttachment<T> type);
}
