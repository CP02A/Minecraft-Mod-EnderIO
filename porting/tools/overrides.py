import re, sys, collections

c = collections.Counter()
ex = {}
want_client = len(sys.argv) > 2
for line in open(sys.argv[1], encoding='utf-8', errors='replace'):
    m = re.match(r'(.+\.java):(\d+): error: method does not override', line)
    if not m:
        continue
    f, l = m.group(1), int(m.group(2))
    rel = f.replace('\\', '/').split('com/enderio/enderio/')[-1]
    if want_client != rel.startswith('client'):
        continue
    src = open(f, encoding='utf-8').read().split('\n')
    for j in range(l - 1, min(l + 6, len(src))):
        mm = re.search(r'(\w+)\s*\(', src[j])
        if mm and not src[j].strip().startswith('@'):
            c[mm.group(1)] += 1
            ex.setdefault(mm.group(1), []).append(rel.split('/')[-1] + ':' + str(l))
            break
for k, v in c.most_common():
    print(v, k, ex[k][:3])
