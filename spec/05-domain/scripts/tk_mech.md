# The Mechanar

Map **554**. Source folder `scripts/outland/tempest_keep/the_mechanar`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `outland/tempest_keep/the_mechanar/boss_mechano_lord_capacitus.cpp`

SDName: Boss Mechano-Lord Capacitus

ScriptNames: `boss_mechano_lord_capacitus`, `mob_nether_charge`

| Spell token | Id |
|-------------|---:|
| `SPELL_SUMMON_NETHER_CHARGE_NE` | 35153 |
| `SPELL_SUMMON_NETHER_CHARGE_NW` | 35904 |
| `SPELL_SUMMON_NETHER_CHARGE_SE` | 35905 |
| `SPELL_SUMMON_NETHER_CHARGE_SW` | 35906 |
| `SPELL_POLARITY_SHIFT` | 39096 |
| `SPELL_HEAD_CRACK` | 35161 |
| `SPELL_BERSERK` | 26662 |
| `SPELL_REFLECTIVE_MAGIC_SHIELD` | 35158 |
| `SPELL_REFLECTIVE_DAMAGE_SHIELD` | 35159 |
| `SPELL_NETHER_CHARGE_PASSIVE` | 35150 |
| `SPELL_NETHER_CHARGE_PULSE` | 35151 |
| `SPELL_NETHER_CHARGE_TIMER` | 37670 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/tempest_keep/the_mechanar/boss_nethermancer_sepethrea.cpp`

SDName: Boss_Nethermancer_Sepethrea

ScriptNames: `boss_nethermancer_sepethrea`, `npc_raging_flames`

| Token | Id |
|-------|---:|
| `NPC_RAGING_FLAMES` | 20481 |

| Spell token | Id |
|-------------|---:|
| `SPELL_SUMMON_RAGING_FLAMES` | 35275 |
| `SPELL_SUMMON_RAGING_FLAMES_H` | 39084 |
| `SPELL_FROST_ATTACK` | 45196 |
| `SPELL_ARCANE_BLAST` | 35314 |
| `SPELL_DRAGONS_BREATH` | 35250 |
| `SPELL_INVIS_AND_STEALTH_DETECT` | 18950 |
| `SPELL_RAGING_FLAMES` | 35281 |
| `SPELL_INFERNO` | 35268 |
| `SPELL_INFERNO_H` | 39346 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/tempest_keep/the_mechanar/boss_pathaleon_the_calculator.cpp`

SDName: Boss Pathaleon the Calculator

ScriptNames: `boss_pathaleon_the_calculator`, `mob_nether_wraith`

| Spell token | Id |
|-------------|---:|
| `SPELL_MANA_TAP` | 36021 |
| `SPELL_ARCANE_TORRENT` | 36022 |
| `SPELL_DOMINATION` | 35280 |
| `SPELL_ARCANE_EXPLOSION_H` | 15453 |
| `SPELL_ENRAGE` | 36992 |
| `SPELL_SUICIDE` | 35301 |
| `SPELL_DISGRUNTLED_ANGER` | 35289 |
| `SPELL_SUMMON_NETHER_WRAITH_1` | 35285 |
| `SPELL_SUMMON_NETHER_WRAITH_2` | 35286 |
| `SPELL_SUMMON_NETHER_WRAITH_3` | 35287 |
| `SPELL_SUMMON_NETHER_WRAITH_4` | 35288 |
| `SPELL_SUMMON_NETHER_WRAITHS` | 35284 |
| `SPELL_DETONATION` | 35058 |
| `SPELL_ARCANE_BOLT` | 20720 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/tempest_keep/the_mechanar/mechanar.cpp`

SDName: Instance_Mechanar

ScriptNames: `instance_mechanar`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/tempest_keep/the_mechanar/mechanar.h`

Encounter bits: `TYPE_GYRO_KILL`, `TYPE_IRON_HAND`, `TYPE_CAPACITUS`, `TYPE_SEPETHREA`, `TYPE_BRIDGEEVENT`, `TYPE_PATHALEON`

| Token | Id |
|-------|---:|
| `NPC_GYRO_KILL` | 19218 |
| `NPC_IRON_HAND` | 19710 |
| `NPC_LORD_CAPACITUS` | 19219 |
| `NPC_PATHALEON` | 19220 |
| `NPC_ASTROMAGE` | 19168 |
| `NPC_PHYSICIAN` | 20990 |
| `NPC_CENTURION` | 19510 |
| `NPC_ENGINEER` | 20988 |
| `NPC_NETHERBINDER` | 20059 |
| `NPC_FORGE_DESTROYER` | 19735 |
| `GO_MOARG_DOOR_1` | 184632 |
| `GO_MOARG_DOOR_2` | 184322 |
| `GO_NETHERMANCER_DOOR` | 184449 |
| `GO_CACHE_OF_THE_LEGION` | 184465 |
| `GO_CACHE_OF_THE_LEGION_H` | 184849 |

| Spell token | Id |
|-------------|---:|
| `SPELL_ETHEREAL_TELEPORT` | 34427 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

