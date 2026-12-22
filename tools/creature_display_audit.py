#!/usr/bin/env python3
"""Creature display audit on a TBCDB Full_DB dump (offline, read-only).

For every creature_template entry: the display set the rebuild picks from (DisplayId1-4 with a
probability > 0; all non-zero DisplayId when the row has no probabilities). Checks each ID against
CreatureDisplayInfo.dbc (optional --dbc) and creature_model_info. Also counts creature spawns with
id = 0, which get their entry from creature_spawn_entry or spawn_group_entry.

usage: creature_display_audit.py <TBCDB_*.sql.gz> [--dbc CreatureDisplayInfo.dbc] [--list N]
"""
import argparse, gzip, re, struct, sys
from collections import defaultdict

def tables(path, wanted):
    cols, rows, cur = {}, defaultdict(list), None
    tok = re.compile(r"\s*(NULL|'(?:[^'\\]|\\.)*'|[-0-9.eE+]+)\s*")
    with gzip.open(path, 'rt', errors='replace') as f:
        for line in f:
            m = re.match(r"CREATE TABLE `(\w+)`", line)
            if m:
                cur = m.group(1) if m.group(1) in wanted else None
                if cur: cols[cur] = []
                continue
            if cur and cur not in rows and re.match(r"\s+`(\w+)`", line):
                cols[cur].append(re.match(r"\s+`(\w+)`", line).group(1)); continue
            m = re.match(r"INSERT INTO `(\w+)` VALUES ", line)
            if not m or m.group(1) not in wanted: continue
            t, pos, txt = m.group(1), m.end(), line
            while True:
                i = txt.find('(', pos)
                if i < 0: break
                pos, vals = i + 1, []
                while True:
                    mm = tok.match(txt, pos)
                    if not mm: break
                    vals.append(mm.group(1).strip("'")); pos = mm.end()
                    if txt[pos] == ',': pos += 1; continue
                    pos += 1; break
                rows[t].append(dict(zip(cols[t], vals)))
    return cols, rows

def dbc_ids(path):
    with open(path, 'rb') as f:
        data = f.read()
    magic, n, nf, rs, _ = struct.unpack_from('<4s4I', data)
    if magic != b'WDBC': sys.exit('not a WDBC file: ' + path)
    return {struct.unpack_from('<I', data, 20 + i * rs)[0] for i in range(n)}

def display_set(r):
    ids = [int(r.get('DisplayId%d' % i) or r.get('ModelId%d' % i) or 0) for i in range(1, 5)]
    if 'DisplayIdProbability1' in r:
        ps = [int(r['DisplayIdProbability%d' % i]) for i in range(1, 5)]
        if sum(p for d, p in zip(ids, ps) if d) > 0:
            return [d for d, p in zip(ids, ps) if d and p > 0], ids, ps
    return [d for d in ids if d], ids, None

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('dump'); ap.add_argument('--dbc'); ap.add_argument('--list', type=int, default=40)
    a = ap.parse_args()
    _, t = tables(a.dump, {'creature_template', 'creature_model_info', 'creature',
                           'creature_spawn_entry', 'spawn_group', 'spawn_group_spawn', 'spawn_group_entry',
                           'gameobject', 'gameobject_template', 'gameobject_spawn_entry'})
    models = {int(r['modelid']): r for r in t['creature_model_info']}
    dbc = dbc_ids(a.dbc) if a.dbc else None
    bad = []
    for r in t['creature_template']:
        picks, ids, ps = display_set(r)
        chosen = set(picks)
        for d in picks:
            other = int(models.get(d, {}).get('modelid_other_gender', 0) or 0)
            if other: chosen.add(other)
        invalid = [d for d in chosen if (dbc is not None and d not in dbc)]
        if not picks or invalid:
            bad.append((r['Entry'], r['Name'], picks, invalid, ids, ps))
    no_info = sum(1 for r in t['creature_template'] if any(d not in models for d in display_set(r)[0]))
    print('creature_template rows:', len(t['creature_template']))
    print('entries without a valid display:', len(bad), '(DBC check %s)' % ('on' if dbc else 'off: pass --dbc'))
    print('entries with a display missing from creature_model_info:', no_info)
    for e, n, picks, inv, ids, ps in bad[:a.list]:
        print('  %s %s picks=%s invalid=%s raw=%s prob=%s' % (e, n, picks, inv, ids, ps))
    templ = {r['Entry'] for r in t['creature_template']}
    spawn_entry = defaultdict(list)
    for r in t['creature_spawn_entry']: spawn_entry[r['guid']].append(r['entry'])
    group_type = {r['Id']: r['Type'] for r in t['spawn_group']}
    group_of = {r['Guid']: r['Id'] for r in t['spawn_group_spawn'] if group_type.get(r['Id']) == '0'}
    go_group_of = {r['Guid']: r['Id'] for r in t['spawn_group_spawn'] if group_type.get(r['Id']) == '1'}
    group_entries = defaultdict(list)
    for r in t['spawn_group_entry']: group_entries[r['Id']].append(r['Entry'])
    zero = [r for r in t['creature'] if r['id'] == '0']
    unresolved = [r for r in zero if r['guid'] not in spawn_entry and not group_entries.get(group_of.get(r['guid']))]
    missing = [r for r in t['creature'] if r['id'] != '0' and r['id'] not in templ]
    print('creature spawns:', len(t['creature']), 'id=0:', len(zero),
          'via creature_spawn_entry:', sum(1 for r in zero if r['guid'] in spawn_entry),
          'via spawn_group_entry only:', len(zero) - len(unresolved) - sum(1 for r in zero if r['guid'] in spawn_entry),
          'unresolved:', len(unresolved))
    print('spawns with an id missing from creature_template:', len(missing))
    gtempl = {r['entry'] for r in t['gameobject_template']}
    go_entry = defaultdict(list)
    for r in t['gameobject_spawn_entry']: go_entry[r['guid']].append(r['entry'])
    gzero = [r for r in t['gameobject'] if r['id'] == '0']
    via = sum(1 for r in gzero if any(e in gtempl for e in go_entry.get(r['guid'], [])))
    via_group = sum(1 for r in gzero if not any(e in gtempl for e in go_entry.get(r['guid'], []))
                    and any(e in gtempl for e in group_entries.get(go_group_of.get(r['guid']), [])))
    gmissing = [r for r in t['gameobject'] if r['id'] != '0' and r['id'] not in gtempl]
    print('gameobject spawns:', len(t['gameobject']), 'id=0:', len(gzero), 'via gameobject_spawn_entry:', via,
          'via spawn_group_entry only:', via_group, 'unresolved:', len(gzero) - via - via_group)
    print('gameobject spawns with an id missing from gameobject_template:', len(gmissing))

if __name__ == '__main__':
    main()
