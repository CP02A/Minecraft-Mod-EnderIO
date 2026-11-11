"""Summarise javac errors by package. Usage: python errstats.py <errfile> [top]"""
import collections
import re
import sys

path = sys.argv[1]
top = int(sys.argv[2]) if len(sys.argv) > 2 else 60
by_pkg = collections.Counter()
by_file = collections.Counter()
side = collections.Counter()
for line in open(path, encoding='utf-8', errors='replace'):
    m = re.search(r'com[\\/]enderio[\\/](?:enderio|core)[\\/](.+?)[\\/]([^\\/]+)\.java:\d+: error', line)
    if m:
        pkg = m.group(1).replace('\\', '/')
        side['client' if pkg.startswith('client') else 'common'] += 1
        by_pkg[pkg] += 1
        by_file[pkg + '/' + m.group(2)] += 1
print(dict(side), 'files:', len(by_file))
for k, v in by_pkg.most_common(top):
    print('%5d %s' % (v, k))
