package com.enderio.enderio.init;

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
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.Optional;
import java.util.function.Supplier;
import java.util.function.Consumer;

public class EIOAttachments {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister
            .create(NeoForgeRegistries.ATTACHMENT_TYPES, EnderIO.MOD_ID);

    // 26.x stores attachments as a child compound per key ({"value": "..."}); 1.21.1 stored this one as a bare string,
    // which NeoForge can no longer hand to the serializer. Block entities read that form with migrateLegacyRedstoneControl.
    @Deprecated(forRemoval = true, since = "7.1")
    public static final Supplier<AttachmentType<RedstoneControl>> REDSTONE_CONTROL = ATTACHMENT_TYPES.register(
            "redstone_control",
            () -> AttachmentType.builder(() -> RedstoneControl.ALWAYS_ACTIVE).serialize(RedstoneControl.CODEC.fieldOf("value")).build());

    @Deprecated(forRemoval = true, since = "7.1")
    public static final Supplier<AttachmentType<ActionRange>> ACTION_RANGE = ATTACHMENT_TYPES.register("action_range",
            () -> AttachmentType.builder(() -> new ActionRange(3, false)).serialize(MapCodec.assumeMapUnsafe(ActionRange.CODEC)).build());

    @Deprecated(forRemoval = true, since = "7.1")
    public static final Supplier<AttachmentType<IOConfig>> IO_CONFIG = ATTACHMENT_TYPES.register("io_config",
            () -> AttachmentType.builder(IOConfig::empty).serialize(MapCodec.assumeMapUnsafe(IOConfig.CODEC)).build());

    public static final Supplier<AttachmentType<AversionObeliskManager>> AVERSION_OBELISK_MANAGER = ATTACHMENT_TYPES
            .register("aversion_obelisk_manager", () -> AttachmentType.builder(AversionObeliskManager::new).build());

    public static final Supplier<AttachmentType<InhibitorObeliskManager>> INHIBITOR_OBELISK_MANAGER = ATTACHMENT_TYPES
            .register("inhibitor_obelisk_manager", () -> AttachmentType.builder(InhibitorObeliskManager::new).build());

    public static final Supplier<AttachmentType<RelocatorObeliskManager>> RELOCATOR_OBELISK_MANAGER = ATTACHMENT_TYPES
            .register("relocator_obelisk_manager", () -> AttachmentType.builder(RelocatorObeliskManager::new).build());

    /**
     * Restore a {@link #REDSTONE_CONTROL} attachment that 1.21.1 saved as a bare string. NeoForge skips that value when it
     * loads attachments, so it is read from the block entity's raw tag instead. Call before checking {@code hasData}.
     */
    @SuppressWarnings("removal")
    public static void migrateLegacyRedstoneControl(BlockEntity blockEntity, CompoundTag tag) {
        readLegacyRedstoneControl(tag).ifPresent(value -> blockEntity.setData(REDSTONE_CONTROL, value));
    }

    public static Optional<RedstoneControl> readLegacyRedstoneControl(CompoundTag tag) {
        if (!(tag.getCompoundOrEmpty(AttachmentHolder.ATTACHMENTS_NBT_KEY).get(EnderIO.rl("redstone_control").toString())
            instanceof StringTag legacyValue)) {
            return Optional.empty();
        }

        return RedstoneControl.CODEC.parse(NbtOps.INSTANCE, legacyValue).result();
    }

    public static void register(Consumer<DeferredRegister<?>> registrar) {
        ATTACHMENT_TYPES.register("fire_crafting_manager", () -> FireCraftingManager.ATTACHMENT_TYPE);

        registrar.accept(ATTACHMENT_TYPES);
    }
}
