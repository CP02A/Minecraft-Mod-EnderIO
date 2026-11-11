package com.enderio.enderio.init;

import com.enderio.core.platform.AttachmentSpec;
import com.enderio.core.platform.EnderAttachment;
import com.enderio.core.platform.Services;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Consumer;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.api.io.RedstoneControl;
import com.enderio.enderio.content.fire_crafting.FireCraftingManager;
import com.enderio.enderio.content.machines.obelisks.aversion.AversionObeliskManager;
import com.enderio.enderio.content.machines.obelisks.inhibitor.InhibitorObeliskManager;
import com.enderio.enderio.content.machines.obelisks.relocator.RelocatorObeliskManager;
import com.enderio.enderio.foundation.attachment.ActionRange;
import com.enderio.enderio.foundation.io.IOConfig;
import com.mojang.serialization.MapCodec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.Optional;

public class EIOAttachments {
    // 26.x stores attachments as a child compound per key ({"value": "..."}); 1.21.1 stored this one as a bare string,
    // which NeoForge can no longer hand to the serializer. Block entities read that form with migrateLegacyRedstoneControl.
    @Deprecated(forRemoval = true, since = "7.1")
    public static final EnderAttachment<RedstoneControl> REDSTONE_CONTROL = Services.ATTACHMENTS.register(
        AttachmentSpec.builder(EnderIO.rl("redstone_control"), () -> RedstoneControl.ALWAYS_ACTIVE)
            .serialize(RedstoneControl.CODEC.fieldOf("value"))
            .build());

    @Deprecated(forRemoval = true, since = "7.1")
    public static final EnderAttachment<ActionRange> ACTION_RANGE = Services.ATTACHMENTS.register(
        AttachmentSpec.builder(EnderIO.rl("action_range"), () -> new ActionRange(3, false))
            .serialize(MapCodec.assumeMapUnsafe(ActionRange.CODEC))
            .build());

    @Deprecated(forRemoval = true, since = "7.1")
    public static final EnderAttachment<IOConfig> IO_CONFIG = Services.ATTACHMENTS.register(
        AttachmentSpec.builder(EnderIO.rl("io_config"), IOConfig::empty)
            .serialize(MapCodec.assumeMapUnsafe(IOConfig.CODEC))
            .build());

    public static final EnderAttachment<AversionObeliskManager> AVERSION_OBELISK_MANAGER = Services.ATTACHMENTS.register(
        AttachmentSpec.builder(EnderIO.rl("aversion_obelisk_manager"), AversionObeliskManager::new).build());

    public static final EnderAttachment<InhibitorObeliskManager> INHIBITOR_OBELISK_MANAGER = Services.ATTACHMENTS.register(
        AttachmentSpec.builder(EnderIO.rl("inhibitor_obelisk_manager"), InhibitorObeliskManager::new).build());

    public static final EnderAttachment<RelocatorObeliskManager> RELOCATOR_OBELISK_MANAGER = Services.ATTACHMENTS.register(
        AttachmentSpec.builder(EnderIO.rl("relocator_obelisk_manager"), RelocatorObeliskManager::new).build());

    public static final EnderAttachment<FireCraftingManager> FIRE_CRAFTING_MANAGER = Services.ATTACHMENTS.register(
        AttachmentSpec.builder(EnderIO.rl("fire_crafting_manager"), FireCraftingManager::new).build());

    /**
     * NeoForge's attachment key in saved block entity data ({@code AttachmentHolder.ATTACHMENTS_NBT_KEY}). Only read to
     * migrate 1.21.1 worlds, which were NeoForge worlds.
     */
    private static final String NEOFORGE_ATTACHMENTS_KEY = "neoforge:attachments";

    /**
     * Restore a {@link #REDSTONE_CONTROL} attachment that 1.21.1 saved as a bare string. NeoForge skips that value when it
     * loads attachments, so it is read from the block entity's raw tag instead. Call before checking {@code has}.
     */
    @SuppressWarnings("removal")
    public static void migrateLegacyRedstoneControl(BlockEntity blockEntity, CompoundTag tag) {
        readLegacyRedstoneControl(tag).ifPresent(value -> REDSTONE_CONTROL.set(blockEntity, value));
    }

    public static Optional<RedstoneControl> readLegacyRedstoneControl(CompoundTag tag) {
        if (!(tag.getCompoundOrEmpty(NEOFORGE_ATTACHMENTS_KEY).get(EnderIO.rl("redstone_control").toString())
            instanceof StringTag legacyValue)) {
            return Optional.empty();
        }

        return RedstoneControl.CODEC.parse(NbtOps.INSTANCE, legacyValue).result();
    }

    /**
     * Attachment types are registered through {@link Services#ATTACHMENTS} when this class loads (during mod
     * construction); there is no deferred register any more.
     */
    public static void register(Consumer<DeferredRegister<?>> registrar) {
    }
}
