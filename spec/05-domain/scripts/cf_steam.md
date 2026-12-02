# Steamvault

Map **545**. Source folder `scripts/outland/coilfang_reservoir/steam_vault`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `outland/coilfang_reservoir/steam_vault/boss_hydromancer_thespia.cpp`

SDName: Boss_Hydromancer_Thespia

ScriptNames: `boss_hydromancer_thespia`

| Spell token | Id |
|-------------|---:|
| `SPELL_LIGHTNING_CLOUD` | 25033 |
| `SPELL_LUNG_BURST` | 31481 |
| `SPELL_ENVELOPING_WINDS` | 31718 |
| `SPELL_SUMMON_ELEMENTALS` | 31476 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/coilfang_reservoir/steam_vault/boss_mekgineer_steamrigger.cpp`

SDName: Boss_Mekgineer_Steamrigger

ScriptNames: `boss_mekgineer_steamrigger`, `mob_steamrigger_mechanic`

| Token | Id |
|-------|---:|
| `NPC_STEAMRIGGER_MECHANIC` | 17951 |

| Spell token | Id |
|-------------|---:|
| `SPELL_SUPER_SHRINK_RAY` | 31485 |
| `SPELL_SAW_BLADE` | 31486 |
| `SPELL_ELECTRIFIED_NET` | 35107 |
| `SPELL_BERSERK` | 26662 |
| `SPELL_INVIS_AND_STEALTH_DET` | 18950 |
| `SPELL_SUMMON_GNOME_1` | 31528 |
| `SPELL_SUMMON_GNOME_2` | 31529 |
| `SPELL_SUMMON_GNOME_3` | 31530 |
| `SPELL_SUMMON_GNOMES` | 31531 |
| `SPELL_DISPEL_MAGIC` | 17201 |
| `SPELL_REPAIR` | 31532 |
| `SPELL_REPAIR_H` | 37936 |

| Action | Timer / flag |
|--------|----------------|
| `MEKGINEER_SUMMON_GNOMES` | `true` |
| `STEAMRIGGER_MECHANIC_REPAIR` | `15000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/coilfang_reservoir/steam_vault/boss_warlord_kalithresh.cpp`

SDName: Boss_Warlord_Kalithres

ScriptNames: `boss_warlord_kalithresh`, `mob_naga_distiller`

| Spell token | Id |
|-------------|---:|
| `SPELL_SPELL_REFLECTION` | 31534 |
| `SPELL_IMPALE` | 39061 |
| `SPELL_WARLORDS_RAGE` | 37081 |
| `SPELL_WARLORDS_RAGE_NAGA` | 31543 |
| `SPELL_HEAD_CRACK` | 16172 |

| Action | Timer / flag |
|--------|----------------|
| `WARLORD_KALITHRESH_ACTION_WARLORDS_RAGE` | `15000, 20000` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/coilfang_reservoir/steam_vault/steam_vault.cpp`

SDName: Instance_Steam_Vault

ScriptNames: `go_main_chambers_access_panel`, `instance_steam_vault`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

