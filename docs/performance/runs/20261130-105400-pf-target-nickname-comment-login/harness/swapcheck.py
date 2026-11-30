import re, sys
from datetime import datetime

prog, vml = sys.argv[1], sys.argv[2]
ts = lambda s: datetime.strptime(s, '%Y-%m-%d %H:%M:%S')
vm = []
for l in open(vml):
    p = l.split()
    if len(p) == 4:
        vm.append((ts(p[0] + ' ' + p[1]), int(p[2]), int(p[3])))

blocks, cur = [], None
for l in open(prog):
    m = re.match(r'(\S+ \S+) ===== (\S+)', l)
    if m:
        cur = [m.group(2), ts(m.group(1)), None, None]
        blocks.append(cur)
    m = re.match(r'(\S+ \S+) (\S+) measure start', l)
    if m and cur: cur[2] = ts(m.group(1))
    m = re.match(r'(\S+ \S+) (\S+) measure end', l)
    if m and cur: cur[3] = ts(m.group(1))

def at(t, after):
    pts = [v for v in vm if (v[0] >= t if after else v[0] <= t)]
    return (pts[0] if after else pts[-1]) if pts else None

print('block|swapins_block|swapouts_block|swapins_measure|swapouts_measure|verdict')
for name, b, ms, me in blocks:
    if not me:
        print(f'{name}|-|-|-|-|미완료'); continue
    s0, s1, m0 = at(b, False), at(me, True), at(ms, False)
    if not (s0 and s1 and m0):
        print(f'{name}|-|-|-|-|vmstat 구간 없음'); continue
    di, do, mi, mo = s1[1] - s0[1], s1[2] - s0[2], s1[1] - m0[1], s1[2] - m0[2]
    v = '버림(Swapouts)' if do else ('최대값 안 씀(Swapins)' if di else '유효')
    print(f'{name}|{di}|{do}|{mi}|{mo}|{v}')
