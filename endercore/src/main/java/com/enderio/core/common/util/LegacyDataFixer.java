package com.enderio.core.common.util;

import com.mojang.datafixers.DSL;
import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.Dynamic;
import net.minecraft.SharedConstants;
import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

import java.util.Optional;
import java.util.Set;

/**
 * Runs Ender IO data that vanilla's DataFixer does not reach through vanilla's DataFixer.
 * <p>
 * Vanilla only fixes the parts of a block entity, item or saved data file it knows about. Ender IO's own NBT (machine
 * inventories, conduit bundles, stored souls, data components) is passed through unchanged, so item stacks, entities and
 * block/item ids nested in it stay in the format of the version that wrote them. This class fixes them.
 * <p>
 * Data written by Ender IO on Minecraft 1.21.1 carries no version of its own, so missing versions are read as
 * {@link #MC_1_21_1}. Block entities written from now on carry {@link #DATA_VERSION_KEY}.
 */
public final class LegacyDataFixer {
    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * Data version of Minecraft 1.21.1, the last version Ender IO 7/8 supported before 26.x.
     */
    public static final int MC_1_21_1 = 3955;

    /**
     * Key for the data version stamp in Ender IO block entity NBT.
     */
    public static final String DATA_VERSION_KEY = "enderio:data_version";

    // Keys of an item stack written by ItemStack.CODEC (+ "Slot" from item handlers) in 1.21.1.
    private static final Set<String> ITEM_STACK_KEYS = Set.of("id", "count", "components", "Slot");

    // Never descend into these. Stored souls fix themselves (see Soul codec); "components"/attachments at the root of a
    // block entity tag belong to vanilla/NeoForge.
    private static final Set<String> SKIPPED_KEYS = Set.of("entity_tag", "entityTag");

    private LegacyDataFixer() {
    }

    public static int currentVersion() {
        return SharedConstants.getCurrentVersion().dataVersion().version();
    }

    /**
     * @return the version stamped into the tag, or {@link #MC_1_21_1} if there is none.
     */
    public static int readVersion(CompoundTag tag) {
        return tag.getInt(DATA_VERSION_KEY).orElse(MC_1_21_1);
    }

    public static void stampVersion(CompoundTag tag) {
        tag.putInt(DATA_VERSION_KEY, currentVersion());
    }

    public static boolean isOutdated(int version) {
        return version < currentVersion();
    }

    // region Single values

    public static Tag fixItemStack(Tag stack, int fromVersion) {
        return update(References.ITEM_STACK, stack, fromVersion);
    }

    /**
     * Fix an entity tag. The tag must contain the entity id ({@code "id"}).
     */
    public static CompoundTag fixEntity(CompoundTag entityTagWithId, int fromVersion) {
        return update(References.ENTITY_TREE, entityTagWithId, fromVersion) instanceof CompoundTag fixed ? fixed : entityTagWithId;
    }

    public static String fixBlockName(String blockId, int fromVersion) {
        return update(References.BLOCK_NAME, StringTag.valueOf(blockId), fromVersion).asString().orElse(blockId);
    }

    public static String fixItemName(String itemId, int fromVersion) {
        return update(References.ITEM_NAME, StringTag.valueOf(itemId), fromVersion).asString().orElse(itemId);
    }

    private static Tag update(DSL.TypeReference type, Tag tag, int fromVersion) {
        int current = currentVersion();
        if (fromVersion >= current) {
            return tag;
        }

        try {
            return DataFixers.getDataFixer().update(type, new Dynamic<>(NbtOps.INSTANCE, tag), fromVersion, current).getValue();
        } catch (Exception e) {
            LOGGER.error("Failed to upgrade legacy {} data from version {}: {}", type.typeName(), fromVersion, tag, e);
            return tag;
        }
    }

    // endregion

    // region Nested NBT

    /**
     * Upgrade every item stack nested anywhere in an Ender IO NBT tree (machine inventories, conduit inventories,
     * facades...). Stacks are recognised by their {@code {id, count[, components][, Slot]}} shape.
     * Inside a stack, only Ender IO's own data components are searched further; vanilla's fixer handles the rest.
     *
     * @param skippedRootKeys keys at the top level that must not be touched (e.g. vanilla's block entity keys).
     * @return a fixed copy, or the same tag if nothing is outdated.
     */
    public static CompoundTag fixNestedItemStacks(CompoundTag tag, int fromVersion, Set<String> skippedRootKeys) {
        if (!isOutdated(fromVersion)) {
            return tag;
        }

        CompoundTag copy = tag.copy();
        for (String key : Set.copyOf(copy.keySet())) {
            if (skippedRootKeys.contains(key)) {
                continue;
            }

            Tag child = copy.get(key);
            if (child != null) {
                copy.put(key, fixNested(child, fromVersion));
            }
        }

        return copy;
    }

    private static Tag fixNested(Tag tag, int fromVersion) {
        if (tag instanceof CompoundTag compound) {
            if (isItemStack(compound)) {
                return fixStack(compound, fromVersion);
            }

            CompoundTag result = new CompoundTag();
            for (String key : compound.keySet()) {
                Tag child = compound.get(key);
                result.put(key, SKIPPED_KEYS.contains(key) ? child.copy() : fixNested(child, fromVersion));
            }
            return result;
        }

        if (tag instanceof ListTag list) {
            ListTag result = new ListTag();
            for (Tag child : list) {
                result.add(fixNested(child, fromVersion));
            }
            return result;
        }

        return tag.copy();
    }

    private static boolean isItemStack(CompoundTag tag) {
        return tag.get("id") instanceof StringTag && tag.get("count") instanceof NumericTag
            && ITEM_STACK_KEYS.containsAll(tag.keySet());
    }

    private static Tag fixStack(CompoundTag stack, int fromVersion) {
        CompoundTag input = stack.copy();
        Tag slot = input.get("Slot");
        input.remove("Slot");

        if (!(fixItemStack(input, fromVersion) instanceof CompoundTag fixed)) {
            return stack.copy();
        }

        // Look for stacks inside Ender IO's own components (filters...), which vanilla does not know.
        if (fixed.get("components") instanceof CompoundTag components) {
            for (String key : Set.copyOf(components.keySet())) {
                if (key.startsWith("enderio:")) {
                    components.put(key, fixNested(components.get(key), fromVersion));
                }
            }
        }

        if (slot != null) {
            fixed.put("Slot", slot);
        }

        return fixed;
    }

    // endregion

    // region Codecs

    /**
     * Wrap an item stack codec for use inside Ender IO data components. Components carry no version, so a stack that
     * does not parse is assumed to be 1.21.1 data, upgraded, and parsed again.
     */
    public static Codec<ItemStack> withLegacyFallback(Codec<ItemStack> codec) {
        return new Codec<>() {
            @Override
            public <T> DataResult<Pair<ItemStack, T>> decode(DynamicOps<T> ops, T input) {
                DataResult<Pair<ItemStack, T>> result = codec.decode(ops, input);
                if (result.isSuccess()) {
                    return result;
                }

                Tag legacy = ops.convertTo(NbtOps.INSTANCE, input);
                Tag fixed = fixItemStack(legacy, MC_1_21_1);
                if (fixed.equals(legacy)) {
                    return result;
                }

                DataResult<Pair<ItemStack, T>> retry = codec.decode(ops, NbtOps.INSTANCE.convertTo(ops, fixed));
                return retry.isSuccess() ? retry : result;
            }

            @Override
            public <T> DataResult<T> encode(ItemStack input, DynamicOps<T> ops, T prefix) {
                return codec.encode(input, ops, prefix);
            }

            @Override
            public String toString() {
                return "LegacyFallback[" + codec + "]";
            }
        };
    }

    /**
     * A by-name codec for blocks or items that, for ids that no longer exist, tries the id vanilla renamed it to since
     * 1.21.1 (e.g. {@code minecraft:chain} -> {@code minecraft:iron_chain}).
     */
    public static <E> Codec<E> byNameWithLegacyFallback(Registry<E> registry, boolean isBlock) {
        Codec<E> codec = registry.byNameCodec();
        return new Codec<>() {
            @Override
            public <T> DataResult<Pair<E, T>> decode(DynamicOps<T> ops, T input) {
                DataResult<Pair<E, T>> result = codec.decode(ops, input);
                if (result.isSuccess()) {
                    return result;
                }

                Optional<String> id = ops.getStringValue(input).result();
                if (id.isEmpty()) {
                    return result;
                }

                String renamed = isBlock ? fixBlockName(id.get(), MC_1_21_1) : fixItemName(id.get(), MC_1_21_1);
                if (renamed.equals(id.get())) {
                    return result;
                }

                DataResult<Pair<E, T>> retry = codec.decode(ops, ops.createString(renamed));
                return retry.isSuccess() ? retry : result;
            }

            @Override
            public <T> DataResult<T> encode(E input, DynamicOps<T> ops, T prefix) {
                return codec.encode(input, ops, prefix);
            }

            @Override
            public String toString() {
                return "LegacyFallback[" + codec + "]";
            }
        };
    }

    // endregion
}
