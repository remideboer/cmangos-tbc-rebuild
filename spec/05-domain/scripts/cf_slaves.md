# Slave Pens

Map **547**. Source folder `scripts/outland/coilfang_reservoir/slave_pens`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `outland/coilfang_reservoir/slave_pens/boss_ahune.cpp`

SDName: boss_ahune

ScriptNames: `boss_ahune`, `npc_frozen_core`, `npc_ice_spear_bunny`

| Token | Id |
|-------|---:|
| `NPC_FROZEN_CORE` | 25865 |
| `NPC_BUNNY_1` | 25964 |
| `NPC_BUNNY_2` | 25965 |
| `NPC_BUNNY_3` | 25966 |
| `NPC_GHOST_OF_AHUNE` | 26239 |
| `NPC_AHUNITE_HAILSTONE` | 25755 |
| `NPC_AHUNITE_COLDWAVE` | 25756 |
| `NPC_AHUNITE_FROSTWIND` | 25757 |
| `NPC_ICE_SPEAR_BUNNY` | 25985 |
| `GO_ICE_SPEAR` | 188077 |

| Spell token | Id |
|-------------|---:|
| `SPELL_AHUNES_SHIELD` | 45954 |
| `SPELL_SPANKY_HANDS` | 46146 |
| `SPELL_SYNCH_HEALTH` | 46430 |
| `SPELL_SUICIDE` | 45254 |
| `SPELL_AHUNE_LOOT` | 45941 |
| `SPELL_AHUNE_LOOT_H` | 46623 |
| `SPELL_ISDEAD_CHECK` | 61976 |
| `SPELL_AHUNE_DIES_ACHIEV` | 62043 |
| `SPELL_SUMMON_HAILSTONE` | 45951 |
| `SPELL_SUMMON_COLDWAVE` | 45952 |
| `SPELL_SUMMON_FROSTWIND` | 45953 |
| `SPELL_COLD_SNAP` | 46145 |
| `SPELL_BIRTH` | 37745 |
| `SPELL_SUBMERGE` | 37550 |
| `SPELL_STAY_SUBMERGED` | 46981 |
| `SPELL_AHUNE_SELF_STUN` | 46416 |
| `SPELL_ICE_BOMBARD` | 46397 |
| `SPELL_CLOSE_OPENING_VISUAL` | 46236 |
| `SPELL_STAND` | 37752 |
| `SPELL_ICE_SPEAR_AURA` | 46371 |
| `SPELL_FROZEN_CORE_HIT` | 46810 |
| `SPELL_GHOST_DISGUISE` | 46786 |
| `SPELL_SUMMON_ICE_SPEAR_GO` | 46369 |
| `SPELL_ICE_SPEAR_DELAY` | 46878 |
| `SPELL_ICE_SPEAR_KNOCKBACK` | 46360 |
| `SPELL_ICE_SPEAR_VISUAL` | 75498 |

| Action | Timer / flag |
|--------|----------------|
| `AHUNE_SUBMERGE` | `90000u` |
| `AHUNE_COLD_SLAP` | `2000u` |
| `AHUNE_HAILSTONE` | `1000u` |
| `AHUNE_COLDWAVE` | `5000, 10000` |
| `AHUNE_FROSTWIND` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/coilfang_reservoir/slave_pens/slave_pens.cpp`

SDName: Instance_Slave_Pens

ScriptNames: `instance_slave_pens`, `at_naturalist_bite`, `npc_naturalist_bite`

| Spell token | Id |
|-------------|---:|
| `SPELL_LIGHTNING_CLOUD` | 32193 |
| `SPELL_LIGHTNING_CLOUD_H` | 37665 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

