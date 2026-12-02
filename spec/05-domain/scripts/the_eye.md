# The Eye

Map **550**. Source folder `scripts/outland/tempest_keep/the_eye`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `outland/tempest_keep/the_eye/boss_alar.cpp`

SDName: boss_alar

ScriptNames: `boss_alar`

| Token | Id |
|-------|---:|
| `NPC_FLAME_PATCH` | 20602 |

| Spell token | Id |
|-------------|---:|
| `SPELL_FLAME_BUFFET` | 34121 |
| `SPELL_FLAME_QUILLS` | 34229 |
| `SPELL_EMBER_BLAST` | 34341 |
| `SPELL_REBIRTH` | 34342 |
| `SPELL_CLEAR_ALL_DEBUFFS` | 34098 |
| `SPELL_FLIGHT_MODE` | 31514 |
| `SPELL_SUMMON_PHOENIX_ADDS_PRENERF` | 18814 |
| `SPELL_SUMMON_PHOENIX_ADDS` | 41824 |
| `SPELL_MELT_ARMOR` | 35410 |
| `SPELL_DIVE_BOMB_VISUAL` | 35367 |
| `SPELL_DIVE_BOMB` | 35181 |
| `SPELL_BOMB_REBIRTH` | 35369 |
| `SPELL_CHARGE` | 35412 |
| `SPELL_FLAME_RING` | 29218 |
| `SPELL_BERSERK` | 26662 |
| `SPELL_FLAME_PATCH` | 35380 |
| `SPELL_ASHTONGUE_RUSE` | 42090 |

| Action | Timer / flag |
|--------|----------------|
| `ALAR_PHASE_2` | `false` |
| `ALAR_BERSERK` | `true` |
| `ALAR_PLATFORM_MOVE` | `30000u` |
| `ALAR_BUFFET` | `500u` |
| `ALAR_DIVE_BOMB` | `true` |
| `ALAR_FLAME_PATCH` | `true` |
| `ALAR_MELT_ARMOR` | `true` |
| `ALAR_CHARGE` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/tempest_keep/the_eye/boss_astromancer.cpp`

SDName: Boss_Astromancer

ScriptNames: `boss_high_astromancer_solarian`, `mob_solarium_priest`

| Token | Id |
|-------|---:|
| `NPC_SOLARIUM_AGENT` | 18925 |
| `NPC_SOLARIUM_PRIEST` | 18806 |
| `NPC_ASTROMANCER_SOLARIAN_SPOTLIGHT` | 18928 |

| Spell token | Id |
|-------------|---:|
| `SPELL_ARCANE_MISSILES` | 33031 |
| `SPELL_WRATH_OF_THE_ASTROMANCER` | 42783 |
| `SPELL_WRATH_OF_THE_ASTROMANCER_DOT` | 42784 |
| `SPELL_BLINDING_LIGHT` | 33009 |
| `SPELL_PSYHIC_SCREAM` | 34322 |
| `SPELL_SOLARIAN_TRANSFORM` | 39117 |
| `SPELL_VOID_BOLT` | 39329 |
| `SPELL_MARK_OF_SOLARIAN` | 33023 |
| `SPELL_WOTA_MAIN_CAST` | 33040 |
| `SPELL_WOTA_ARCANE_DEBUFF` | 33044 |
| `SPELL_WOTA_DOT` | 33045 |
| `SPELL_WOTA_SEARCH` | 33048 |
| `SPELL_WOTA_JUMP` | 33049 |
| `SPELL_REMOVE_WOTA_OLD` | 33229 |
| `SPELL_ASTROMANCER_ADDS` | 33362 |
| `SPELL_ASTROMANCER_PRIEST` | 33367 |
| `SPELL_SPOTLIGHT` | 25824 |
| `SPELL_SOLARIUM_GREAT_HEAL` | 33387 |
| `SPELL_SOLARIUM_HOLY_SMITE` | 25054 |
| `SPELL_SOLARIUM_ARCANE_TORRENT` | 33390 |

| Action | Timer / flag |
|--------|----------------|
| `SOLARIAN_PHASE_2` | `true` |
| `SOLARIAN_SPLIT_PHASE` | `50000u` |
| `SOLARIAN_WRATH_OF_THE_ASTROMANCER` | `25000, 30000` |
| `SOLARIAN_ARCANE_MISSILES` | `0u` |
| `SOLARIAN_BLINDING_LIGHT` | `30000u` |
| `SOLARIAN_VOID_BOLT` | `true` |
| `SOLARIAN_FEAR` | `true` |
| `SOLARIAN_PRIEST_HEAL` | `9000u` |
| `SOLARIAN_PRIEST_ARCANE_TORRENT` | `15000u` |
| `SOLARIAN_PRIEST_HOLY_SMITE` | `1u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/tempest_keep/the_eye/boss_kaelthas.cpp`

SDName: Boss_Kaelthas

ScriptNames: `boss_kaelthas`, `boss_thaladred_the_darkener`, `boss_lord_sanguinar`, `boss_grand_astromancer_capernian`, `boss_master_engineer_telonicus`, `npc_nether_vapor`

| Token | Id |
|-------|---:|
| `NPC_FLAME_STRIKE_TRIGGER` | 21369 |
| `NPC_PHOENIX` | 21362 |
| `NPC_PHOENIX_EGG` | 21364 |
| `NPC_NETHER_VAPOR` | 21002 |

| Spell token | Id |
|-------------|---:|
| `SPELL_KAEL_PHASE_2` | 36709 |
| `SPELL_SUMMON_WEAPONS` | 36976 |
| `SPELL_SUMMON_WEAPONA` | 36958 |
| `SPELL_SUMMON_WEAPONB` | 36959 |
| `SPELL_SUMMON_WEAPONC` | 36960 |
| `SPELL_SUMMON_WEAPOND` | 36961 |
| `SPELL_SUMMON_WEAPONE` | 36962 |
| `SPELL_SUMMON_WEAPONF` | 36963 |
| `SPELL_SUMMON_WEAPONG` | 36964 |
| `SPELL_RESURRECTION` | 36450 |
| `SPELL_FIREBALL` | 36805 |
| `SPELL_PYROBLAST` | 36819 |
| `SPELL_FLAME_STRIKE` | 36735 |
| `SPELL_FLAME_STRIKE_DUMMY` | 36730 |
| `SPELL_ARCANE_DISRUPTION` | 36834 |
| `SPELL_SHOCK_BARRIER` | 36815 |
| `SPELL_PHOENIX_ANIMATION` | 36723 |
| `SPELL_MIND_CONTROL` | 36797 |
| `SPELL_MIND_CONTROL2` | 36798 |
| `SPELL_NETHERBEAM_EXPLODE` | 36089 |
| `SPELL_NETHERBEAM` | 36090 |
| `SPELL_KAEL_GAIN_POWER` | 36091 |
| `SPELL_EXPLODE` | 36092 |
| `SPELL_KAEL_STUN` | 36185 |
| `SPELL_KAEL_FULL_POWER` | 36187 |
| `SPELL_PURE_NETHER_BEAM1` | 36196 |
| `SPELL_PURE_NETHER_BEAM2` | 36197 |
| `SPELL_PURE_NETHER_BEAM3` | 36198 |
| `SPELL_PURE_NETHER_BEAM4` | 36201 |
| `SPELL_PURE_NETHER_BEAM5` | 36290 |
| `SPELL_PURE_NETHER_BEAM6` | 36291 |
| `SPELL_NETHERBEAM_GLOW1` | 36364 |
| `SPELL_NETHERBEAM_GLOW2` | 36370 |
| `SPELL_NETHERBEAM_GLOW3` | 36371 |
| `SPELL_EXPLODE_1` | 36354 |
| `SPELL_EXPLODE_2` | 36373 |
| `SPELL_EXPLODE_3` | 36375 |
| `SPELL_EXPLODE_4` | 36376 |
| `SPELL_FLOATING_DROWNED` | 36550 |
| `SPELL_GRAVITY_LAPSE` | 35941 |

| Action | Timer / flag |
|--------|----------------|
| `KAEL_ACTION_PHASE_5` | `true` |
| `KAEL_ACTION_PYROBLAST_SEQUENCE` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/tempest_keep/the_eye/boss_void_reaver.cpp`

SDName: Boss_Void_Reaver

ScriptNames: `boss_void_reaver`

| Spell token | Id |
|-------------|---:|
| `SPELL_POUNDING` | 34162 |
| `SPELL_ARCANE_ORB_MISSILE` | 34172 |
| `SPELL_KNOCK_AWAY` | 25778 |
| `SPELL_BERSERK` | 26662 |

| Action | Timer / flag |
|--------|----------------|
| `VOID_REAVER_BERSERK` | `uint32(10 * MINUTE * IN_MILLISECONDS)` |
| `VOID_REAVER_POUNDING` | `12000u` |
| `VOID_REAVER_ARCANE_ORB` | `3000u` |
| `VOID_REAVER_KNOCK_AWAY` | `30000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/tempest_keep/the_eye/the_eye.cpp`

SDName: Instance_The_Eye

ScriptNames: `instance_the_eye`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

