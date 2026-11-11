package com.enderio.core.util;

import com.enderio.core.common.util.LegacyDataFixer;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Set;

/**
 * Upgrading Ender IO data written on Minecraft 1.21.1 (see the world migration game tests for block entities).
 */
@ExtendWith(EphemeralTestServerProvider.class)
public class LegacyDataFixerTests {

    // Shape of a machine block entity tag written by Ender IO on 1.21.1.
    private static final String LEGACY_MACHINE = """
        {
            id: "enderio:alloy_smelter",
            Items: {
                Size: 3,
                Items: [
                    {Slot: 0, id: "minecraft:chain", count: 3},
                    {Slot: 1, id: "minecraft:enchanted_book", count: 1, components: {"minecraft:stored_enchantments": {levels: {"minecraft:sharpness": 3}}}},
                    {Slot: 2, id: "minecraft:iron_ingot", count: 7, components: {"minecraft:custom_name": '{"text":"Legacy Ingot"}'}}
                ]
            },
            Nested: {Deeper: [{id: "minecraft:stone", count: 2, components: {"enderio:item_filter": {items: [{index: 0, value: {id: "minecraft:chain", count: 1}}]}}}]}
        }""";

    @Test
    public void nestedStacksAreUpgraded(MinecraftServer server) throws CommandSyntaxException {
        var ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        CompoundTag legacy = TagParser.parseCompoundFully(LEGACY_MACHINE);

        CompoundTag fixed = LegacyDataFixer.fixNestedItemStacks(legacy, LegacyDataFixer.MC_1_21_1, Set.of("id"));
        var items = fixed.getCompoundOrEmpty("Items").getListOrEmpty("Items");

        CompoundTag chainTag = items.getCompoundOrEmpty(0);
        Assertions.assertEquals(0, chainTag.getIntOr("Slot", -1), "slot is kept");
        ItemStack chain = ItemStack.CODEC.parse(ops, chainTag).getOrThrow();
        Assertions.assertEquals(Items.IRON_CHAIN, chain.getItem());
        Assertions.assertEquals(3, chain.getCount());

        ItemStack book = ItemStack.CODEC.parse(ops, items.getCompoundOrEmpty(1)).getOrThrow();
        var sharpness = server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
        Assertions.assertEquals(3, book.getOrDefault(DataComponents.STORED_ENCHANTMENTS, null).getLevel(sharpness));

        ItemStack ingot = ItemStack.CODEC.parse(ops, items.getCompoundOrEmpty(2)).getOrThrow();
        Assertions.assertEquals("Legacy Ingot", ingot.getHoverName().getString());

        // Stacks inside Ender IO components inside stacks are found too.
        CompoundTag nestedStack = fixed.getCompoundOrEmpty("Nested").getListOrEmpty("Deeper").getCompoundOrEmpty(0);
        CompoundTag inFilter = nestedStack.getCompoundOrEmpty("components").getCompoundOrEmpty("enderio:item_filter")
            .getListOrEmpty("items").getCompoundOrEmpty(0).getCompoundOrEmpty("value");
        Assertions.assertEquals("minecraft:iron_chain", inFilter.getStringOr("id", ""));

        // The input is not modified, and the skipped key is untouched.
        Assertions.assertEquals("minecraft:chain", legacy.getCompoundOrEmpty("Items").getListOrEmpty("Items").getCompoundOrEmpty(0).getStringOr("id", ""));
        Assertions.assertEquals("enderio:alloy_smelter", fixed.getStringOr("id", ""));
    }

    @Test
    public void currentDataIsNotTouched(MinecraftServer server) throws CommandSyntaxException {
        CompoundTag legacy = TagParser.parseCompoundFully(LEGACY_MACHINE);
        Assertions.assertSame(legacy, LegacyDataFixer.fixNestedItemStacks(legacy, LegacyDataFixer.currentVersion(), Set.of()));

        CompoundTag stamped = new CompoundTag();
        Assertions.assertEquals(LegacyDataFixer.MC_1_21_1, LegacyDataFixer.readVersion(stamped));
        LegacyDataFixer.stampVersion(stamped);
        Assertions.assertEquals(LegacyDataFixer.currentVersion(), LegacyDataFixer.readVersion(stamped));
    }

    @Test
    public void renamedIdsResolve(MinecraftServer server) {
        Assertions.assertEquals("minecraft:iron_chain", LegacyDataFixer.fixBlockName("minecraft:chain", LegacyDataFixer.MC_1_21_1));
        Assertions.assertEquals("minecraft:iron_chain", LegacyDataFixer.fixItemName("minecraft:chain", LegacyDataFixer.MC_1_21_1));
        Assertions.assertEquals("minecraft:stone", LegacyDataFixer.fixBlockName("minecraft:stone", LegacyDataFixer.MC_1_21_1));

        var blockCodec = LegacyDataFixer.byNameWithLegacyFallback(BuiltInRegistries.BLOCK, true);
        Assertions.assertEquals(Blocks.IRON_CHAIN, blockCodec.parse(NbtOps.INSTANCE, StringTag.valueOf("minecraft:chain")).getOrThrow());
        Assertions.assertEquals(Blocks.STONE, blockCodec.parse(NbtOps.INSTANCE, StringTag.valueOf("minecraft:stone")).getOrThrow());
        Assertions.assertTrue(blockCodec.parse(NbtOps.INSTANCE, StringTag.valueOf("minecraft:not_a_block")).isError());

        var itemCodec = LegacyDataFixer.byNameWithLegacyFallback(BuiltInRegistries.ITEM, false);
        Assertions.assertEquals(Items.IRON_CHAIN, itemCodec.parse(NbtOps.INSTANCE, StringTag.valueOf("minecraft:chain")).getOrThrow());
    }

    @Test
    public void stackCodecFallsBackToLegacy(MinecraftServer server) throws CommandSyntaxException {
        var ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        var codec = LegacyDataFixer.withLegacyFallback(ItemStack.OPTIONAL_CODEC);

        CompoundTag legacyBook = TagParser.parseCompoundFully(
            "{id: \"minecraft:enchanted_book\", count: 1, components: {\"minecraft:stored_enchantments\": {levels: {\"minecraft:sharpness\": 3}}}}");
        Assertions.assertTrue(ItemStack.OPTIONAL_CODEC.parse(ops, legacyBook).isError(), "1.21.1 format no longer parses as is");

        var book = codec.parse(ops, legacyBook).getOrThrow();
        Assertions.assertEquals(1, book.getOrDefault(DataComponents.STORED_ENCHANTMENTS, null).size());

        Assertions.assertTrue(codec.parse(ops, new CompoundTag()).getOrThrow().isEmpty(), "empty stacks still parse");
    }

    @Test
    public void entitiesAreUpgraded(MinecraftServer server) throws CommandSyntaxException {
        var ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        CompoundTag wolf = TagParser.parseCompoundFully("{id: \"minecraft:wolf\", CustomName: '{\"text\":\"Rex\"}', Health: 8.0f}");

        CompoundTag fixed = LegacyDataFixer.fixEntity(wolf, LegacyDataFixer.MC_1_21_1);
        var name = ComponentSerialization.CODEC.parse(ops, fixed.get("CustomName")).getOrThrow();
        Assertions.assertEquals("Rex", name.getString());
        Assertions.assertEquals(8.0f, fixed.getFloatOr("Health", 0));
    }
}
