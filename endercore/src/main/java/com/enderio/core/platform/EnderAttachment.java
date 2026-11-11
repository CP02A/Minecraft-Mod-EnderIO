package com.enderio.core.platform;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

/**
 * A registered data attachment type. Use these methods instead of the NeoForge-injected
 * {@code holder.getData(TYPE)}, which do not exist on Fabric.
 * <p>
 * Holders: block entities, entities, chunks and levels (on Fabric, only server levels keep level attachments).
 */
public final class EnderAttachment<T> {
    private final AttachmentSpec<T> spec;
    private final Object platformType;

    /**
     * Created by {@link PlatformAttachments#register(AttachmentSpec)} only.
     */
    @ApiStatus.Internal
    public EnderAttachment(AttachmentSpec<T> spec, Object platformType) {
        this.spec = spec;
        this.platformType = platformType;
    }

    public Identifier id() {
        return spec.id();
    }

    public AttachmentSpec<T> spec() {
        return spec;
    }

    /**
     * The loader's attachment type object (NeoForge {@code AttachmentType}, Fabric {@code AttachmentType}).
     */
    @ApiStatus.Internal
    public Object platformType() {
        return platformType;
    }

    // region Block entity

    public T get(BlockEntity holder) {
        return Services.ATTACHMENTS.get(holder, this);
    }

    @Nullable
    public T getExisting(BlockEntity holder) {
        return Services.ATTACHMENTS.getExisting(holder, this);
    }

    public boolean has(BlockEntity holder) {
        return Services.ATTACHMENTS.has(holder, this);
    }

    @Nullable
    public T set(BlockEntity holder, T value) {
        return Services.ATTACHMENTS.set(holder, this, value);
    }

    @Nullable
    public T remove(BlockEntity holder) {
        return Services.ATTACHMENTS.remove(holder, this);
    }

    // endregion

    // region Entity

    public T get(Entity holder) {
        return Services.ATTACHMENTS.get(holder, this);
    }

    @Nullable
    public T getExisting(Entity holder) {
        return Services.ATTACHMENTS.getExisting(holder, this);
    }

    public boolean has(Entity holder) {
        return Services.ATTACHMENTS.has(holder, this);
    }

    @Nullable
    public T set(Entity holder, T value) {
        return Services.ATTACHMENTS.set(holder, this, value);
    }

    @Nullable
    public T remove(Entity holder) {
        return Services.ATTACHMENTS.remove(holder, this);
    }

    // endregion

    // region Chunk

    public T get(ChunkAccess holder) {
        return Services.ATTACHMENTS.get(holder, this);
    }

    @Nullable
    public T getExisting(ChunkAccess holder) {
        return Services.ATTACHMENTS.getExisting(holder, this);
    }

    public boolean has(ChunkAccess holder) {
        return Services.ATTACHMENTS.has(holder, this);
    }

    @Nullable
    public T set(ChunkAccess holder, T value) {
        return Services.ATTACHMENTS.set(holder, this, value);
    }

    @Nullable
    public T remove(ChunkAccess holder) {
        return Services.ATTACHMENTS.remove(holder, this);
    }

    // endregion

    // region Level

    public T get(Level holder) {
        return Services.ATTACHMENTS.get(holder, this);
    }

    @Nullable
    public T getExisting(Level holder) {
        return Services.ATTACHMENTS.getExisting(holder, this);
    }

    public boolean has(Level holder) {
        return Services.ATTACHMENTS.has(holder, this);
    }

    @Nullable
    public T set(Level holder, T value) {
        return Services.ATTACHMENTS.set(holder, this, value);
    }

    @Nullable
    public T remove(Level holder) {
        return Services.ATTACHMENTS.remove(holder, this);
    }

    // endregion

    @Override
    public String toString() {
        return "EnderAttachment[" + id() + "]";
    }
}
