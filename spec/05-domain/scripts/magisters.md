# Magisters' Terrace

Map **585**. Source folder `scripts/eastern_kingdoms/magisters_terrace`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `eastern_kingdoms/magisters_terrace/boss_felblood_kaelthas.cpp`

SDName: Boss_Felblood_Kaelthas

ScriptNames: `boss_felblood_kaelthas`, `mob_arcane_sphere`

| Token | Id |
|-------|---:|
| `NPC_FLAME_STRIKE_TRIGGER` | 24666 |
| `NPC_PHOENIX` | 24674 |
| `NPC_PHOENIX_EGG` | 24675 |
| `NPC_ARCANE_SPHERE` | 24708 |

| Spell token | Id |
|-------------|---:|
| `SPELL_FIREBALL` | 44189 |
| `SPELL_FIREBALL_H` | 46164 |
| `SPELL_PHOENIX` | 44194 |
| `SPELL_FLAME_STRIKE` | 44192 |
| `SPELL_FLAME_STRIKE_H` | 46162 |
| `SPELL_SHOCK_BARRIER` | 46165 |
| `SPELL_PYROBLAST` | 36819 |
| `SPELL_GRAVITY_LAPSE` | 44224 |
| `SPELL_GRAVITY_LAPSE_VISUAL` | 44251 |
| `SPELL_TELEPORT_CENTER` | 44218 |
| `SPELL_GRAVITY_LAPSE_FLY` | 44227 |
| `SPELL_GRAVITY_LAPSE_DOT_H` | 44226 |
| `SPELL_GRAVITY_LAPSE_DOT_N` | 49887 |
| `SPELL_ARCANE_SPHERE_SUMMON` | 44265 |
| `SPELL_POWER_FEEDBACK` | 44233 |
| `SPELL_POWER_FEEDBACK_H` | 47109 |
| `SPELL_CLEAR_FLIGHT` | 44232 |
| `SPELL_EMOTE_TALK_EXCLAMATION` | 48348 |
| `SPELL_EMOTE_POINT` | 48349 |
| `SPELL_EMOTE_ROAR` | 48350 |
| `SPELL_SUICIDE` | 3617 |
| `SPELL_ARCANE_SPHERE_PASSIVE` | 44263 |
| `SPELL_FLAME_STRIKE_DUMMY` | 44191 |

| Action | Timer / flag |
|--------|----------------|
| `KAEL_ACTION_ENERGY_FEEDBACK` | `false` |
| `KAEL_ACTION_GRAVITY_LAPSE` | `false` |
| `KAEL_ACTION_PHASE_TRANSITION` | `true` |
| `KAEL_ACTION_PYROBLAST` | `true` |
| `KAEL_ACTION_SHOCK_BARRIER` | `60000u` |
| `KAEL_ACTION_SHOCK_BARRIER` | `true` |
| `KAEL_ACTION_FLAMESTRIKE` | `25000u` |
| `KAEL_ACTION_PHOENIX` | `10000u` |
| `KAEL_ACTION_FIREBALL` | `0u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/magisters_terrace/boss_priestess_delrissa.cpp`

SDName: Boss_Priestess_Delrissa

ScriptNames: `boss_priestess_delrissa`, `npc_kagani_nightstrike`, `npc_ellrys_duskhallow`, `npc_eramas_brightblaze`, `npc_yazzai`, `npc_warlord_salaris`, `npc_garaxxas`, `npc_apoko`, `npc_zelfan`

| Token | Id |
|-------|---:|
| `NPC_FIZZLE` | 24656 |

| Spell token | Id |
|-------------|---:|
| `SPELL_HEALING_POTION` | 15503 |
| `SPELL_DISPEL_MAGIC` | 27609 |
| `SPELL_MEDALLION` | 46227 |
| `SPELL_FLASH_HEAL` | 17843 |
| `SPELL_SHADOW_WORD_PAIN` | 14032 |
| `SPELL_SHADOW_WORD_PAIN_H` | 15654 |
| `SPELL_SCREAM` | 27610 |
| `SPELL_SHIELD` | 44175 |
| `SPELL_SHIELD_H` | 46193 |
| `SPELL_RENEW` | 44174 |
| `SPELL_RENEW_H` | 46192 |
| `SPELL_PERMANENT_FEIGN_DEATH` | 29266 |
| `SPELL_SUICIDE` | 3617 |
| `SPELL_KIDNEY_SHOT` | 27615 |
| `SPELL_GOUGE` | 12540 |
| `SPELL_KICK` | 27613 |
| `SPELL_VANISH` | 44290 |
| `SPELL_BACKSTAB` | 15657 |
| `SPELL_BACKSTAB_H` | 15582 |
| `SPELL_EVISCERATE` | 27611 |
| `SPELL_EVISCERATE_H` | 46189 |
| `SPELL_IMMOLATE` | 44267 |
| `SPELL_IMMOLATE_H` | 46191 |
| `SPELL_SHADOW_BOLT` | 12471 |
| `SPELL_SHADOW_BOLT_H` | 15232 |
| `SPELL_SEED_OF_CORRUPTION` | 44141 |
| `SPELL_CURSE_OF_AGONY` | 14875 |
| `SPELL_CURSE_OF_AGONY_H` | 46190 |
| `SPELL_FEAR` | 38595 |
| `SPELL_DEATH_COIL` | 44142 |
| `SPELL_SUMMON_IMP` | 44163 |
| `SPELL_KNOCKDOWN` | 11428 |
| `SPELL_KNOCKDOWN_H` | 46183 |
| `SPELL_SNAP_KICK` | 46182 |
| `SPELL_FISTS_OF_ARCANE_FURY` | 44118 |
| `SPELL_DUAL_WEILD` | 42459 |
| `SPELL_POLYMORPH` | 13323 |
| `SPELL_ICE_BLOCK` | 27619 |
| `SPELL_BLIZZARD` | 44178 |
| `SPELL_BLIZZARD_H` | 46195 |

| Action | Timer / flag |
|--------|----------------|
| `COMMON_RETARGET` | `5000u` |
| `COMMON_MEDALLION` | `1000u` |
| `DELRISSA_HEAL` | `0u` |
| `DELRISSA_RENEW` | `0u` |
| `DELRISSA_SHIELD` | `0u` |
| `DELRISSA_SHADOW_WORD_PAIN` | `1000, 2000` |
| `DELRISSA_DISPEL` | `0, 1000` |
| `DELRISSA_SCREAM` | `30000, 32000` |
| `COMPANION_POTION` | `true` |
| `KAGANI_GOUGE` | `0, 1000` |
| `KAGANI_KICK` | `0, 1000` |
| `KAGANI_VANISH` | `0u` |
| `KAGANI_EVISCERATE` | `12000, 13000` |
| `KAGANI_BACKSTAB` | `1000, 2000` |
| `KAGANI_KIDNEY_SHOT` | `0, 1000` |
| `ELLRYS_IMMOLATE` | `8000, 21000` |
| `ELLRYS_SHADOWBOLT` | `3000u` |
| `ELLRYS_SEED_OF_CORRUPTION` | `1000, 10000` |
| `ELLRYS_CURSE_OF_AGONY` | `1000, 12000` |
| `ELLRYS_FEAR` | `8000, 23000` |
| `ELLRYS_DEATH_COIL` | `8000, 16000` |
| `ERAMAS_KNOCKDOWN` | `15000, 16000` |
| `ERAMAS_KICK` | `0, 1000` |
| `YAZZAI_POLYMORPH` | `12000, 22000` |
| `YAZZAI_FROST_NOVA` | `4000, 28000` |
| `YAZZAI_ICE_BLOCK` | `true` |
| `YAZZAI_BLIZZARD` | `7000, 8000` |
| `YAZZAI_ICE_LANCE` | `true` |
| `YAZZAI_CONE_OF_COLD` | `1000, 11000` |
| `YAZZAI_FROSTBOLT` | `0u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/magisters_terrace/boss_selin_fireheart.cpp`

SDName: Boss_Selin_Fireheart

ScriptNames: `boss_selin_fireheart`, `mob_fel_crystal`

| Spell token | Id |
|-------------|---:|
| `SPELL_DRAIN_LIFE` | 44294 |
| `SPELL_DRAIN_LIFE_H` | 46155 |
| `SPELL_FEL_EXPLOSION` | 44314 |
| `SPELL_DRAIN_MANA` | 46153 |
| `SPELL_FEL_CRYSTAL_DUMMY` | 44329 |
| `SPELL_MANA_RAGE_CHANNEL` | 44320 |
| `SPELL_DUAL_WEILD` | 42459 |
| `SPELL_INSTAKILL_SELF` | 29878 |

| Action | Timer / flag |
|--------|----------------|
| `SELIN_ACTION_FEL_EXPLOSION` | `2100u` |
| `SELIN_ACTION_DRAIN_LIFE` | `30000, 45000` |
| `SELIN_ACTION_DRAIN_MANA` | `10000u` |
| `SELIN_ACTION_DRAIN_MANA` | `true` |
| `SELIN_ACTION_DRAIN_CRYSTAL` | `15000, 25000` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/magisters_terrace/boss_vexallus.cpp`

SDName: Boss_Vexallus

ScriptNames: `boss_vexallus`, `mob_pure_energy`

| Token | Id |
|-------|---:|
| `NPC_PURE_ENERGY` | 24745 |

| Spell token | Id |
|-------------|---:|
| `SPELL_ENERGY_BOLT_PERIODIC` | 46156 |
| `SPELL_ENERGY_FEEDBACK_CHANNELED` | 44328 |
| `SPELL_ENERGY_FEEDBACK_DEBUFF` | 44335 |
| `SPELL_ENERGY_PASSIVE` | 44326 |
| `SPELL_ENERGY_BOLT` | 44342 |
| `SPELL_CHAIN_LIGHTNING` | 44318 |
| `SPELL_CHAIN_LIGHTNING_H` | 46380 |
| `SPELL_OVERLOAD` | 44352 |
| `SPELL_ARCANE_SHOCK` | 44319 |
| `SPELL_ARCANE_SHOCK_H` | 46381 |
| `SPELL_SUMMON_PURE_ENERGY` | 44322 |
| `SPELL_SUMMON_PURE_ENERGY1_H` | 46154 |
| `SPELL_SUMMON_PURE_ENERGY2_H` | 46159 |
| `SPELL_CLEAR_ENERGY_FEEDBACK` | 47108 |

| Action | Timer / flag |
|--------|----------------|
| `VEXALLUS_ACTION_CHAIN_LIGHTNING` | `8000, 16000` |
| `VEXALLUS_ACTION_SHOCK` | `25000, 30000` |
| `VEXALLUS_SUMMON_PURE_ENERGY` | `true` |
| `VEXALLUS_OVERLOAD` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/magisters_terrace/magisters_terrace.cpp`

SDName: Instance_Magisters_Terrace

ScriptNames: `instance_magisters_terrace`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/magisters_terrace/magisters_terraceScripts.cpp`

SDName: Magisters_Terrace

ScriptNames: `npc_kalecgos`, `event_go_scrying_orb`

| Token | Id |
|-------|---:|
| `NPC_KALECGOS` | 24848 |

| Spell token | Id |
|-------------|---:|
| `SPELL_CAMERA_SHAKE_MED` | 44762 |
| `SPELL_TRANSFORM_VISUAL` | 24085 |
| `SPELL_ORB_KILL_CREDIT` | 46307 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/magisters_terrace/magisters_terrace.h`

Encounter bits: `TYPE_SELIN`, `TYPE_VEXALLUS`, `TYPE_DELRISSA`, `TYPE_KAELTHAS`

| Token | Id |
|-------|---:|
| `NPC_SELIN_FIREHEART` | 24723 |
| `NPC_DELRISSA` | 24560 |
| `NPC_FEL_CRYSTAL` | 24722 |
| `NPC_KALECGOS_DRAGON` | 24844 |
| `NPC_KAELTHAS` | 24664 |
| `NPC_SCRYERS_BUNNY` | 25042 |
| `NPC_KAGANI` | 24557 |
| `NPC_ELLRYS` | 24558 |
| `NPC_ERAMAS` | 24554 |
| `NPC_YAZZAI` | 24561 |
| `NPC_SALARIS` | 24559 |
| `NPC_GARAXXAS` | 24555 |
| `NPC_APOKO` | 24553 |
| `NPC_ZELFAN` | 24556 |
| `NPC_SLIVER` | 24552 |
| `GO_VEXALLUS_DOOR` | 187896 |
| `GO_SELIN_DOOR` | 187979 |
| `GO_DELRISSA_DOOR` | 187770 |
| `GO_SELIN_ENCOUNTER_DOOR` | 188065 |
| `GO_KAEL_DOOR` | 188064 |
| `GO_ESCAPE_QUEL_DANAS` | 188173 |

| Spell token | Id |
|-------------|---:|
| `SPELL_FEL_CRYSTAL_VISUAL` | 44355 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

