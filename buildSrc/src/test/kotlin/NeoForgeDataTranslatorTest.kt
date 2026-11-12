import groovy.json.JsonSlurper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class NeoForgeDataTranslatorTest {
    private fun parse(text: String): Any? = JsonSlurper().parseText(text)

    @Test
    fun `tag conditions become fabric tags_populated`() {
        val json = parse(
            """
            {"neoforge:conditions": [
              {"type": "neoforge:not", "value": {"type": "neoforge:tag_empty", "tag": "c:ingots/tin"}},
              {"type": "neoforge:mod_loaded", "modid": "enderio"}
            ], "type": "enderio:sag_milling", "input": "#c:ingots/tin"}
            """
        )

        val expected = parse(
            """
            {"fabric:load_conditions": {"condition": "fabric:and", "values": [
              {"condition": "fabric:not", "value": {"condition": "fabric:not", "value":
                {"condition": "fabric:tags_populated", "registry": "minecraft:item", "values": ["c:ingots/tin"]}}},
              {"condition": "fabric:all_mods_loaded", "values": ["enderio"]}
            ]}, "type": "enderio:sag_milling", "input": "#c:ingots/tin"}
            """
        )
        assertEquals(expected, NeoForgeDataTranslator.translate(json))
    }

    @Test
    fun `a single condition is not wrapped`() {
        val json = parse("""{"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "a"}], "x": 1}""")
        assertEquals(parse("""{"fabric:load_conditions": {"condition": "fabric:all_mods_loaded", "values": ["a"]}, "x": 1}"""),
            NeoForgeDataTranslator.translate(json))
    }

    @Test
    fun `custom ingredient types are kept`() {
        val json = parse("""{"key": {"C": {"neoforge:ingredient_type": "enderio:conduit", "conduit_type": "enderio:item"}}}""")
        assertEquals(json, NeoForgeDataTranslator.translate(json))
    }

    @Test
    fun `unknown neoforge keys fail`() {
        assertThrows<IllegalArgumentException> { NeoForgeDataTranslator.translate(parse("""{"neoforge:other": 1}""")) }
        assertThrows<IllegalArgumentException> {
            NeoForgeDataTranslator.translate(parse("""{"neoforge:conditions": [{"type": "neoforge:true"}]}"""))
        }
        assertThrows<IllegalArgumentException> { NeoForgeDataTranslator.translate(parse("""{"type": "neoforge:add_table"}""")) }
    }

    @Test
    fun `composite block models get the endercore fabric type`() {
        val model = parse("""{"parent": "minecraft:block/block", "loader": "neoforge:composite",
            "children": {"a": {"parent": "enderio:block/a", "transform": {"origin": "center"}}}}""")
        assertEquals(parse("""{"parent": "minecraft:block/block", "fabric:type": "endercore:composite",
            "children": {"a": {"parent": "enderio:block/a", "transform": {"origin": "center"}}}}"""),
            NeoForgeAssetTranslator.translate(model))
    }

    @Test
    fun `fluid container item models use endercore ids`() {
        val model = parse("""{"model": {"type": "neoforge:fluid_container", "fluid": "enderio:fluid_hootch_still",
            "textures": {"base": "minecraft:item/bucket", "fluid": "neoforge:item/mask/bucket_fluid"}}}""")
        assertEquals(parse("""{"model": {"type": "endercore:fluid_container", "fluid": "enderio:fluid_hootch_still",
            "textures": {"base": "minecraft:item/bucket", "fluid": "endercore:item/mask/bucket_fluid"}}}"""),
            NeoForgeAssetTranslator.translate(model))
    }

    @Test
    fun `unknown neoforge asset keys fail`() {
        assertThrows<IllegalArgumentException> { NeoForgeAssetTranslator.translate(parse("""{"loader": "neoforge:obj"}""")) }
        assertThrows<IllegalArgumentException> { NeoForgeAssetTranslator.translate(parse("""{"type": "neoforge:separate_transforms"}""")) }
        assertThrows<IllegalArgumentException> { NeoForgeAssetTranslator.translate(parse("""{"neoforge:data": {}}""")) }
    }
}
