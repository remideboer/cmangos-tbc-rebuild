# Serpentshrine Cavern

Map **548**. Source folder `scripts/outland/coilfang_reservoir/serpent_shrine`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `outland/coilfang_reservoir/serpent_shrine/boss_fathomlord_karathress.cpp`

SDName: Boss_Fathomlord_Karathress

ScriptNames: `boss_fathomlord_karathress`, `boss_fathomguard_sharkkis`, `boss_fathomguard_tidalvess`, `boss_fathomguard_caribdis`, `npc_caribdis_cyclone`

| Token | Id |
|-------|---:|
| `NPC_CYCLONE` | 22104 |

| Spell token | Id |
|-------------|---:|
| `SPELL_CATACLYSMIC_BOLT` | 38441 |
| `SPELL_ENRAGE` | 24318 |
| `SPELL_SEAR_NOVA` | 38445 |
| `SPELL_BLESSING_OF_THE_TIDES` | 38449 |
| `SPELL_LEECHING_THROW` | 29436 |
| `SPELL_BESTIAL_WRATH` | 38371 |
| `SPELL_THE_BEAST_WITHIN` | 38373 |
| `SPELL_HURL_TRIDENT` | 38374 |
| `SPELL_MULTI_TOSS` | 38366 |
| `SPELL_SUMMON_FATHOM_LURKER` | 38433 |
| `SPELL_SUMMON_FATHOM_SPOREBAT` | 38431 |
| `SPELL_POWER_OF_SHARKKIS` | 38455 |
| `SPELL_SPAWN_WITH_STUN` | 39795 |
| `SPELL_FROST_SHOCK` | 38234 |
| `SPELL_SPITFIRE_TOTEM` | 38236 |
| `SPELL_POISON_CLEANSING_TOTEM` | 38306 |
| `SPELL_EARTHBIND_TOTEM` | 38304 |
| `SPELL_POWER_OF_TIDALVESS` | 38452 |
| `SPELL_WATER_BOLT_VOLLEY` | 38335 |
| `SPELL_TIDAL_SURGE` | 38358 |
| `SPELL_HEALING_WAVE` | 38330 |
| `SPELL_SUMMON_CYCLONE` | 38337 |
| `SPELL_POWER_OF_CARIBDIS` | 38451 |
| `SPELL_CYCLONE_WATER_VISUAL_1` | 38464 |
| `SPELL_CYCLONE_WATER_VISUAL_2` | 38497 |
| `SPELL_CYCLONE_PERIODIC` | 38516 |

| Action | Timer / flag |
|--------|----------------|
| `SHARKKIS_HURL_TRIDENT` | `2500u` |
| `SHARKKIS_LEECHING_THROW` | `20000u` |
| `SHARKKIS_THE_BEAST_WITHIN` | `30000u` |
| `SHARKKIS_MULTI_TOSS` | `7000, 11000` |
| `SHARKKIS_PET_SUMMON` | `10000u` |
| `TIDALVESS_TOTEM_SUMMON` | `20000, 22000` |
| `TIDALVESS_FROST_SHOCK` | `25000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/coilfang_reservoir/serpent_shrine/boss_hydross_the_unstable.cpp`

SDName: Boss_Hydross_The_Unstable

ScriptNames: `boss_hydross_the_unstable`, `npc_spawn_of_hydross`

| Token | Id |
|-------|---:|
| `NPC_PURE_SPAWN` | 22035 |
| `NPC_TAINTED_SPAWN` | 22036 |
| `NPC_PURIFIED_ELEMENTAL` | 21260 |
| `NPC_TAINTED_ELEMENTAL` | 21253 |
| `NPC_HYDROSS_THE_UNSTABLE` | 21216 |

| Spell token | Id |
|-------------|---:|
| `SPELL_WATER_TOMB` | 38235 |
| `SPELL_VILE_SLUDGE` | 38246 |
| `SPELL_CORRUPTION_SD` | 37961 |
| `SPELL_BERSERK` | 27680 |
| `SPELL_BLUE_BEAM` | 38015 |
| `SPELL_SUMMON_WATER_ELEMENTAL` | 36459 |
| `SPELL_ELEMENTAL_SPAWNIN` | 25035 |
| `SPELL_PURIFY_ELEMENTAL` | 36461 |
| `SPELL_CLEANSING_FIELD` | 37935 |
| `SPELL_LIST_CLEAN_INITIAL` | 2121601 |
| `SPELL_LIST_CORRUPT` | 2121602 |
| `SPELL_LIST_CLEAN_REPEAT` | 2121603 |

| Action | Timer / flag |
|--------|----------------|
| `HYDROSS_SWITCH` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/coilfang_reservoir/serpent_shrine/boss_lady_vashj.cpp`

SDName: Boss_Lady_Vashj

ScriptNames: `boss_lady_vashj`, `mob_enchanted_elemental`, `go_shield_generator`, `item_tainted_core`, `go_vashj_bridge`

| Token | Id |
|-------|---:|
| `NPC_ENCHANTED_ELEMENTAL` | 21958 |
| `NPC_TAINTED_ELEMENTAL` | 22009 |
| `NPC_COILFANG_STRIDER` | 22056 |
| `NPC_COILFANG_ELITE` | 22055 |
| `NPC_TOXIC_SPOREBAT` | 22140 |
| `NPC_OLD_WORLD_TRIGGER` | 15384 |
| `NPC_SPORE_DROP_TRIGGER` | 22207 |

| Spell token | Id |
|-------------|---:|
| `SPELL_MULTI_SHOT` | 38310 |
| `SPELL_SHOCK_BLAST` | 38509 |
| `SPELL_ENTANGLE` | 38316 |
| `SPELL_STATIC_CHARGE` | 38280 |
| `SPELL_FORKED_LIGHTNING` | 38145 |
| `SPELL_SHOOT` | 38295 |
| `SPELL_MAGIC_BARRIER` | 38112 |
| `SPELL_SURGE` | 38044 |
| `SPELL_SUMMON_TAINTED_ELEM` | 38139 |
| `SPELL_PERSUASION` | 38511 |
| `SPELL_PERSUASION_BONUS` | 38514 |
| `SPELL_WAVE_A` | 38019 |
| `SPELL_WAVE_C` | 38242 |
| `SPELL_WAVE_D` | 38244 |
| `SPELL_WAVE_B` | 38247 |
| `SPELL_WAVE_E_1` | 38489 |
| `SPELL_WAVE_E_2` | 38490 |
| `SPELL_WAVE_E_3` | 38492 |
| `SPELL_WAVE_E_4` | 38493 |
| `SPELL_PANIC_PERIODIC` | 38257 |
| `SPELL_SPORE_DROP` | 38571 |
| `SPELL_SPORE_DROP_EFFECT` | 38573 |
| `SPELL_TOXIC_SPORES_SUMMON` | 38574 |
| `SPELL_TOXIC_SPORES_DAMAGE` | 38575 |
| `SPELL_PARALYZE` | 38132 |
| `SPELL_THROW_KEY` | 38134 |
| `SPELL_REMOVE_TAINTED_CORES` | 39495 |
| `SPELL_VISUAL_KIT` | 6445 |

| Action | Timer / flag |
|--------|----------------|
| `VASHJ_ACTION_PHASE_2` | `true` |
| `VASHJ_ACTION_PERSUASION` | `true` |
| `VASHJ_ACTION_SHOCK_BLAST` | `1000, 60000` |
| `VASHJ_ACTION_STATIC_CHARGE` | `10000, 25000` |
| `VASHJ_ACTION_ENTANGLE` | `30000u` |
| `VASHJ_ACTION_SHOOT` | `2000u` |
| `VASHJ_ACTION_FORKED_LIGHTNING` | `true` |
| `VASHJ_ACTION_MELEE_MODE` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/coilfang_reservoir/serpent_shrine/boss_leotheras_the_blind.cpp`

SDName: Boss_Leotheras_The_Blind

ScriptNames: `boss_leotheras_the_blind`, `npc_inner_demon`

| Token | Id |
|-------|---:|
| `NPC_INNER_DEMON` | 21857 |
| `NPC_SHADOW_LEO` | 21875 |

| Spell token | Id |
|-------------|---:|
| `SPELL_BERSERK` | 27680 |
| `SPELL_WHIRLWIND` | 37640 |
| `SPELL_WHIRLWIND_PROC` | 37641 |
| `SPELL_CHAOS_BLAST` | 37674 |
| `SPELL_INSIDIOUS_WHISPER` | 37676 |
| `SPELL_WHISPER_CLEAR` | 37922 |
| `SPELL_CONS_MADNESS` | 37749 |
| `SPELL_CLR_CONS_MADNESS` | 37750 |
| `SPELL_METAMORPHOSIS` | 37673 |
| `SPELL_SUMMON_PHANTOM` | 37545 |
| `SPELL_SUMMON_INNER_DEMON` | 37735 |
| `SPELL_SUMMON_SHADOW` | 37781 |
| `SPELL_SHADOW_BOLT` | 39309 |
| `SPELL_DEMON_LINK` | 37716 |

| Action | Timer / flag |
|--------|----------------|
| `LEOTHERAS_PHASE_2` | `true` |
| `LEOTHERAS_METAMORPHOSIS` | `65000u` |
| `LEOTHERAS_WHIRLWIND` | `15000, 18000` |
| `LEOTHERAS_METAMORPHOSIS` | `60000u` |
| `LEOTHERAS_WHIRLWIND` | `18000u` |
| `LEOTHERAS_ENRAGE` | `uint32(10 * MINUTE * IN_MILLISECONDS)` |
| `LEOTHERAS_CHAOS_BLAST` | `true` |
| `LEOTHERAS_INSIDIOUS_WHISPER` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/coilfang_reservoir/serpent_shrine/boss_morogrim_tidewalker.cpp`

SDName: Boss_Morogrim_Tidewalker

ScriptNames: `boss_morogrim_tidewalker`, `mob_water_globule`

| Token | Id |
|-------|---:|
| `NPC_WATER_GLOBULE` | 21913 |
| `NPC_TIDEWALKER_LURKER` | 21920 |

| Spell token | Id |
|-------------|---:|
| `SPELL_DOUBLE_ATTACK` | 18943 |
| `SPELL_TIDAL_WAVE` | 37730 |
| `SPELL_EARTHQUAKE` | 37764 |
| `SPELL_WATERY_GRAVE` | 38028 |
| `SPELL_WATERY_GRAVE_TELEPORT_1` | 37850 |
| `SPELL_WATERY_GRAVE_TELEPORT_2` | 38023 |
| `SPELL_WATERY_GRAVE_TELEPORT_3` | 38024 |
| `SPELL_WATERY_GRAVE_TELEPORT_4` | 38025 |
| `SPELL_SUMMON_MURLOC_A1` | 37766 |
| `SPELL_SUMMON_MURLOC_A2` | 37923 |
| `SPELL_SUMMON_MURLOC_A3` | 37925 |
| `SPELL_SUMMON_MURLOC_A4` | 37926 |
| `SPELL_SUMMON_MURLOC_A5` | 37927 |
| `SPELL_SUMMON_MURLOC_A6` | 39813 |
| `SPELL_SUMMON_MURLOC_A7` | 39814 |
| `SPELL_SUMMON_MURLOC_A8` | 39815 |
| `SPELL_SUMMON_MURLOC_A9` | 39816 |
| `SPELL_SUMMON_MURLOC_A10` | 39817 |
| `SPELL_SUMMON_MURLOC_B1` | 37927 |
| `SPELL_SUMMON_MURLOC_B2` | 37928 |
| `SPELL_SUMMON_MURLOC_B3` | 37929 |
| `SPELL_SUMMON_MURLOC_B4` | 37931 |
| `SPELL_SUMMON_MURLOC_B5` | 37932 |
| `SPELL_SUMMON_MURLOC_B6` | 39818 |
| `SPELL_SUMMON_MURLOC_B7` | 39819 |
| `SPELL_SUMMON_MURLOC_B8` | 39820 |
| `SPELL_SUMMON_MURLOC_B9` | 39821 |
| `SPELL_SUMMON_MURLOC_B10` | 39822 |
| `SPELL_SUMMON_GLOBULE_1` | 37854 |
| `SPELL_SUMMON_GLOBULE_2` | 37858 |
| `SPELL_SUMMON_GLOBULE_3` | 37860 |
| `SPELL_SUMMON_GLOBULE_4` | 37861 |
| `SPELL_SUMMON_WATER_GLOBULES` | 37866 |
| `SPELL_WATER_GLOBULE_EXPLODE` | 37871 |
| `SPELL_WATER_GLOBULE_NEW_TARGET` | 39848 |

| Action | Timer / flag |
|--------|----------------|
| `MOROGRIM_PHASE_2` | `true` |
| `MOROGRIM_EARTHQUAKE` | `40000u` |
| `MOROGRIM_TIDAL_WAVE` | `10000, 15000` |
| `MOROGRIM_WATERY_GRAVE` | `30000u` |
| `MOROGRIM_WATER_GLOBULES` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/coilfang_reservoir/serpent_shrine/boss_the_lurker_below.cpp`

SDName: boss_the_lurker_below

ScriptNames: `boss_the_lurker_below`, `go_strange_pool`

| Token | Id |
|-------|---:|
| `NPC_COILFANG_AMBUSHER` | 21865 |
| `NPC_COILFANG_GUARDIAN` | 21873 |

| Spell token | Id |
|-------------|---:|
| `SPELL_WHIRL` | 37660 |
| `SPELL_GEYSER` | 37478 |
| `SPELL_SPOUT` | 37431 |
| `SPELL_SPOUT_LEFT` | 37429 |
| `SPELL_SPOUT_RIGHT` | 37430 |
| `SPELL_SPOUT_DAMAGE` | 37433 |
| `SPELL_WATERBOLT` | 37138 |
| `SPELL_SUBMERGE` | 28819 |
| `SPELL_CLEAR_ALL_DEBUFFS` | 34098 |

| Action | Timer / flag |
|--------|----------------|
| `LURKER_SUBMERGE_PHASE` | `90000u` |
| `LURKER_SPOUT` | `42000u` |
| `LURKER_WHIRL` | `18000u` |
| `LURKER_GEYSER` | `50000u` |
| `LURKER_WATERBOLT` | `2000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/coilfang_reservoir/serpent_shrine/serpent_shrine.cpp`

SDName: Instance_Serpent_Shrine

ScriptNames: `npc_serpentshrine_parasite`, `go_ssc_boss_consoles`, `instance_serpent_shrine`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/coilfang_reservoir/serpent_shrine/serpent_shrine.h`

Encounter bits: `TYPE_HYDROSS_EVENT`, `TYPE_KARATHRESS_EVENT`, `TYPE_LADYVASHJ_EVENT`, `TYPE_LEOTHERAS_EVENT`, `TYPE_MOROGRIM_EVENT`, `TYPE_THELURKER_EVENT`, `TYPE_COMBAT_MAX`, `TYPE_LEOTHERAS_EVENT_DEMONS`

| Token | Id |
|-------|---:|
| `NPC_KARATHRESS` | 21214 |
| `NPC_CARIBDIS` | 21964 |
| `NPC_SHARKKIS` | 21966 |
| `NPC_TIDALVESS` | 21965 |
| `NPC_LEOTHERAS` | 21215 |
| `NPC_LADYVASHJ` | 21212 |
| `NPC_GREYHEART_SPELLBINDER` | 21806 |
| `NPC_HYDROSS_BEAM_HELPER` | 21933 |
| `NPC_SHIELD_GENERATOR` | 19870 |
| `NPC_TINY_TRIGGER` | 21987 |
| `NPC_WORLD_TRIGGER` | 21252 |
| `NPC_SEER_OLUM` | 22820 |
| `NPC_LURKER_BELOW` | 21217 |
| `NPC_COILFANG_PRIESTESS` | 21220 |
| `NPC_COILFANG_SHATTERER` | 21301 |
| `NPC_VASHJIR_HONOR_GUARD` | 21218 |
| `NPC_GREYHEART_TECHNICIAN` | 21263 |
| `NPC_COILFANG_FRENZY_CORPSE` | 21689 |
| `GO_SHIELD_GENERATOR_1` | 185051 |
| `GO_SHIELD_GENERATOR_2` | 185052 |
| `GO_SHIELD_GENERATOR_3` | 185053 |
| `GO_SHIELD_GENERATOR_4` | 185054 |
| `GO_CONSOLE_HYDROSS` | 185117 |
| `GO_CONSOLE_LURKER` | 185118 |
| `GO_CONSOLE_LEOTHERAS` | 185115 |

| Spell token | Id |
|-------------|---:|
| `SPELL_LEOTHERAS_BANISH` | 37546 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

