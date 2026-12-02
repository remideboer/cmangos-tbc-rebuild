# Magtheridon's Lair

Map **544**. Source folder `scripts/outland/hellfire_citadel/magtheridons_lair`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `outland/hellfire_citadel/magtheridons_lair/boss_magtheridon.cpp`

SDName: Boss_Magtheridon

ScriptNames: `boss_magtheridon`, `mob_hellfire_channeler`, `go_manticron_cube`

| Token | Id |
|-------|---:|
| `NPC_RAID_TRIGGER` | 17376 |

| Spell token | Id |
|-------------|---:|
| `SPELL_SHADOW_CAGE_DUMMY` | 30205 |
| `SPELL_BLASTNOVA` | 30616 |
| `SPELL_CLEAVE` | 30619 |
| `SPELL_QUAKE` | 30657 |
| `SPELL_QUAKE_REMOVAL` | 30572 |
| `SPELL_QUAKE_KNOCKBACK` | 30571 |
| `SPELL_BLAZE` | 30541 |
| `SPELL_BERSERK` | 27680 |
| `SPELL_CONFLAGRATION` | 30757 |
| `SPELL_CAMERA_SHAKE` | 36455 |
| `SPELL_DEBRIS_KNOCKDOWN` | 36449 |
| `SPELL_DEBRIS_1` | 30629 |
| `SPELL_DEBRIS_2` | 30630 |
| `SPELL_DEBRIS_DAMAGE` | 30631 |
| `SPELL_DEBRIS_VISUAL` | 30632 |
| `SPELL_SHADOW_CAGE` | 30168 |
| `SPELL_SHADOW_GRASP_VISUAL` | 30166 |
| `SPELL_SHADOW_GRASP` | 30410 |
| `SPELL_MIND_EXHAUSTION` | 44032 |
| `SPELL_SHADOW_GRASP_DUMMY` | 30207 |
| `SPELL_SHADOW_BOLT_VOLLEY` | 30510 |
| `SPELL_DARK_MENDING` | 30528 |
| `SPELL_FEAR` | 30530 |
| `SPELL_BURNING_ABYSSAL` | 30511 |
| `SPELL_SOUL_TRANSFER` | 30531 |
| `SPELL_LIST_PHASE_1` | 1725701 |
| `SPELL_LIST_PHASE_2` | 1725702 |

| Action | Timer / flag |
|--------|----------------|
| `MAGTHERIDON_PHASE_3` | `true` |
| `MAGTHERIDON_DEBRIS` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/hellfire_citadel/magtheridons_lair/magtheridons_lair.cpp`

SDName: Instance_Magtheridons_Lair

ScriptNames: `instance_magtheridons_lair`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

