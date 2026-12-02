# Underbog

Map **546**. Source folder `scripts/outland/coilfang_reservoir/underbog`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `outland/coilfang_reservoir/underbog/boss_black_stalker.cpp`

SDName: boss_black_stalker

ScriptNames: `boss_black_stalker`

| Token | Id |
|-------|---:|
| `NPC_BLACK_STALKER` | 17882 |

| Spell token | Id |
|-------------|---:|
| `SPELL_SOMEONE_GRAB_ME` | 31702 |
| `SPELL_MAGNETIC_PULL` | 31703 |
| `SPELL_LEVITATE` | 31704 |
| `SPELL_STATIC_CHARGE` | 31715 |
| `SPELL_CHAIN_LIGHTNING` | 31717 |
| `SPELL_SUSPENSION` | 31719 |
| `SPELL_SUMMON_SPORE_STRIDER` | 38755 |
| `SPELL_SUMMON_SPORE_STRIDER_MAIN` | 38756 |

| Action | Timer / flag |
|--------|----------------|
| `BLACK_STALKER_ACTION_LEVITATE` | `15000u` |
| `BLACK_STALKER_ACTION_STATIC_CHARGE` | `33200, 39200` |
| `BLACK_STALKER_ACTION_CHAIN_LIGHTNING` | `0, 3000` |
| `BLACK_STALKER_ACTION_SUMMON_SPORE_STRIDER` | `20000, 40000` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/coilfang_reservoir/underbog/boss_hungarfen.cpp`

SDName: Boss_Hungarfen

ScriptNames: `boss_hungarfen`, `mob_underbog_mushroom`

| Spell token | Id |
|-------------|---:|
| `SPELL_FOUL_SPORES` | 31673 |
| `SPELL_ACID_GEYSER` | 38739 |
| `SPELL_DESPAWN_MUSHROOMS` | 34874 |
| `SPELL_SUMMON_UNDERBOG_MUSHROOM` | 31692 |
| `SPELL_SPORE_CLOUD` | 34168 |
| `SPELL_PUTRID_MUSHROOM` | 31690 |
| `SPELL_SHRINK` | 31691 |
| `SPELL_GROW` | 31698 |

| Action | Timer / flag |
|--------|----------------|
| `HUNGARFEN_FOUL_SPORES` | `true` |
| `HUNGERFEN_SUMMON_SHROOM` | `5000u` |
| `HUNGARFEN_ACID_GEYSER` | `10000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/coilfang_reservoir/underbog/boss_swamplord_muselek.cpp`

SDName: boss_swamplord_muselek

ScriptNames: `boss_swamplord_muselek`

| Spell token | Id |
|-------------|---:|
| `SPELL_KNOCK_AWAY` | 18813 |
| `SPELL_SHOOT` | 22907 |
| `SPELL_NOTIFY_OF_DEATH` | 31547 |
| `SPELL_RAPTOR_STRIKE` | 31566 |
| `SPELL_DETERRENCE` | 31567 |
| `SPELL_HUNTERS_MARK` | 31615 |
| `SPELL_AIMED_SHOT` | 31623 |
| `SPELL_FREEZING_TRAP_EFFECT` | 31932 |
| `SPELL_THROW_FREEZING_TRAP` | 31946 |
| `SPELL_BEAR_COMMAND` | 34662 |
| `SPELL_MULTI_SHOT` | 34974 |
| `SPELL_ROAR` | 31429 |
| `SPELL_MAUL` | 34298 |
| `SPELL_FRENZY` | 34971 |

| Action | Timer / flag |
|--------|----------------|
| `MUSELEK_TRAP_ONE` | `true` |
| `MUSELEK_TRAP_TWO` | `true` |
| `MUSELEK_AIMED_SHOT` | `false` |
| `MUSELEK_ACTION_KNOCK_AWAY` | `25000, 30000` |
| `MUSELEK_ACTION_RAPTOR_STRIKE` | `1500, 4000` |
| `MUSELEK_ACTION_BEAR_COMMAND` | `8000, 12000` |
| `MUSELEK_ACTION_RANGED_ATTACK` | `500, 1250` |
| `MUSELEK_ACTION_DETERRENCE` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/coilfang_reservoir/underbog/underbog.cpp`

SDName: Instance_Underbog

ScriptNames: `instance_underbog`, `at_ghazan_surface`, `at_earthbinder_rayge`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/coilfang_reservoir/underbog/underbog.h`

| Token | Id |
|-------|---:|
| `NPC_SWAMPLORD_MUSELEK` | 17826 |
| `NPC_CLAW` | 17827 |
| `NPC_CLAW_DRUID_FORM` | 17894 |
| `NPC_GHAZAN` | 18105 |
| `NPC_BLACK_STALKER` | 17882 |
| `NPC_UNDERBOG_FRENZY` | 20465 |
| `NPC_EARTHBINDER_RAYGE` | 17885 |

| Spell token | Id |
|-------------|---:|
| `SPELL_PERMANENT_FEIGH_DEATH` | 31261 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

