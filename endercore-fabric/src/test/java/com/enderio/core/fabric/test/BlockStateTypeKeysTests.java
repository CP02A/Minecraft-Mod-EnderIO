package com.enderio.core.fabric.test;

import com.enderio.core.platform.fabric.client.BlockStateTypeKeys;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * NeoForge's {@code "type"} key of custom block state models becomes Fabric's {@code "fabric:type"}, for registered
 * types only.
 */
public class BlockStateTypeKeysTests {
    private static final Set<Identifier> TYPES = Set.of(Identifier.fromNamespaceAndPath("enderio", "painted_block"));

    private static JsonElement convert(String json) {
        return BlockStateTypeKeys.toFabric(JsonParser.parseString(json), TYPES);
    }

    @Test
    public void variantsOfRegisteredTypesAreRenamed() {
        // As Ender IO's generated painted fence blockstate.
        JsonObject root = convert("""
            {"variants": {"": {"type": "enderio:painted_block", "reference": "minecraft:oak_fence"}}}
            """).getAsJsonObject();
        JsonObject variant = root.getAsJsonObject("variants").getAsJsonObject("");
        assertEquals("enderio:painted_block", variant.get("fabric:type").getAsString());
        assertFalse(variant.has("type"));
        assertEquals("minecraft:oak_fence", variant.get("reference").getAsString());
    }

    @Test
    public void weightedListsAndMultipartAreCovered() {
        JsonObject root = convert("""
            {"variants": {"facing=north": [{"type": "enderio:painted_block", "weight": 2}]},
             "multipart": [{"apply": {"type": "enderio:painted_block"}}, {"apply": [{"type": "enderio:painted_block"}]}]}
            """).getAsJsonObject();
        assertEquals("enderio:painted_block", root.getAsJsonObject("variants").getAsJsonArray("facing=north")
            .get(0).getAsJsonObject().get("fabric:type").getAsString());
        var parts = root.getAsJsonArray("multipart");
        assertEquals("enderio:painted_block", parts.get(0).getAsJsonObject().getAsJsonObject("apply")
            .get("fabric:type").getAsString());
        assertEquals("enderio:painted_block", parts.get(1).getAsJsonObject().getAsJsonArray("apply").get(0)
            .getAsJsonObject().get("fabric:type").getAsString());
    }

    @Test
    public void otherTypesAndPlainVariantsAreUntouched() {
        String json = """
            {"variants": {"a": {"model": "minecraft:block/stone"},
                          "b": {"type": "othermod:thing"},
                          "c": {"type": "enderio:painted_block", "fabric:type": "fabric:composite"}}}""";
        assertEquals(JsonParser.parseString(json), convert(json));
    }
}
