#!/usr/bin/env python3
"""creature_template fields vs. the rebuild's runtime state, on a TBCDB Full_DB dump (offline, read-only).

Lists trigger-like templates (ExtraFlags INVISIBLE, UnitFlags UNINTERACTIBLE / NOT_ATTACKABLE_1 / IMMUNE_TO_PLAYER,
AIName NullAI, a trigger-ish name) and counts spawns whose UnitFlags / DynamicFlags / INVISIBLE the rebuild must
apply. --runtime-flags-zero models the state before the fix (UNIT_FIELD_FLAGS and UNIT_DYNAMIC_FLAGS left 0,
INVISIBLE ignored); without it, the fixed spawn path (fields copied from the template).

usage: creature_template_audit.py <TBCDB_*.sql.gz> [--runtime-flags-zero] [--list N]
"""
import argparse, os, re, sys
from collections import Counter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from creature_display_audit import tables  # noqa: E402

UNINTERACTIBLE, NOT_ATTACKABLE_1, IMMUNE_TO_PLAYER = 0x02000000, 0x80, 0x100
INVISIBLE = 0x80
# UnitFlags bits that only the server sets at runtime (cMaNGOS Creature::UpdateEntry keeps them from the live unit)
RUNTIME_UNIT_BITS = 0x8 | 0x00080000 | 0x00100000 | 0x01000000 | 0x04000000
KNOWN_EXTRA = (0x1 | 0x2 | 0x4 | 0x8 | 0x10 | 0x20 | 0x80 | 0x200 | 0x400 | 0x800 | 0x1000 | 0x2000 | 0x4000
               | 0x8000 | 0x10000 | 0x20000 | 0x80000 | 0x100000 | 0x200000 | 0x800000)
NAME = re.compile(r'trigger|bunny|stalker|credit|invisible|dummy', re.I)

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('dump'); ap.add_argument('--runtime-flags-zero', action='store_true')
    ap.add_argument('--list', type=int, default=30)
    a = ap.parse_args()
    _, t = tables(a.dump, {'creature_template', 'creature'})
    tmpl = {r['Entry']: r for r in t['creature_template']}
    spawns = Counter(r['id'] for r in t['creature'])
    dev, trig = [], []
    for e, r in tmpl.items():
        uf, df, xf = int(r['UnitFlags']), int(r['DynamicFlags']), int(r['ExtraFlags'])
        traits = []
        if xf & INVISIBLE: traits.append('INVISIBLE')
        if uf & UNINTERACTIBLE: traits.append('UNINTERACTIBLE')
        if uf & NOT_ATTACKABLE_1: traits.append('NOT_ATTACKABLE_1')
        if uf & IMMUNE_TO_PLAYER: traits.append('IMMUNE_TO_PLAYER')
        if r['AIName'] in ('NullAI', 'NullCreatureAI'): traits.append('NullAI')
        if NAME.search(r['Name']): traits.append('name')
        if traits: trig.append((e, r['Name'], traits))
        exp = {'UNIT_FIELD_FLAGS': uf & ~RUNTIME_UNIT_BITS, 'UNIT_DYNAMIC_FLAGS': df, 'invisible': bool(xf & INVISIBLE)}
        act = {'UNIT_FIELD_FLAGS': 0, 'UNIT_DYNAMIC_FLAGS': 0, 'invisible': False} if a.runtime_flags_zero else exp
        for k in exp:
            if exp[k] != act[k]:
                dev.append((e, r['Name'], k, exp[k], act[k], spawns.get(e, 0)))
    print('templates:', len(tmpl), 'trigger-like:', len(trig),
          'spawns of trigger-like:', sum(spawns.get(e, 0) for e, _, _ in trig))
    print('trigger traits:', Counter(x for _, _, tr in trig for x in tr).most_common())
    print('deviations:', len(dev), 'templates:', len({d[0] for d in dev}), 'spawns:',
          sum(s for e, s in {(d[0], d[5]) for d in dev}))
    print('deviations by field:', Counter(d[2] for d in dev).most_common())
    for d in sorted(dev, key=lambda d: -d[5])[:a.list]:
        print('  %s %s %s expected=%s actual=%s spawns=%d' % d)
    bad_x = [(e, r['Name'], int(r['ExtraFlags']) & ~KNOWN_EXTRA) for e, r in tmpl.items() if int(r['ExtraFlags']) & ~KNOWN_EXTRA]
    bad_u = [(e, r['Name'], int(r['UnitFlags']) & RUNTIME_UNIT_BITS) for e, r in tmpl.items() if int(r['UnitFlags']) & RUNTIME_UNIT_BITS]
    print('ExtraFlags with unknown bits:', len(bad_x), bad_x[:5])
    print('UnitFlags with runtime-only bits:', len(bad_u), bad_u[:5])

if __name__ == '__main__':
    main()
