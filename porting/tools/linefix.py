"""Apply regex replacements only on lines javac reported errors for.

Usage: python linefix.py <errfile> <error-substring> <regex> <replacement> [--context N]
The error substring is matched against the error message and the following source line.
"""
import re
import sys
import collections

errfile, needle, pat, repl = sys.argv[1:5]
ctx = int(sys.argv[sys.argv.index('--context') + 1]) if '--context' in sys.argv else 0
lines = open(errfile, encoding='utf-8', errors='replace').read().split('\n')
targets = collections.defaultdict(set)
for i, line in enumerate(lines):
    m = re.match(r'(.+\.java):(\d+): error: (.*)', line)
    if not m:
        continue
    blob = m.group(3) + '\n' + (lines[i + 1] if i + 1 < len(lines) else '')
    if needle in blob:
        n = int(m.group(2))
        for k in range(n - ctx, n + ctx + 1):
            targets[m.group(1)].add(k)

rx = re.compile(pat)
changed = 0
for f, nums in targets.items():
    src = open(f, encoding='utf-8').read().split('\n')
    for n in nums:
        if 0 < n <= len(src):
            new = rx.sub(repl, src[n - 1])
            if new != src[n - 1]:
                src[n - 1] = new
                changed += 1
    open(f, 'w', encoding='utf-8').write('\n'.join(src))
print('changed', changed, 'lines in', len(targets), 'files')
