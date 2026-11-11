"""Inline JEI/Jade lang keys in EIOLanguageProvider while those integrations are excluded. One-shot."""
f = 'enderio/src/datagen/java/com/enderio/enderio/datagen/client/EIOLanguageProvider.java'
s = open(f, encoding='utf-8').read()
keys = {
    'FIRE_CRAFTING_TITLE': 'fire_crafting/title', 'FIRE_CRAFTING_VALID_BLOCKS': 'fire_crafting/valid_blocks',
    'FIRE_CRAFTING_VALID_DIMENSIONS': 'fire_crafting/valid_dimensions', 'FIRE_CRAFTING_CHANCE': 'fire_crafting/chance',
    'FIRE_CRAFTING_DROPS': 'fire_crafting/drops', 'ALLOY_SMELTING_TITLE': 'alloy_smelting/title',
    'ENCHANTER_TITLE': 'enchanter/title', 'SAG_MILL_TITLE': 'sag_mill/title', 'SLICING_TITLE': 'slicing/title',
    'SOUL_BINDING_TITLE': 'soul_binding/title', 'TANK_TITLE': 'tank/title', 'SOUL_ENGINE_TITLE': 'soul_engine/title',
    'VAT_TITLE': 'vat/title', 'WEATHER_CHANGE_TITLE': 'weather_change/title',
}
for k, v in keys.items():
    s = s.replace('JEILang.' + k + ',', 'jeiKey("' + v + '"),')
s = s.replace('import com.enderio.enderio.compat.jade.EIOJadePlugin;\n', '')
s = s.replace('import com.enderio.enderio.compat.jei.JEILang;\n', '')
s = s.replace('EIOJadePlugin.SOUL_BOUND_COMPONENT.toLanguageKey()', 'EnderIO.rl("soul_bound").toLanguageKey()')
s = s.replace('''    private void addJeiLang() {''', '''    // TODO(26.3): The JEI and Jade integrations are excluded from compilation, so their lang keys are spelled out here
    //  (same keys as JEILang / EIOJadePlugin). Switch back to the constants once the integrations compile again.
    private static String jeiKey(String path) {
        return Util.makeDescriptionId("jei", EnderIO.rl(path));
    }

    private void addJeiLang() {''')
open(f, 'w', encoding='utf-8', newline='').write(s)
