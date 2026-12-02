# Hellfire Ramparts

Map **543**. Source folder `scripts/outland/hellfire_citadel/hellfire_ramparts`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `outland/hellfire_citadel/hellfire_ramparts/boss_nazan_and_vazruden.cpp`

SDName: Boss_Nazan_And_Vazruden

ScriptNames: `boss_vazruden`, `boss_vazruden_herald`

| Token | Id |
|-------|---:|
| `NPC_NAZAN` | 17536 |

| Spell token | Id |
|-------------|---:|
| `SPELL_REVENGE` | 19130 |
| `SPELL_REVENGE_H` | 40392 |
| `SPELL_VAZRUDENS_MARK` | 30689 |
| `SPELL_DEFENSIVE_STATE` | 5301 |
| `SPELL_FACE_HIGHEST_THREAT` | 30700 |
| `SPELL_SUMMON_VAZRUDEN` | 30717 |
| `SPELL_FIREBALL_HIGHEST_THREAT` | 30691 |
| `SPELL_FIREBALL_HIGHEST_THREAT_H` | 32491 |
| `SPELL_FIREBALL_FLIGHT` | 33793 |
| `SPELL_FIREBALL_FLIGHT_H` | 33794 |
| `SPELL_FIREBALL_GROUND` | 34653 |
| `SPELL_FIREBALL_GROUND_H` | 36920 |
| `SPELL_CONE_OF_FIRE` | 30926 |
| `SPELL_CONE_OF_FIRE_H` | 36921 |
| `SPELL_BELLOW_ROAR_H` | 39427 |

| Action | Timer / flag |
|--------|----------------|
| `NAZAN_LAND` | `true` |
| `NAZAN_FLIGHT_MOVE` | `true` |
| `NAZAN_FIREBALL_FLIGHT` | `true` |
| `NAZAN_FIREBALL_GROUND` | `true` |
| `NAZAN_CONE_OF_FIRE` | `true` |
| `NAZAN_BELLOWING_ROAR` | `true` |
| `VAZRUDEN_PHASE_2` | `true` |
| `VAZRUDEN_REVENGE` | `5500, 8400` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/hellfire_citadel/hellfire_ramparts/boss_omor_the_unscarred.cpp`

SDName: Boss_Omar_The_Unscarred

ScriptNames: `boss_omor_the_unscarred`

| Spell token | Id |
|-------------|---:|
| `SPELL_ORBITAL_STRIKE` | 30637 |
| `SPELL_SHADOW_WHIP` | 30638 |
| `SPELL_TREACHEROUS_AURA` | 30695 |
| `SPELL_BANE_OF_TREACHERY_H` | 37566 |
| `SPELL_DEMONIC_SHIELD` | 31901 |
| `SPELL_SHADOW_BOLT` | 30686 |
| `SPELL_SHADOW_BOLT_H` | 39297 |
| `SPELL_SUMMON_FIENDISH_HOUND` | 30707 |

| Action | Timer / flag |
|--------|----------------|
| `OMOR_ENABLE_SHIELD` | `true` |
| `OMOR_DEMONIC_SHIELD` | `true` |
| `OMOR_FIENDISH_HOUND` | `19600, 23100` |
| `OMOR_TREACHERY` | `12300, 23300` |
| `OMOR_ORBITAL_STRIKE` | `25000u` |
| `OMOR_SHADOW_BOLT` | `0u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/hellfire_citadel/hellfire_ramparts/boss_watchkeeper_gargolmar.cpp`

SDName: Boss_Watchkeeper_Gargolmar

ScriptNames: `boss_watchkeeper_gargolmar`

| Token | Id |
|-------|---:|
| `NPC_HELLFIRE_WATCHER` | 17309 |

| Spell token | Id |
|-------------|---:|
| `SPELL_MORTAL_WOUND` | 30641 |
| `SPELL_MORTAL_WOUND_H` | 36814 |
| `SPELL_SURGE` | 34645 |
| `SPELL_RETALIATION` | 22857 |
| `SPELL_OVERPOWER` | 32154 |

| Action | Timer / flag |
|--------|----------------|
| `GARGOLMAR_ACTION_YELL_FOR_HEAL` | `true` |
| `GARGOLMAR_ACTION_MORTAL_WOUND` | `0u` |
| `GARGOLMAR_ACTION_SURGE` | `4800u` |
| `GARGOLMAR_ACTION_RETALIATION` | `0u` |
| `GARGOLMAR_ACTION_OVERPOWER` | `3600u, 14800u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/hellfire_citadel/hellfire_ramparts/hellfire_ramparts.cpp`

SDName: Instance_Hellfire_Ramparts

ScriptNames: `instance_ramparts`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

