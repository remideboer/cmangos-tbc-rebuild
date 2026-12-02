# Shattered Halls

Map **540**. Source folder `scripts/outland/hellfire_citadel/shattered_halls`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `outland/hellfire_citadel/shattered_halls/boss_nethekurse.cpp`

SDName: Boss_Grand_Warlock_Nethekurse

ScriptNames: `boss_grand_warlock_nethekurse`, `mob_fel_orc_convert`, `at_shh_netherkurse`, `go_netherkurse_door`

| Token | Id |
|-------|---:|
| `NPC_FEL_ORC_CONVERT` | 17083 |

| Spell token | Id |
|-------------|---:|
| `SPELL_DEATH_COIL` | 30500 |
| `SPELL_DEATH_COIL_2` | 30741 |
| `SPELL_DARK_SPIN` | 30502 |
| `SPELL_TARGET_FISSURES` | 30745 |
| `SPELL_SHADOW_FISSURE` | 30496 |
| `SPELL_SHADOW_FISSURE_2` | 30744 |
| `SPELL_SHADOW_CLEAVE` | 30495 |
| `SPELL_SHADOW_SLAM_H` | 35953 |
| `SPELL_SHADOW_SEAR` | 30735 |
| `SPELL_HEMORRHAGE` | 30478 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/hellfire_citadel/shattered_halls/boss_warbringer_omrogg.cpp`

SDName: Boss_Warbringer_Omrogg

ScriptNames: `boss_warbringer_omrogg`, `mob_omrogg_heads`

| Token | Id |
|-------|---:|
| `NPC_LEFT_HEAD` | 19523 |
| `NPC_RIGHT_HEAD` | 19524 |

| Spell token | Id |
|-------------|---:|
| `SPELL_BLAST_WAVE` | 30600 |
| `SPELL_FEAR` | 30584 |
| `SPELL_THUNDERCLAP` | 30633 |
| `SPELL_BURNING_MAUL` | 30598 |
| `SPELL_BURNING_MAUL_H` | 36056 |
| `SPELL_BEATDOWN` | 30618 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/hellfire_citadel/shattered_halls/boss_warchief_kargath_bladefist.cpp`

SDName: Boss_Warchief_Kargath_Bladefist

ScriptNames: `boss_warchief_kargath_bladefist`, `npc_blade_dance_target`

| Token | Id |
|-------|---:|
| `NPC_SHATTERED_ASSASSIN` | 17695 |

| Spell token | Id |
|-------------|---:|
| `SPELL_BLADE_DANCE_CHARGE` | 30751 |
| `SPELL_BLADE_DANCE_TARGETING` | 30738 |
| `SPELL_BLADE_DANCE` | 30739 |
| `SPELL_CHARGE_H` | 25821 |
| `SPELL_DOUBLE_ATTACK` | 19818 |
| `SPELL_SUMMON_HEATHEN` | 30737 |
| `SPELL_SUMMON_REAVER` | 30785 |
| `SPELL_SUMMON_SHARPSHOOTER` | 30786 |

| Action | Timer / flag |
|--------|----------------|
| `WARCHIEF_KARGATH_BLADE_DANCE` | `45000u` |
| `WARCHIEF_KARGATH_CHARGE` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/hellfire_citadel/shattered_halls/shattered_halls.cpp`

SDName: Instance_Shattered_Halls

ScriptNames: `instance_shattered_halls`, `at_shattered_halls`, `npc_shattered_hand_zealot`, `npc_shattered_hand_scout`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/hellfire_citadel/shattered_halls/shattered_hallsScripts.cpp`

SDName: Shattered Halls Trash

ScriptNames: `npc_shattered_hand_centurion`, `npc_shattered_hand_gladiator`, `npc_shattered_hand_legionnaire`

| Token | Id |
|-------|---:|
| `NPC_SHATTERED_HAND_GLADIATOR` | 17464 |
| `NPC_SHATTERED_HAND_CENTURION` | 17465 |

| Spell token | Id |
|-------------|---:|
| `SPELL_DOUBLE_ATTACK` | 19818 |
| `SPELL_AURA_OF_DISCIPLINE` | 30472 |
| `SPELL_PUMMEL` | 15615 |
| `SPELL_ENRAGE` | 30485 |

| Action | Timer / flag |
|--------|----------------|
| `GLADIATOR_STOP_EVENT` | `true` |
| `LEGIONNAIRE_PUMMEL` | `10000, 15000` |
| `LEGIONNAIRE_AURA_OF_DISCIPLIN` | `0, 5000` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/hellfire_citadel/shattered_halls/shattered_halls.h`

Encounter bits: `TYPE_NETHEKURSE`, `TYPE_OMROGG`, `TYPE_BLADEFIST`, `TYPE_EXECUTION`, `TYPE_GAUNTLET`

| Token | Id |
|-------|---:|
| `NPC_NETHEKURSE` | 16807 |
| `NPC_KARGATH_BLADEFIST` | 16808 |
| `NPC_EXECUTIONER` | 17301 |
| `NPC_SOLDIER_ALLIANCE_1` | 17288 |
| `NPC_SOLDIER_ALLIANCE_2` | 17289 |
| `NPC_SOLDIER_ALLIANCE_3` | 17292 |
| `NPC_OFFICER_ALLIANCE` | 17290 |
| `NPC_SOLDIER_HORDE_1` | 17294 |
| `NPC_SOLDIER_HORDE_2` | 17295 |
| `NPC_SOLDIER_HORDE_3` | 17297 |
| `NPC_OFFICER_HORDE` | 17296 |
| `GO_NETHEKURSE_DOOR` | 182540 |
| `GO_NETHEKURSE_ENTER_DOOR` | 182539 |
| `NPC_SHATTERED_HAND_ZEALOT` | 17462 |
| `NPC_SHATTERED_HAND_ARCHER` | 17427 |
| `NPC_SCOUT` | 17693 |
| `NPC_BLOOD_GUARD` | 17461 |
| `NPC_PORUNG` | 20923 |
| `GO_BLAZE` | 181915 |
| `NPC_FLAME_ARROW` | 17687 |
| `NPC_HEARTHEN_GUARD` | 17621 |
| `NPC_SHARPSHOOTER_GUARD` | 17622 |
| `NPC_REAVER_GUARD` | 17623 |
| `NPC_SHATTERED_HAND_HEATHEN` | 17420 |
| `NPC_SHATTERED_HAND_SAVAGE` | 16523 |

| Spell token | Id |
|-------------|---:|
| `SPELL_FLAMES` | 30979 |
| `SPELL_KARGATH_EXECUTIONER_1` | 39288 |
| `SPELL_KARGATH_EXECUTIONER_2` | 39289 |
| `SPELL_KARGATH_EXECUTIONER_3` | 39290 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

