# Shadow Labyrinth

Map **555**. Source folder `scripts/outland/auchindoun/shadow_labyrinth`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `outland/auchindoun/shadow_labyrinth/boss_ambassador_hellmaw.cpp`

SDName: Boss_Ambassador_Hellmaw

ScriptNames: `boss_ambassador_hellmaw`

| Spell token | Id |
|-------------|---:|
| `SPELL_CORROSIVE_ACID` | 33551 |
| `SPELL_FEAR` | 33547 |
| `SPELL_ENRAGE` | 34970 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/auchindoun/shadow_labyrinth/boss_blackheart_the_inciter.cpp`

SDName: Boss_Blackheart_the_Inciter

ScriptNames: `boss_blackheart_the_inciter`, `dummy_blackheart_the_inciter`

| Token | Id |
|-------|---:|
| `NPC_INCITER_TRIGGER_1` | 19300 |
| `NPC_INCITER_TRIGGER_2` | 19301 |
| `NPC_INCITER_TRIGGER_3` | 19302 |
| `NPC_INCITER_TRIGGER_4` | 19303 |
| `NPC_INCITER_TRIGGER_5` | 19304 |

| Spell token | Id |
|-------------|---:|
| `SPELL_CHARGE` | 33709 |
| `SPELL_WAR_STOMP` | 33707 |
| `SPELL_INCITE_CHAOS` | 33676 |
| `SPELL_INCITE_CHAOS_CHARM` | 33684 |
| `SPELL_INCITE_CHAOS_UNK` | 33687 |
| `SPELL_THREAT` | 34915 |
| `SPELL_INCITER_THREAT_TRIGGER` | 45339 |
| `SPELL_LAUGH` | 33716 |
| `SPELL_LAUGH_PERIODIC` | 33722 |
| `SPELL_LAUGH_UNK` | 33797 |
| `SPELL_DUMMY_NUKE` | 21912 |
| `SPELL_INCITE_CHAOS_SPAWN_1` | 33677 |
| `SPELL_INCITE_CHAOS_SPAWN_2` | 33680 |
| `SPELL_INCITE_CHAOS_SPAWN_3` | 33681 |
| `SPELL_INCITE_CHAOS_SPAWN_4` | 33682 |
| `SPELL_INCITE_CHAOS_SPAWN_5` | 33683 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/auchindoun/shadow_labyrinth/boss_grandmaster_vorpil.cpp`

SDName: Boss_Grandmaster_Vorpil

ScriptNames: `boss_grandmaster_vorpil`, `npc_voidwalker_summoner`, `npc_void_traveler`

| Token | Id |
|-------|---:|
| `NPC_VOID_PORTAL` | 19224 |
| `NPC_VOID_TRAVELER` | 19226 |
| `NPC_VOID_SUMMONER` | 19427 |

| Spell token | Id |
|-------------|---:|
| `SPELL_DRAW_SHADOWS` | 33563 |
| `SPELL_VOID_PORTAL_A` | 33566 |
| `SPELL_VOID_PORTAL_B` | 33614 |
| `SPELL_VOID_PORTAL_C` | 33615 |
| `SPELL_VOID_PORTAL_D` | 33567 |
| `SPELL_VOID_PORTAL_E` | 33616 |
| `SPELL_SHADOW_BOLT_VOLLEY` | 32963 |
| `SPELL_RAIN_OF_FIRE` | 33617 |
| `SPELL_RAIN_OF_FIRE_H` | 39363 |
| `SPELL_BANISH_H` | 38791 |
| `SPELL_SUMMON_VOID_SUMMONER` | 33927 |
| `SPELL_SUMMON_VOIDWALKER_A` | 33582 |
| `SPELL_SUMMON_VOIDWALKER_B` | 33583 |
| `SPELL_SUMMON_VOIDWALKER_C` | 33584 |
| `SPELL_SUMMON_VOIDWALKER_D` | 33585 |
| `SPELL_SUMMON_VOIDWALKER_E` | 33586 |
| `SPELL_VOID_PORTAL_VISUAL` | 33569 |
| `SPELL_EMPOWERING_SHADOWS` | 33783 |
| `SPELL_EMPOWERING_SHADOWS_H` | 39364 |
| `SPELL_SHADOW_NOVA` | 33846 |
| `SPELL_INSTAKILL_SELF` | 29878 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/auchindoun/shadow_labyrinth/boss_murmur.cpp`

SDName: Boss_Murmur

ScriptNames: `boss_murmur`

| Spell token | Id |
|-------------|---:|
| `SPELL_SUPPRESSION_BLAST` | 33332 |
| `SPELL_MURMURS_WRATH` | 33331 |
| `SPELL_MURMURS_WRATH_2` | 33329 |
| `SPELL_MAGNETIC_PULL` | 33689 |
| `SPELL_SONIC_BOOM` | 33923 |
| `SPELL_SONIC_BOOM_H` | 38796 |
| `SPELL_MURMURS_TOUCH` | 33711 |
| `SPELL_MURMURS_TOUCH_H` | 38794 |
| `SPELL_RESONANCE` | 33657 |
| `SPELL_SONIC_SHOCK` | 38797 |
| `SPELL_THUNDERING_STORM` | 39365 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/auchindoun/shadow_labyrinth/shadow_labyrinth.cpp`

SDName: Instance_Shadow_Labyrinth

ScriptNames: `instance_shadow_labyrinth`, `go_screaming_hall_door`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/auchindoun/shadow_labyrinth/shadow_labyrinth.h`

Encounter bits: `TYPE_HELLMAW`, `TYPE_INCITER`, `TYPE_VORPIL`, `TYPE_MURMUR`

| Token | Id |
|-------|---:|
| `NPC_HELLMAW` | 18731 |
| `NPC_VORPIL` | 18732 |
| `NPC_CABAL_RITUALIST` | 18794 |
| `NPC_BLACKHEART_THE_INCITER` | 18667 |
| `NPC_CONTAINMENT_BEAM` | 21159 |
| `NPC_CABAL_SPELLBINDER` | 18639 |
| `NPC_CABAL_SUMMONER` | 18634 |
| `NPC_MURMUR` | 18708 |
| `GO_REFECTORY_DOOR` | 183296 |
| `GO_SCREAMING_HALL_DOOR` | 183295 |

| Spell token | Id |
|-------------|---:|
| `SPELL_BANISH` | 30231 |
| `SPELL_SHAPE_OF_BEAST` | 33949 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

