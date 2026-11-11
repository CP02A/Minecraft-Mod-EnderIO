"""List datagen errors from porting/dg_err.txt. Usage: python dg_errs.py [exclude-substring]"""
import re
import sys

exclude = sys.argv[1] if len(sys.argv) > 1 else None
lines = open('porting/dg_err.txt', encoding='utf-8', errors='replace').read().splitlines()
for i, line in enumerate(lines):
    m = re.search(r'src.datagen.java.com.enderio.enderio.datagen.(.*\.java):(\d+): error: (.*)', line)
    if not m or (exclude and exclude in m.group(1)):
        continue
    extra = ''
    for j in range(i + 1, min(i + 5, len(lines))):
        if lines[j].strip().startswith(('symbol', 'required', 'found', 'reason', 'location')):
            extra += ' | ' + lines[j].strip()[:90]
    name = re.split(r'[\\/]', m.group(1))[-1]
    print(name, m.group(2), m.group(3)[:110], extra)
