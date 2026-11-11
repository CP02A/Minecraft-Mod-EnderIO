"""One-shot codemods for porting the enderio datagen source set to 26.3.
Usage: python porting/tools/dg_codemod.py <file-or-dir>...
Idempotent: safe to run again."""
import os
import re
import sys

DYES = ['WHITE', 'ORANGE', 'MAGENTA', 'LIGHT_BLUE', 'YELLOW', 'LIME', 'PINK', 'GRAY', 'LIGHT_GRAY', 'CYAN', 'PURPLE',
        'BLUE', 'BROWN', 'GREEN', 'RED', 'BLACK']

SUBS = [
    # SubRecipeProvider signature
    (r'public void buildRecipes\(RecipeOutput (\w+), HolderLookup\.Provider registries\)',
     r'protected void buildRecipes(RecipeOutput \1)'),
    (r'protected void buildRecipes\(RecipeOutput (\w+), HolderLookup\.Provider registries\)',
     r'protected void buildRecipes(RecipeOutput \1)'),
    # builders need the item lookup -> SubRecipeProvider shortcuts
    (r'\bShapedRecipeBuilder\.shaped\(', 'shaped('),
    (r'\bShapelessRecipeBuilder\.shapeless\(', 'shapeless('),
    (r'\bSizedIngredient\.of\(', 'sized('),
    (r'\bSizedFluidIngredient\.of\(', 'sizedFluid('),
    # vanilla constant moves
    (r'\bItems\.(' + '|'.join(DYES) + r')_DYE\b', r'Items.DYE.pick(DyeColor.\1)'),
    (r'\bTags\.Items\.SLIMEBALLS\b', 'Tags.Items.SLIME_BALLS'),
    (r'\bEntityType\.([A-Z][A-Z0-9_]+)\b', r'EntityTypes.\1'),
    (r'\bnet\.minecraft\.Util\b', 'net.minecraft.util.Util'),
]

IMPORTS = {
    'DyeColor.': 'net.minecraft.world.item.DyeColor',
    'EntityTypes.': 'net.minecraft.world.entity.EntityTypes',
}


def add_import(src, fqcn):
    if re.search(r'^import ' + re.escape(fqcn) + ';', src, re.M):
        return src
    m = re.search(r'^import [^\n]+;\n', src, re.M)
    if not m:
        m = re.search(r'^package [^\n]+;\n', src, re.M)
        return src[:m.end()] + '\nimport ' + fqcn + ';\n' + src[m.end():]
    return src[:m.start()] + 'import ' + fqcn + ';\n' + src[m.start():]


def process(path):
    src = open(path, encoding='utf-8').read()
    out = src
    for pat, rep in SUBS:
        out = re.sub(pat, rep, out)
    for needle, fqcn in IMPORTS.items():
        if needle in out and needle not in src.replace(fqcn, ''):
            out = add_import(out, fqcn)
        elif needle in out:
            out = add_import(out, fqcn)
    if out != src:
        open(path, 'w', encoding='utf-8', newline='').write(out)
        print('updated', path)


for arg in sys.argv[1:]:
    if os.path.isdir(arg):
        for root, _, files in os.walk(arg):
            for f in files:
                if f.endswith('.java'):
                    process(os.path.join(root, f))
    else:
        process(arg)
