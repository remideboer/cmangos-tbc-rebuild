# Content vs schema

Two git repos, one MySQL world database.

| Layer | Repo | What it is |
|-------|------|------------|
| Schema (CREATE TABLE) | `mangos-tbc/sql/base/mangos.sql` | Column definitions |
| Schema migrations | `mangos-tbc/sql/updates/mangos/` | ALTER TABLE over time |
| World **rows** | `tbc-db/Full_DB/*.sql.gz` + `Updates/` | Creatures, quests, loot, spawns |
| Instance spawn overlays | `tbc-db/Updates/Instances/` | Applied last; preserved across dumps |
| EventAI rows | `tbc-db/ACID/acid_tbc.sql` | `creature_ai_scripts` |
| ScriptName bindings | `mangos-tbc/sql/scriptdev2/` | `scripted_*`, creature ScriptName |
| DBC subset in SQL | `mangos-tbc/sql/base/dbc/` | Server-side Spell/Faction/encounters |
| Locales | `tbc-db/locales/` | Optional |
| Custom overrides | `tbc-db/utilities/cmangos_custom.sql` | Behavior fixes |

Character, login, and logs **data** start empty (plus sample accounts in `realmd.sql`).

## Install order (from `tbc-db/InstallFullDB.sh`)

1. `Full_DB/TBCDB_*.sql`
2. Numbered `tbc-db/Updates/*.sql`
3. `Updates/Instances/*.sql`
4. `mangos-tbc/sql/updates/mangos/*`
5. Optional AH bot SQL
6. `sql/base/dbc/original_data` + `cmangos_fixes`
7. `sql/scriptdev2/*.sql`
8. `ACID/acid_tbc.sql`
9. `utilities/cmangos_custom.sql`
10. locales / dev updates if enabled

A rebuild **must load this same world DB**. Do not generate creatures from DBC; DBC has no spawn table.

## Two DBC sources

| Source | Use |
|--------|-----|
| `DataDir/dbc/*.dbc` | Runtime: spells, maps, races, items display, … |
| SQL `spell_template` / `faction_store` / … | Extra server columns and CMaNGOS fixes |

Spell **effects** come primarily from DBC `Spell.dbc` loaded in `DBCStores`. SQL `spell_*` tables override chaining, proc, scripts, bonuses.

## Rebuild rule

- Schema = mangos-tbc SQL (keep compatible).
- Content = tbc-db (do not reverse-engineer every row into markdown).
- Code reads templates into memory at startup (`ObjectMgr`), then only SQL-writes character/login/logs (plus respawn times in character DB).
