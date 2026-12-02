# The Arcatraz

Map **552**. Source folder `scripts/outland/tempest_keep/arcatraz`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `outland/tempest_keep/arcatraz/arcatraz.cpp`

SDName: Instance_Arcatraz

ScriptNames: `instance_arcatraz`

| Spell token | Id |
|-------------|---:|
| `SPELL_TARGET_BETA` | 36854 |
| `SPELL_TARGET_ALPHA` | 36856 |
| `SPELL_TARGET_DELTA` | 36857 |
| `SPELL_TARGET_GAMMA` | 36858 |
| `SPELL_SIMPLE_TELEPORT` | 12980 |
| `SPELL_MIND_REND` | 36859 |
| `SPELL_QUIET_SUICIDE` | 3617 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/tempest_keep/arcatraz/arcatrazScripts.cpp`

SDName: Arcatraz

ScriptNames: `npc_millhouse_manastorm`, `npc_warden_mellichar`, `npc_arcatraz_defender`

| Spell token | Id |
|-------------|---:|
| `SPELL_CONJURE_WATER` | 36879 |
| `SPELL_ARCANE_INTELLECT` | 36880 |
| `SPELL_ICE_ARMOR` | 36881 |
| `SPELL_ARCANE_MISSILES` | 33833 |
| `SPELL_CONE_OF_COLD` | 12611 |
| `SPELL_FIRE_BLAST` | 13341 |
| `SPELL_FIREBALL` | 14034 |
| `SPELL_FROSTBOLT` | 15497 |
| `SPELL_PYROBLAST` | 33975 |
| `SPELL_ICE_BLOCK` | 36911 |
| `SPELL_BUBBLE_VISUAL` | 36849 |
| `SPELL_SIMPLE_TELEPORT` | 12980 |
| `SPELL_FLAMING_WEAPON` | 36601 |
| `SPELL_FLAMING_WEAPON_H` | 38804 |
| `SPELL_PROTEAN_SUBDUAL` | 36288 |
| `SPELL_PROTEAN_SUBDUAL_H` | 40449 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/tempest_keep/arcatraz/boss_dalliah.cpp`

SDName: boss_dalliah

ScriptNames: `boss_dalliah`

| Spell token | Id |
|-------------|---:|
| `SPELL_DOUBLE_ATTACK` | 19818 |
| `SPELL_GIFT_DOOMSAYER` | 36173 |
| `SPELL_GIFT_DOOMSAYER_H` | 39009 |
| `SPELL_HEAL` | 36144 |
| `SPELL_HEAL_H` | 39013 |
| `SPELL_WHIRLWIND` | 36142 |
| `SPELL_SHADOW_WAVE` | 39016 |

| Action | Timer / flag |
|--------|----------------|
| `DALIAH_TAUNT` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/tempest_keep/arcatraz/boss_harbinger_skyriss.cpp`

SDName: Boss_Harbinger_Skyriss

ScriptNames: `boss_harbinger_skyriss`

| Spell token | Id |
|-------------|---:|
| `SPELL_FEAR` | 39415 |
| `SPELL_MIND_REND` | 36924 |
| `SPELL_MIND_REND_H` | 39017 |
| `SPELL_DOMINATION` | 37162 |
| `SPELL_DOMINATION_H` | 39019 |
| `SPELL_MANA_BURN_H` | 39020 |
| `SPELL_66_ILLUSION` | 36931 |
| `SPELL_33_ILLUSION` | 36932 |
| `SPELL_BIRTH` | 26262 |
| `SPELL_BLINK_VISUAL` | 36937 |

| Action | Timer / flag |
|--------|----------------|
| `SKYRISS_66` | `true` |
| `SKYRISS_33` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/tempest_keep/arcatraz/boss_soccothrates.cpp`

SDName: boss_soccothrates

ScriptNames: `boss_soccothrates`

| Token | Id |
|-------|---:|
| `NPC_WRATH_SCRYER_CHARGE_TARGET` | 21030 |

| Spell token | Id |
|-------------|---:|
| `SPELL_IMMOLATION` | 36051 |
| `SPELL_IMMOLATION_H` | 39007 |
| `SPELL_KNOCK_AWAY` | 36512 |
| `SPELL_FELFIRE_LINE_UP` | 35770 |
| `SPELL_FELFIRE` | 35769 |
| `SPELL_CHARGE_TARGETING` | 36038 |
| `SPELL_CHARGE` | 35754 |
| `SPELL_FELFIRE_SHOCK` | 35759 |
| `SPELL_FELFIRE_SHOCK_H` | 39006 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/tempest_keep/arcatraz/arcatraz.h`

Encounter bits: `TYPE_ZEREKETH`, `TYPE_DALLIAH`, `TYPE_SOCCOTHRATES`, `TYPE_HARBINGERSKYRISS`, `TYPE_WARDEN_1`, `TYPE_WARDEN_2`, `TYPE_WARDEN_3`, `TYPE_WARDEN_4`, `TYPE_WARDEN_5`

| Token | Id |
|-------|---:|
| `NPC_PROTEAN_NIGHTMARE` | 20864 |
| `NPC_PROTEAN_HORROR` | 20865 |
| `NPC_DALLIAH` | 20885 |
| `NPC_SOCCOTHRATES` | 20886 |
| `NPC_WRATH_SCRYER_FELFIRE` | 20978 |
| `NPC_MELLICHAR` | 20904 |
| `NPC_PRISON_APHPA_POD` | 21436 |
| `NPC_PRISON_BETA_POD` | 21437 |
| `NPC_PRISON_DELTA_POD` | 21438 |
| `NPC_PRISON_GAMMA_POD` | 21439 |
| `NPC_PRISON_BOSS_POD` | 21440 |
| `NPC_BLAZING_TRICKSTER` | 20905 |
| `NPC_PHASE_HUNTER` | 20906 |
| `NPC_MILLHOUSE` | 20977 |
| `NPC_AKKIRIS` | 20908 |
| `NPC_SULFURON` | 20909 |
| `NPC_TW_DRAKONAAR` | 20910 |
| `NPC_BL_DRAKONAAR` | 20911 |
| `NPC_SKYRISS` | 20912 |
| `GO_CORE_SECURITY_FIELD_ALPHA` | 184318 |
| `GO_CORE_SECURITY_FIELD_BETA` | 184319 |
| `GO_SEAL_SPHERE` | 184802 |
| `GO_POD_ALPHA` | 183961 |
| `GO_POD_BETA` | 183963 |
| `GO_POD_DELTA` | 183964 |

| Spell token | Id |
|-------------|---:|
| `SPELL_TARGET_OMEGA` | 36852 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

