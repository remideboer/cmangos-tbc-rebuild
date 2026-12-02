# Old Hillsbrad

Map **560**. Source folder `scripts/kalimdor/caverns_of_time/old_hillsbrad`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `kalimdor/caverns_of_time/old_hillsbrad/old_hillsbrad.cpp`

SDName: Instance_Old_Hillsbrad

ScriptNames: `instance_old_hillsbrad`, `event_go_barrel_old_hillsbrad`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `kalimdor/caverns_of_time/old_hillsbrad/old_hillsbradScripts.cpp`

SDName: Old_Hillsbrad

ScriptNames: `npc_erozion`, `npc_thrall_old_hillsbrad`, `npc_taretha`, `npc_bartolo_ginsetti`, `at_bartolo_ginsetti`, `at_beggar`, `at_southshore_inn`

| Token | Id |
|-------|---:|
| `NPC_IMAGE_OF_ERONZION` | 19438 |
| `NPC_SKARLOC_MOUNT` | 18798 |
| `NPC_THRALL_QUEST_TRIGGER` | 20156 |
| `NPC_RIFLE` | 17820 |
| `NPC_WARDEN` | 17833 |
| `NPC_VETERAN` | 17860 |
| `NPC_MAGE` | 18934 |
| `NPC_SENTRY` | 17819 |
| `NPC_CHURCH_GUARDSMAN` | 23176 |
| `NPC_CHURCH_PROTECTOR` | 23180 |
| `NPC_CHURCH_LOOKOUT` | 23178 |
| `NPC_INFINITE_DEFILER` | 18171 |
| `NPC_INFINITE_SABOTEOR` | 18172 |
| `NPC_INFINITE_SLAYER` | 18170 |

| Spell token | Id |
|-------------|---:|
| `SPELL_KNOCKOUT_ARMORER` | 32890 |
| `SPELL_STRIKE` | 14516 |
| `SPELL_SHIELD_BLOCK` | 12169 |
| `SPELL_SHADOW_SPIKE` | 33125 |
| `SPELL_TRANSFORM` | 33133 |
| `SPELL_SUMMON_EROZION_IMAGE` | 33954 |
| `SPELL_SPAWN_EROZION_IMAGE` | 33955 |
| `SPELL_TELEPORT` | 7791 |
| `SPELL_MEMORY_WIPE` | 33336 |
| `SPELL_MEMORY_WP_RESUME` | 33337 |
| `SPELL_SHADOW_PRISON` | 33071 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

