# Black Morass

Map **269**. Source folder `scripts/kalimdor/caverns_of_time/dark_portal`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `kalimdor/caverns_of_time/dark_portal/boss_aeonus.cpp`

SDName: Boss_Aeonus

ScriptNames: `boss_aeonus`

| Spell token | Id |
|-------------|---:|
| `SPELL_THRASH` | 8876 |
| `SPELL_DOUBLE_ATTACK` | 19818 |
| `SPELL_CLEAVE` | 40504 |
| `SPELL_TIME_STOP` | 31422 |
| `SPELL_ENRAGE` | 37605 |
| `SPELL_SAND_BREATH` | 31473 |
| `SPELL_SAND_BREATH_H` | 39049 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `kalimdor/caverns_of_time/dark_portal/boss_chrono_lord_deja.cpp`

SDName: Boss_Chrono_Lord_Deja

ScriptNames: `boss_chrono_lord_deja`

| Spell token | Id |
|-------------|---:|
| `SPELL_ARCANE_BLAST` | 31457 |
| `SPELL_ARCANE_BLAST_H` | 38538 |
| `SPELL_ARCANE_DISCHARGE` | 31472 |
| `SPELL_ARCANE_DISCHARGE_H` | 38539 |
| `SPELL_TIME_LAPSE` | 31467 |
| `SPELL_ATTRACTION` | 38540 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `kalimdor/caverns_of_time/dark_portal/boss_temporus.cpp`

SDName: Boss_Temporus

ScriptNames: `boss_temporus`

| Spell token | Id |
|-------------|---:|
| `SPELL_HASTEN` | 31458 |
| `SPELL_MORTAL_WOUND` | 31464 |
| `SPELL_WING_BUFFET` | 31475 |
| `SPELL_WING_BUFFET_H` | 38593 |
| `SPELL_REFLECTION` | 38592 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `kalimdor/caverns_of_time/dark_portal/dark_portal.cpp`

SDName: Instance_Dark_Portal

ScriptNames: `instance_dark_portal`, `at_dark_portal`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `kalimdor/caverns_of_time/dark_portal/dark_portalScripts.cpp`

SDName: Dark_Portal

ScriptNames: `npc_medivh_black_morass`, `npc_time_rift`

| Spell token | Id |
|-------------|---:|
| `SPELL_CORRUPT` | 31326 |
| `SPELL_RIFT_PERIODIC` | 31320 |
| `SPELL_INFINITE_WHELP` | 37606 |
| `SPELL_INFINITE_ASSASSIN` | 31318 |
| `SPELL_INFINITE_ASSASSIN_2` | 36229 |
| `SPELL_INFINITE_CHRONOMANCER` | 31421 |
| `SPELL_INFINITE_CHRONOMANCER_2` | 36231 |
| `SPELL_INFINITE_EXECUTIONER` | 33363 |
| `SPELL_INFINITE_EXECUTIONER_2` | 36232 |
| `SPELL_INFINITE_VANQUISHER` | 33364 |
| `SPELL_INFINITE_VANQUISHER_2` | 36233 |
| `SPELL_RIFT_LORD` | 31321 |
| `SPELL_RIFT_LORD_2` | 36234 |
| `SPELL_RIFT_KEEPER` | 36235 |
| `SPELL_RIFT_KEEPER_2` | 36236 |
| `SPELL_CHRONO_LORD_DEJA` | 31391 |
| `SPELL_INFINITE_CHRONO_LORD` | 37177 |
| `SPELL_TEMPORUS` | 31392 |
| `SPELL_INFINITE_TIMEREAVER` | 37178 |
| `SPELL_RIFT_END_BOSS` | 31393 |
| `SPELL_QUIET_SUICIDE_UNUSED` | 3617 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `kalimdor/caverns_of_time/dark_portal/dark_portal.h`

Encounter bits: `TYPE_MEDIVH`, `TYPE_SHIELD`, `TYPE_TIME_RIFT`, `TYPE_CHRONO_LORD`, `TYPE_TEMPORUS`, `TYPE_AEONUS`

| Token | Id |
|-------|---:|
| `NPC_TIME_RIFT` | 17838 |
| `NPC_MEDIVH` | 15608 |
| `NPC_CHRONO_LORD_DEJA` | 17879 |
| `NPC_TEMPORUS` | 17880 |
| `NPC_AEONUS` | 17881 |
| `NPC_CHRONO_LORD` | 21697 |
| `NPC_TIMEREAVER` | 21698 |
| `NPC_RIFT_KEEPER` | 21104 |
| `NPC_RIFT_KEEPER_2` | 21148 |
| `NPC_RIFT_LORD` | 17839 |
| `NPC_RIFT_LORD_2` | 21140 |
| `NPC_ASSASSIN` | 17835 |
| `NPC_ASSASSIN_2` | 21137 |
| `NPC_WHELP` | 21818 |
| `NPC_CHRONOMANCER` | 17892 |
| `NPC_CHRONOMANCER_2` | 21136 |
| `NPC_EXECUTIONER` | 18994 |
| `NPC_EXECUTIONER_2` | 21138 |
| `NPC_VANQUISHER` | 18995 |
| `NPC_VANQUISHER_2` | 21139 |
| `NPC_COUNCIL_ENFORCER` | 17023 |
| `NPC_TIME_KEEPER` | 17918 |
| `NPC_SAAT` | 20201 |
| `NPC_DARK_PORTAL_DUMMY` | 18625 |
| `NPC_DARK_PORTAL_BEAM` | 18555 |

| Spell token | Id |
|-------------|---:|
| `SPELL_RIFT_CHANNEL` | 31387 |
| `SPELL_BANISH_HELPER` | 31550 |
| `SPELL_CORRUPT_AEONUS` | 37853 |
| `SPELL_ARCANE_EXPLOSION` | 32614 |
| `SPELL_PORTAL_CRYSTAL` | 32564 |
| `SPELL_BANISH_GREEN` | 32567 |
| `SPELL_CRYSTAL_SHATTER` | 32589 |
| `SPELL_PORTAL_BEAM` | 32579 |
| `SPELL_TELEPORT` | 7791 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

