package com.enderio.enderio.api.soul;

import com.enderio.core.common.util.EntityNBT;
import com.enderio.core.common.util.LegacyDataFixer;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.bee.Bee;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Represents a stored soul, derived from a {@link LivingEntity}.
 * @param entityTag the entity's NBT tag.
 */
public record Soul(@Nullable EntityType<?> entityType, CompoundTag entityTag) {

    // Keys that should not be compared or saved
    // Note be careful adding new things to this list - it will affect saves.
    private static final List<String> IGNORED_KEYS = List.of(
        Entity.TAG_ID, // We store the entity type separately to the entity data.
        "Air",
        "Brain",
        "DeathTime",
        "FallDistance",
        "FallFlying",
        "HurtByTimestamp",
        "HurtTime",
        "Motion",
        "OnGround",
        "PortalCooldown",
        "Pos",
        "Rotation",
        "SleepingX",
        "SleepingY",
        "SleepingZ",
        Leashable.LEASH_TAG,
        Entity.TAG_UUID
    );

    // Do not compare obviously unreasonable NBT Keys
    private static final List<String> IGNORED_KEYS_DURING_COMPARISON = List.of(
        // TODO: need to check for any other tags that should be ignored.
        // Perhaps make this configurable?
        Bee.TAG_CANNOT_ENTER_HIVE_TICKS,
        Bee.TAG_TICKS_SINCE_POLLINATION,
        Bee.TAG_CROPS_GROWN_SINCE_POLLINATION,
        Bee.TAG_HIVE_POS,
        Entity.TAG_PASSENGERS
    );

    public static final Soul EMPTY = new Soul(Optional.empty(), new CompoundTag());

    private static final Codec<Soul> NEW_CODEC;

    private static final Codec<Soul> OLD_CODEC = RecordCodecBuilder.create(
        instance -> instance.group(
            CompoundTag.CODEC.fieldOf("entityTag").forGetter(Soul::entityTag)
        ).apply(instance, Soul::fromOldFormat));

    // Version of the entity data in the soul. Missing on souls saved before Minecraft 26.x (1.21.1).
    private static final String DATA_VERSION_FIELD = "data_version";

    public static final Codec<Soul> OPTIONAL_CODEC;

    static {
        // Moved to optionalFieldOf with an optional wrapper to ensure that we can load a null entity_type, but throw it as invalid.
        // Otherwise it'll attempt to deserialize null and fail deep inside the codec logic.
        // TODO: 26.1: Change entityType to be an Optional perhaps? Not doing anything further here to avoid breaking API.
        Codec<Soul> newCodec = RecordCodecBuilder.create(
            instance -> instance.group(
                BuiltInRegistries.ENTITY_TYPE.byNameCodec().optionalFieldOf("entity_type").forGetter(soul -> Optional.ofNullable(soul.entityType())),
                CompoundTag.CODEC.fieldOf("entity_tag").forGetter(Soul::entityTag),
                Codec.INT.optionalFieldOf(DATA_VERSION_FIELD).forGetter(soul -> Optional.of(LegacyDataFixer.currentVersion()))
            ).apply(instance, (entityType, entityTag, dataVersion) -> new Soul(entityType,
                upgradeEntityTag(entityType.orElse(null), entityTag, dataVersion.orElse(LegacyDataFixer.MC_1_21_1)))));

        // Only apply validator to the main codec, we'll skip it on the optional codec for now in case
        // TODO: 26.1: simplify this back down.
        NEW_CODEC = newCodec.validate((soul) -> soul.entityType == null ? DataResult.error(() -> "Entity type cannot be null") : DataResult.success(soul));

        OPTIONAL_CODEC = ExtraCodecs
            .optionalEmptyMap(Codec.withAlternative(newCodec, OLD_CODEC))
            .xmap(opt -> opt.filter(s -> !s.isEmpty()).orElse(EMPTY), soul -> soul.isEmpty() ? Optional.empty() : Optional.of(soul));
    }

    public static final Codec<Soul> CODEC = Codec.withAlternative(NEW_CODEC, OLD_CODEC);

    public static final StreamCodec<RegistryFriendlyByteBuf, Soul> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.registry(Registries.ENTITY_TYPE),
        Soul::entityType,
        ByteBufCodecs.COMPOUND_TAG,
        Soul::entityTag,
        Soul::new
    );

    public Soul {
        // Remove tags we don't want
        IGNORED_KEYS.forEach(entityTag::remove);
    }

    private Soul(Optional<EntityType<?>> entityTypeOpt, CompoundTag entityTag) {
        this(entityTypeOpt.orElse(null), entityTag);
    }

    // Legacy data support.
    // TODO: 1.22 - remove this.
    private static Soul fromOldFormat(CompoundTag tag) {
        // The old format keeps the entity id inside the tag, and was only written before Minecraft 26.x.
        var entityType = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse(tag.getStringOr(Entity.TAG_ID, "")));
        return new Soul(entityType, tag.contains(Entity.TAG_ID) ? LegacyDataFixer.fixEntity(tag, LegacyDataFixer.MC_1_21_1) : tag);
    }

    /**
     * Entity data stored in a soul is not seen by vanilla's DataFixer, so upgrade it to the current format here.
     */
    private static CompoundTag upgradeEntityTag(@Nullable EntityType<?> entityType, CompoundTag entityTag, int dataVersion) {
        if (entityType == null || !LegacyDataFixer.isOutdated(dataVersion)) {
            return entityTag;
        }

        CompoundTag withId = entityTag.copy();
        withId.putString(Entity.TAG_ID, EntityType.getKey(entityType).toString());
        return LegacyDataFixer.fixEntity(withId, dataVersion);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, Soul> OPTIONAL_STREAM_CODEC = new StreamCodec<>() {
        @Override
        public Soul decode(RegistryFriendlyByteBuf byteBuf) {
            boolean hasEntity = byteBuf.readBoolean();
            if (!hasEntity) {
                return EMPTY;
            }

            return STREAM_CODEC.decode(byteBuf);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf o, Soul soul) {
            o.writeBoolean(soul.hasEntity());
            if (soul.hasEntity()) {
                STREAM_CODEC.encode(o, soul);
            }
        }
    };

    public static Soul of(LivingEntity entity) {
        return new Soul(entity.getType(), EntityNBT.saveWithoutId(entity));
    }

    public static Soul of(Identifier entityType) {
        return of(BuiltInRegistries.ENTITY_TYPE.getValue(entityType));
    }

    public static Soul of(EntityType<?> entityType) {
        return new Soul(entityType, new CompoundTag());
    }

    public static boolean isSameEntity(Soul soul1, Soul soul2) {
        return Objects.equals(soul1.entityType(), soul2.entityType());
    }

    public static boolean isSameEntity(Soul soul, LivingEntity livingEntity) {
        return isSameEntity(soul, livingEntity.getType());
    }

    public static boolean isSameEntity(Soul soul, EntityType<?> entityType) {
        return Objects.equals(soul.entityType(), entityType);
    }

    public static boolean isSameEntitySameTag(Soul soul1, Soul soul2) {
        if (!isSameEntity(soul1, soul2)) {
            return false;
        }

        return isSameTag(soul1.entityTag(), soul2.entityTag());
    }

    public static boolean isSameEntitySameTag(Soul soul, LivingEntity livingEntity) {
        if (!isSameEntity(soul, livingEntity)) {
            return false;
        }

        var entityTagToCompare = EntityNBT.saveWithoutId(livingEntity);
        return isSameTag(soul.entityTag(), entityTagToCompare);
    }

    private static boolean isSameTag(CompoundTag tag1, CompoundTag tag2) {
        var allKeys = Stream.concat(tag1.keySet().stream(), tag2.keySet().stream()).collect(Collectors.toSet());
        for (var key : allKeys) {
            if (IGNORED_KEYS.contains(key) ||
                IGNORED_KEYS_DURING_COMPARISON.contains(key)) {
                continue;
            }

            if (!Objects.equals(tag1.get(key), tag2.get(key))) {
                return false;
            }
        }

        return true;
    }

    public boolean hasEntity() {
        return entityType != null;
    }

    public boolean isEmpty() {
        return entityType == null;
    }

    /**
     * @throws IllegalStateException if the soul is empty.
     * @return
     */
    public Identifier entityTypeId() {
        if (isEmpty()) {
            throw new IllegalStateException("Cannot get Entity Type ID from empty StoredEntityData");
        }

        return BuiltInRegistries.ENTITY_TYPE.getKey(entityType);
    }

    public CompoundTag getEntityTagWithId() {
        var tag = entityTag.copy();
        tag.putString(Entity.TAG_ID, entityTypeId().toString());
        return tag;
    }

    public Soul copy() {
        if (isEmpty()) {
            return EMPTY;
        }

        return new Soul(entityType(), entityTag.copy());
    }

    public Soul copyOnlyType() {
        if (isEmpty()) {
            return EMPTY;
        }

        return of(entityType());
    }

    private static final Logger LOGGER = LogUtils.getLogger();

    public Tag save(HolderLookup.Provider lookupProvider) {
        if (!this.hasEntity()) {
            throw new IllegalStateException("Cannot encode empty StoredEntityData");
        } else {
            return CODEC.encodeStart(lookupProvider.createSerializationContext(NbtOps.INSTANCE), this).getOrThrow();
        }
    }

    public Tag saveOptional(HolderLookup.Provider lookupProvider) {
        return this.hasEntity() ? save(lookupProvider) : new CompoundTag();
    }

    public static Optional<Soul> parse(HolderLookup.Provider lookupProvider, Tag tag) {
        return CODEC.parse(lookupProvider.createSerializationContext(NbtOps.INSTANCE), tag)
            .resultOrPartial(error -> LOGGER.error("Tried to load invalid StoredEntityData: '{}'", error));
    }

    public static Soul parseOptional(HolderLookup.Provider lookupProvider, CompoundTag tag) {
        return tag.isEmpty() ? EMPTY : parse(lookupProvider, tag).orElse(EMPTY);
    }
}
