"""Second round of datagen codemods (recipe keys, cooking categories, colour collections). Idempotent."""
import os
import re
import sys

ROOT = 'enderio/src/datagen/java/com/enderio/enderio/datagen'
DYES = ['WHITE', 'ORANGE', 'MAGENTA', 'LIGHT_BLUE', 'YELLOW', 'LIME', 'PINK', 'GRAY', 'LIGHT_GRAY', 'CYAN', 'PURPLE',
        'BLUE', 'BROWN', 'GREEN', 'RED', 'BLACK']
DYE_RE = '|'.join(sorted(DYES, key=len, reverse=True))


def find_call_end(s, open_idx):
    depth = 0
    i = open_idx
    while i < len(s):
        c = s[i]
        if c == '(':
            depth += 1
        elif c == ')':
            depth -= 1
            if depth == 0:
                return i
        elif c == '"':
            i += 1
            while s[i] != '"':
                i += 2 if s[i] == '\\' else 1
        i += 1
    raise ValueError('unbalanced')


def split_args(argstr):
    parts, depth, cur, i = [], 0, '', 0
    while i < len(argstr):
        c = argstr[i]
        if c == '"':
            j = i + 1
            while argstr[j] != '"':
                j += 2 if argstr[j] == '\\' else 1
            cur += argstr[i:j + 1]
            i = j + 1
            continue
        if c in '(<[{':
            depth += 1
        elif c in ')>]}':
            depth -= 1
        if c == ',' and depth == 0:
            parts.append(cur)
            cur = ''
        else:
            cur += c
        i += 1
    parts.append(cur)
    return parts


def rewrite_calls(s, needle, fn):
    out, pos = '', 0
    while True:
        j = s.find(needle, pos)
        if j < 0:
            return out + s[pos:]
        open_idx = j + len(needle) - 1
        end = find_call_end(s, open_idx)
        args = split_args(s[open_idx + 1:end])
        new_args = fn(args)
        out += s[pos:j] + needle + ','.join(new_args) + ')'
        pos = end + 1


def wrap_id(arg):
    st = arg.strip()
    if st.startswith('recipeKey(') or st.startswith('ResourceKey.') or not st:
        return arg
    if st.startswith('"'):  # string ids are still accepted by RecipeBuilder.save(output, String)
        return arg
    lead = arg[:len(arg) - len(arg.lstrip())]
    return lead + 'recipeKey(' + st + ')'


def fix_save(args):
    if len(args) == 2:
        args[1] = wrap_id(args[1])
    return args


def fix_accept(args):
    if len(args) == 3:
        args[0] = wrap_id(args[0])
    return args


def fix_cooking(args):
    # (Ingredient, RecipeCategory, result, xp, time) -> (Ingredient, RecipeCategory, CookingBookCategory.MISC, result, xp, time)
    if len(args) == 5:
        res = args[2].strip()
        if res.startswith('new ItemStack('):
            args[2] = ' ItemStackTemplate.fromNonEmptyStack(' + res + ')'
        args.insert(2, ' CookingBookCategory.MISC')
    return args


def add_import(src, fqcn):
    if re.search(r'^import ' + re.escape(fqcn) + ';', src, re.M):
        return src
    m = re.search(r'^import [^\n]+;\n', src, re.M)
    return src[:m.start()] + 'import ' + fqcn + ';\n' + src[m.start():]


def process(path):
    src = open(path, encoding='utf-8').read()
    s = src
    s = re.sub(r'\bShapedRecipeBuilder\s*\.shaped\(', 'shaped(', s)
    s = re.sub(r'\bShapelessRecipeBuilder\s*\.shapeless\(', 'shapeless(', s)
    if 'recipes' in path.replace('\\', '/'):
        s = rewrite_calls(s, '.save(', fix_save)
        s = rewrite_calls(s, 'recipeOutput.accept(', fix_accept)
        s = re.sub(r'SimpleCookingRecipeBuilder\s*\.(smelting|blasting)\(', r'SimpleCookingRecipeBuilder.\1(', s)
        s = rewrite_calls(s, 'SimpleCookingRecipeBuilder.smelting(', fix_cooking)
        s = rewrite_calls(s, 'SimpleCookingRecipeBuilder.blasting(', fix_cooking)
    # colour collections
    s = re.sub(r'\bItems\.(' + DYE_RE + r')_CONCRETE_POWDER\b', r'Items.CONCRETE_POWDER.pick(DyeColor.\1)', s)
    s = re.sub(r'\bItems\.(' + DYE_RE + r')_CONCRETE\b', r'Items.CONCRETE.pick(DyeColor.\1)', s)
    if 'import static net.minecraft.world.item.Items.*;' in s:
        s = re.sub(r'(?<![\w.])(' + DYE_RE + r')_DYE\b', r'DYE.pick(DyeColor.\1)', s)
    s = s.replace('.getKey().location()', '.getKey().identifier()')
    s = s.replace('Items.LIGHTNING_ROD,', 'Items.LIGHTNING_ROD.weathering().unaffected(),')
    for needle, fqcn in [('DyeColor.', 'net.minecraft.world.item.DyeColor'),
                         ('CookingBookCategory.', 'net.minecraft.world.item.crafting.CookingBookCategory'),
                         ('ItemStackTemplate.', 'net.minecraft.world.item.ItemStackTemplate')]:
        if needle in s:
            s = add_import(s, fqcn)
    if s != src:
        open(path, 'w', encoding='utf-8', newline='').write(s)
        print('updated', path)


for root, _, files in os.walk(sys.argv[1] if len(sys.argv) > 1 else ROOT):
    for f in files:
        if f.endswith('.java'):
            process(os.path.join(root, f))
