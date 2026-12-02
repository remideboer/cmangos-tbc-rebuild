# The Botanica

Map **553**. Source folder `scripts/outland/tempest_keep/botanica`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `outland/tempest_keep/botanica/boss_high_botanist_freywinn.cpp`

SDName: Boss_High_Botanist_Freywinn

ScriptNames: `boss_high_botanist_freywinn`

| Token | Id |
|-------|---:|
| `NPC_FRAYER_PROTECTOR` | 19953 |

| Spell token | Id |
|-------------|---:|
| `SPELL_TRANQUILITY` | 34550 |
| `SPELL_TREE_FORM` | 34551 |
| `SPELL_SUMMON_FRAYER` | 34557 |
| `SPELL_PLANT_WHITE` | 34759 |
| `SPELL_PLANT_GREEN` | 34761 |
| `SPELL_PLANT_BLUE` | 34762 |
| `SPELL_PLANT_RED` | 34763 |
| `SPELL_CRYPT_SCARAB_CONFUSE` | 16420 |
| `SPELL_PLANT_SPAWN_EFFECT` | 34770 |
| `SPELL_BIND_FEET_PERIODIC` | 34781 |
| `SPELL_LIST_TREE_FORM` | 1797502 |
| `SPELL_LIST_TREE_FORM_H` | 2155802 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/tempest_keep/botanica/boss_laj.cpp`

SDName: Boss_Laj

ScriptNames: `boss_laj`

| Spell token | Id |
|-------------|---:|
| `SPELL_ALLERGIC_REACTION` | 34697 |
| `SPELL_TELEPORT_SELF` | 34673 |
| `SPELL_TRASH` | 3391 |
| `SPELL_SUMMON_LASHER_1` | 34681 |
| `SPELL_SUMMON_FLAYER_1` | 34682 |
| `SPELL_SUMMON_LASHER_2` | 34684 |
| `SPELL_SUMMON_FLAYER_2` | 34685 |
| `SPELL_SUMMON_LASHER_3` | 34686 |
| `SPELL_SUMMON_FLAYER_4` | 34687 |
| `SPELL_SUMMON_LASHER_4` | 34688 |
| `SPELL_SUMMON_FLAYER_3` | 34690 |
| `SPELL_ROOT_SELF` | 23973 |
| `SPELL_LAJ_ARCANE` | 34703 |
| `SPELL_LAJ_FIRE` | 34704 |
| `SPELL_LAJ_FROST` | 34705 |
| `SPELL_LAJ_NATURE` | 34707 |
| `SPELL_LAJ_SHADOW` | 34710 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/tempest_keep/botanica/boss_thorngrin_the_tender.cpp`

SDName: Boss_Thorngrin_The_Tender

ScriptNames: `boss_thorngrin`

| Spell token | Id |
|-------------|---:|
| `SPELL_HELLFIRE` | 34659 |
| `SPELL_HELLFIRE_H` | 39131 |
| `SPELL_SACRIFICE` | 34661 |
| `SPELL_ENRAGE` | 34670 |

| Action | Timer / flag |
|--------|----------------|
| `THORNGRIN_20` | `true` |
| `THORNGRIN_50` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/tempest_keep/botanica/boss_warp_splinter.cpp`

SDName: Boss_Warp_Splinter

ScriptNames: `boss_warp_splinter`, `mob_warp_splinter_treant`

| Token | Id |
|-------|---:|
| `NPC_SAPLING` | 19949 |

| Spell token | Id |
|-------------|---:|
| `SPELL_WAR_STOMP` | 34716 |
| `SPELL_SUMMON_SAPLINGS` | 34741 |
| `SPELL_ARCANE_VOLLEY` | 36705 |
| `SPELL_ARCANE_VOLLEY_H` | 39133 |
| `SPELL_ANCESTRAL_LIFE` | 34742 |
| `SPELL_MOONFIRE_VISUAL` | 36704 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/tempest_keep/botanica/botanica.cpp`

ScriptNames: `instance_botanica`

| Spell token | Id |
|-------------|---:|
| `SPELL_ARCANE_RESONANCE` | 34794 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

