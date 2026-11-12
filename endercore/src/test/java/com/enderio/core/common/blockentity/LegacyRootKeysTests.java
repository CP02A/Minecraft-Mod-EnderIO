package com.enderio.core.common.blockentity;

import com.enderio.core.common.util.LegacyDataFixer;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * The nested item stack fixer run on 1.21.1 block entity data leaves the loaders' attachment trees alone: they belong
 * to other mods and are upgraded (or not) by them.
 */
@ExtendWith(EphemeralTestServerProvider.class)
public class LegacyRootKeysTests {

    @Test
    public void loaderAttachmentsAreNotRewritten(MinecraftServer server) throws CommandSyntaxException {
        CompoundTag legacy = TagParser.parseCompoundFully("""
            {
                id: "enderio:alloy_smelter",
                Items: [{Slot: 0, id: "minecraft:chain", count: 1}],
                "neoforge:attachments": {"othermod:data": {id: "minecraft:chain", count: 1}},
                "fabric:attachments": {"othermod:data": {id: "minecraft:chain", count: 1}}
            }""");

        CompoundTag fixed = LegacyDataFixer.fixNestedItemStacks(legacy, LegacyDataFixer.MC_1_21_1,
            EnderBlockEntity.VANILLA_ROOT_KEYS);

        Assertions.assertEquals("minecraft:iron_chain",
            fixed.getListOrEmpty("Items").getCompoundOrEmpty(0).getStringOr("id", ""), "Ender IO's own stacks are fixed");
        for (String key : new String[] { "neoforge:attachments", "fabric:attachments" }) {
            Assertions.assertEquals("minecraft:chain",
                fixed.getCompoundOrEmpty(key).getCompoundOrEmpty("othermod:data").getStringOr("id", ""), key + " untouched");
        }
    }
}
