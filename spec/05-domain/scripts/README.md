# ScriptDevAI index

Compiled creature/GO/instance scripts. Rebuild v1 registry is **filled from this folder** (not empty). EventAI/dbscripts stay in [scripting-plugin-contract.md](../scripting-plugin-contract.md).

`ScriptName` on `creature_template` / `gameobject_template` / `instance_template` → factory in `AddSC_*` (`pNewScript->Name` + `RegisterSelf`). Missing factory: log, fall through (FR-SCR-003).

## Boss page template (required)

Every raid/dungeon file in this folder follows:

| Field | Content |
|-------|---------|
| ScriptName | `boss_*` / `instance_*` string |
| Creature / GO ids | `NPC_*` / `GO_*` from the instance header |
| Map | numeric map id |
| Encounter | `TYPE_*` bits, door GOs, `SetData` IN_PROGRESS / FAIL / DONE |
| Phases | HP% or `AddCombatAction` timer → spell id + target rule |
| Reset / wipe | `JustReachedHome` → FAIL; `Reset()` |
| Loot / lock | loot on DONE; heroic extra bosses if in cpp |

Do not invent phases or spell ids. Formulas/timers from C++.

```mermaid
flowchart TB
  aggro[Aggro SetData IN_PROGRESS]
  tick[ExecuteAction timers]
  wipe[JustReachedHome FAIL]
  dead[JustDied DONE]
  aggro --> tick
  tick --> dead
  tick --> wipe
```

## Instance files (Classic 5-mans)

| File | Map | Instance |
|------|----:|----------|
| [deadmines.md](deadmines.md) | 36 | The Deadmines |
| [shadowfang-keep.md](shadowfang-keep.md) | 33 | Shadowfang Keep |
| [scarlet-monastery.md](scarlet-monastery.md) | 189 | Scarlet Monastery |

## Instance files (TBC raids — slice 31)

| File | Map | Instance |
|------|----:|----------|
| [karazhan.md](karazhan.md) | 532 | Karazhan |
| [gruuls_lair.md](gruuls_lair.md) | 565 | Gruul's Lair |
| [magtheridons_lair.md](magtheridons_lair.md) | 544 | Magtheridon's Lair |
| [serpentshrine.md](serpentshrine.md) | 548 | Serpentshrine Cavern |
| [the_eye.md](the_eye.md) | 550 | The Eye |
| [hyjal.md](hyjal.md) | 534 | Hyjal Summit |
| [black_temple.md](black_temple.md) | 564 | Black Temple |
| [sunwell.md](sunwell.md) | 580 | Sunwell Plateau |
| [zulaman.md](zulaman.md) | 568 | Zul'Aman |

## TBC 5-man + CoT — slice 32

| File | Map | Instance |
|------|----:|----------|
| [hfc_ramparts.md](hfc_ramparts.md) | 543 | Hellfire Ramparts |
| [hfc_bf.md](hfc_bf.md) | 542 | Blood Furnace |
| [hfc_sh.md](hfc_sh.md) | 540 | Shattered Halls |
| [cf_slaves.md](cf_slaves.md) | 547 | Slave Pens |
| [cf_underbog.md](cf_underbog.md) | 546 | Underbog |
| [cf_steam.md](cf_steam.md) | 545 | Steamvault |
| [auch_mt.md](auch_mt.md) | 557 | Mana-Tombs |
| [auch_ac.md](auch_ac.md) | 558 | Auchenai Crypts |
| [auch_seth.md](auch_seth.md) | 556 | Sethekk Halls |
| [auch_sl.md](auch_sl.md) | 555 | Shadow Labyrinth |
| [tk_bot.md](tk_bot.md) | 553 | Botanica |
| [tk_mech.md](tk_mech.md) | 554 | Mechanar |
| [tk_arc.md](tk_arc.md) | 552 | Arcatraz |
| [magisters.md](magisters.md) | 585 | Magisters' Terrace |
| [cot_hillsbrad.md](cot_hillsbrad.md) | 560 | Old Hillsbrad |
| [cot_blackmorass.md](cot_blackmorass.md) | 269 | Black Morass |

## Classic raids + world — slice 33

| File | Map | Instance |
|------|----:|----------|
| [molten_core.md](molten_core.md) | 409 | Molten Core |
| [blackwing_lair.md](blackwing_lair.md) | 469 | Blackwing Lair |
| [aq20.md](aq20.md) | 509 | Ruins of Ahn'Qiraj |
| [aq40.md](aq40.md) | 531 | Temple of Ahn'Qiraj |
| [naxxramas.md](naxxramas.md) | 533 | Naxxramas |
| [zulgurub.md](zulgurub.md) | 309 | Zul'Gurub |
| [onyxia.md](onyxia.md) | 249 | Onyxia |
| [world-remaining.md](world-remaining.md) | — | Continent `world_map_*`, zone `boss_*`, helpers |

Zone/quest/GO helpers on the world page are **name + file + purpose** (ScriptName), not gossip trees.

## How to implement a boss

1. Load ScriptName from tbc-db `creature_template`.
2. Construct the AI from the matching page: register spells, `AddCombatAction` intervals (ms; `u` suffix = exact, two numbers = urand min/max).
3. On aggro `SetData(TYPE_*, IN_PROGRESS)`; doors from the instance `.h` `TYPE_*` / GO ids.
4. `ExecuteAction`: `DoCastSpellIfCan` then `ResetCombatAction` with the listed interval.
5. Death → DONE + loot; evade → FAIL + reset.

Class dummy/script effects: [class-spell-scripts.md](../class-spell-scripts.md).

## Source

`mangos-tbc/src/game/AI/ScriptDevAI/scripts/`, `scriptdev2.sql` ScriptName rows.
