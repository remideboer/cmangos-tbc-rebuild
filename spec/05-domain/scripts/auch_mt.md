# Mana-Tombs

Map **557**. Source folder `scripts/outland/auchindoun/mana_tombs`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `outland/auchindoun/mana_tombs/boss_nexusprince_shaffar.cpp`

SDName: Boss_NexusPrince_Shaffar

ScriptNames: `boss_nexusprince_shaffar`

| Spell token | Id |
|-------------|---:|
| `SPELL_BLINK` | 34605 |
| `SPELL_FROSTBOLT` | 32364 |
| `SPELL_FIREBALL` | 32363 |
| `SPELL_FROSTNOVA` | 32365 |
| `SPELL_ETHEREAL_BEACON` | 32371 |

| Action | Timer / flag |
|--------|----------------|
| `SHAFFAR_ACTION_BEACON` | `16000, 20000` |
| `SHAFFAR_ACTION_FROSTNOVA` | `16000, 25000` |
| `SHAFFAR_ACTION_BLINK` | `45000, 60000` |
| `SHAFFAR_ACTION_PRIMARY_SPELL` | `3000, 5000` |
| `SHAFFAR_ACTION_BEACON` | `15000u` |
| `SHAFFAR_ACTION_FROSTNOVA` | `10000, 25000` |
| `SHAFFAR_ACTION_BLINK` | `20000, 25000` |
| `SHAFFAR_ACTION_PRIMARY_SPELL` | `1200, 2400` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/auchindoun/mana_tombs/boss_pandemonius.cpp`

SDName: Boss_Pandemonius

ScriptNames: `boss_pandemonius`

| Spell token | Id |
|-------------|---:|
| `SPELL_VOID_BLAST` | 32325 |
| `SPELL_VOID_BLAST_H` | 38760 |
| `SPELL_DARK_SHELL` | 32358 |
| `SPELL_DARK_SHELL_H` | 38759 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/auchindoun/mana_tombs/boss_yor.cpp`

SDName: Boss_NexusPrince_Shaffar

ScriptNames: `go_stasis_chamber_mana_tombs`, `npc_ethereum_prisoner_dungeon`, `go_stasis_chamber_shaffar`

| Token | Id |
|-------|---:|
| `NPC_YOR` | 22930 |
| `NPC_STASIS_PRISONER_DUNGEON` | 22927 |
| `NPC_AMBASSADOR_PAXIVI` | 22928 |

| Spell token | Id |
|-------------|---:|
| `SPELL_C_C_D` | 35465 |
| `SPELL_PURPLE_BANISH_STATE` | 32566 |
| `SPELL_STOMP` | 36405 |
| `SPELL_DOUBLE_BREATH` | 38361 |
| `SPELL_BLUE_BANISH_STATE` | 39650 |
| `SPELL_QID_10977` | 39660 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/auchindoun/mana_tombs/mana_tombs.cpp`

SDName: Instance - Sethekk Halls

ScriptNames: `instance_mana_tombs`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/auchindoun/mana_tombs/mana_tombsScripts.cpp`

SDName: mana_tombs

ScriptNames: `npc_shaheen`

| Token | Id |
|-------|---:|
| `NPC_ETHEREAL_SPELLBINDER` | 18312 |
| `NPC_ETHEREAL_THEURGIST` | 18315 |
| `NPC_ETHEREAL_SORCERER` | 18313 |
| `NPC_ETHEREAL_CRYPT_RAIDER` | 18311 |
| `NPC_NEXUS_TERROR` | 19307 |
| `NPC_ENGINEER_SHAEEN` | 19671 |
| `NPC_SHADOW_LORD_XIRAXIS` | 19666 |

| Spell token | Id |
|-------------|---:|
| `SPELL_ETHEREAL_TELEPORT` | 34427 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

