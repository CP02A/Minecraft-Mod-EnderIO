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
    fun `custom ingredients use fabric type`() {
        val json = parse("""{"key": {"C": {"neoforge:ingredient_type": "enderio:conduit", "conduit_type": "enderio:item"}}}""")
        assertEquals(parse("""{"key": {"C": {"fabric:type": "enderio:conduit", "conduit_type": "enderio:item"}}}"""),
            NeoForgeDataTranslator.translate(json))
    }

    @Test
    fun `unknown neoforge keys fail`() {
        assertThrows<IllegalArgumentException> { NeoForgeDataTranslator.translate(parse("""{"neoforge:other": 1}""")) }
        assertThrows<IllegalArgumentException> {
            NeoForgeDataTranslator.translate(parse("""{"neoforge:conditions": [{"type": "neoforge:true"}]}"""))
        }
        assertThrows<IllegalArgumentException> { NeoForgeDataTranslator.translate(parse("""{"type": "neoforge:add_table"}""")) }
    }
}
