# Blood Furnace

Map **542**. Source folder `scripts/outland/hellfire_citadel/blood_furnace`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `outland/hellfire_citadel/blood_furnace/blood_furnace.cpp`

SDName: Instance_Blood_Furnace

ScriptNames: `instance_blood_furnace`, `go_prison_cell_lever`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/hellfire_citadel/blood_furnace/boss_broggok.cpp`

SDName: Boss_Broggok

ScriptNames: `boss_broggok`, `npc_fel_orc`

| Spell token | Id |
|-------------|---:|
| `SPELL_SUMMON_INCOMBAT_TRIGGER` | 26837 |
| `SPELL_SLIME_SPRAY` | 30913 |
| `SPELL_SLIME_SPRAY_H` | 38458 |
| `SPELL_POISON_CLOUD` | 30916 |
| `SPELL_POISON_BOLT` | 30917 |
| `SPELL_POISON_BOLT_H` | 38459 |
| `SPELL_POISON` | 30914 |
| `SPELL_POISON_H` | 38462 |
| `SPELL_STUN_SELF` | 25900 |
| `SPELL_PACIFY_SELF` | 19951 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/hellfire_citadel/blood_furnace/boss_kelidan_the_breaker.cpp`

SDName: Boss_Kelidan_The_Breaker

ScriptNames: `boss_kelidan_the_breaker`, `mob_shadowmoon_channeler`

| Spell token | Id |
|-------------|---:|
| `SPELL_CORRUPTION_SD` | 30938 |
| `SPELL_EVOCATION` | 30935 |
| `SPELL_FIRE_NOVA` | 33775 |
| `SPELL_FIRE_NOVA_H` | 37371 |
| `SPELL_SHADOW_BOLT_VOLLEY` | 17228 |
| `SPELL_SHADOW_BOLT_VOLLEY_H` | 40070 |
| `SPELL_BURNING_NOVA` | 30940 |
| `SPELL_VORTEX` | 37370 |
| `SPELL_CHANNELING` | 39123 |
| `SPELL_SHADOW_BOLT` | 12739 |
| `SPELL_SHADOW_BOLT_H` | 15472 |
| `SPELL_MARK_OF_SHADOW` | 30937 |

| Action | Timer / flag |
|--------|----------------|
| `KELIDAN_FIRE_NOVA` | `false` |
| `KELIDAN_BURNING_NOVA` | `15000u` |
| `KELIDAN_SHADOW_BOLT_VOLLEY` | `1000u` |
| `KELIDAN_CORRUPTION` | `5000u` |
| `CHANNELER_MARK_OF_SHADOW` | `5000, 7000` |
| `CHANNELER_SHADOW_BOLT` | `1000, 2000` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/hellfire_citadel/blood_furnace/blood_furnace.h`

Encounter bits: `TYPE_THE_MAKER_EVENT`, `TYPE_BROGGOK_EVENT`, `TYPE_KELIDAN_EVENT`

| Token | Id |
|-------|---:|
| `NPC_BROGGOK` | 17380 |
| `NPC_KELIDAN_THE_BREAKER` | 17377 |
| `NPC_NASCENT_FEL_ORC` | 17398 |
| `NPC_FEL_ORC_NEOPHYTE` | 17429 |
| `NPC_MAGTHERIDON` | 21174 |
| `NPC_SHADOWMOON_CHANNELER` | 17653 |
| `GO_DOOR_FINAL_EXIT` | 181766 |
| `GO_DOOR_MAKER_FRONT` | 181811 |
| `GO_DOOR_MAKER_REAR` | 181812 |
| `GO_DOOR_BROGGOK_FRONT` | 181822 |
| `GO_DOOR_BROGGOK_REAR` | 181819 |
| `GO_DOOR_KELIDAN_EXIT` | 181823 |
| `GO_PRISON_CELL_BROGGOK_1` | 181817 |
| `GO_PRISON_CELL_BROGGOK_2` | 181818 |
| `GO_PRISON_CELL_BROGGOK_3` | 181820 |
| `GO_PRISON_CELL_BROGGOK_4` | 181821 |
| `GO_CRACK_1` | 181921 |
| `GO_CRACK_2` | 181922 |
| `GO_CRACK_3` | 181923 |
| `GO_CRACK_4` | 181924 |
| `GO_CRACK_5` | 181925 |
| `GO_CRACK_6` | 181926 |
| `GO_CRACK_7` | 181927 |
| `GO_PRISON_CELL_DOOR_LEVER` | 181982 |
| `NPC_IN_COMBAT_TRIGGER` | 16006 |

| Spell token | Id |
|-------------|---:|
| `SPELL_COMBAT_TRIGGER` | 26837 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

