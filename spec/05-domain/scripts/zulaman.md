# Zul'Aman

Map **568**. Source folder `scripts/eastern_kingdoms/zulaman`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `eastern_kingdoms/zulaman/boss_akilzon.cpp`

SDName: Boss_Akilzon

ScriptNames: `boss_akilzon`, `mob_soaring_eagle`

| Token | Id |
|-------|---:|
| `NPC_SOARING_EAGLE` | 24858 |

| Spell token | Id |
|-------------|---:|
| `SPELL_STATIC_DISRUPTION` | 43622 |
| `SPELL_CALL_LIGHTNING` | 43661 |
| `SPELL_GUST_OF_WIND` | 43621 |
| `SPELL_ELECTRICAL_STORM` | 43648 |
| `SPELL_BERSERK` | 45078 |
| `SPELL_EAGLE_SWOOP` | 44732 |

| Action | Timer / flag |
|--------|----------------|
| `AKILZON_ACTION_BERSERK` | `uint32(10 * MINUTE * IN_MILLISECONDS)` |
| `AKILZON_ACTION_STATIC_DISRUPT` | `7000, 14000` |
| `AKILZON_ACTION_CALL_LIGHTNING` | `15000, 25000` |
| `AKILZON_ACTION_GUST_OF_WIND` | `20000, 30000` |
| `AKILZON_ACTION_STORM_WEATHER` | `42000u` |
| `AKILZON_ACTION_STORM` | `true` |
| `AKILZON_ACTION_SUMMON_EAGLE` | `62000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/zulaman/boss_halazzi.cpp`

SDName: Boss_Halazzi

ScriptNames: `boss_halazzi`, `boss_spirit_lynx`, `npc_corrupted_lightning_totem`

| Token | Id |
|-------|---:|
| `NPC_HALAZZI_TROLL` | 24144 |
| `NPC_SPIRIT_LYNX` | 24143 |

| Spell token | Id |
|-------------|---:|
| `SPELL_BERSERK` | 45078 |
| `SPELL_TRANSFORM_TO_ORIGINAL` | 43311 |
| `SPELL_SABER_LASH` | 43267 |
| `SPELL_FRENZY` | 43139 |
| `SPELL_HALAZZI_TRANSFORM_SUMMON` | 43143 |
| `SPELL_TRANSFIGURE_TO_TROLL` | 43142 |
| `SPELL_TRANSFIGURE_TRANSFORM` | 43573 |
| `SPELL_TRANSFORM_TO_LYNX_75` | 43145 |
| `SPELL_TRANSFORM_TO_LYNX_50` | 43271 |
| `SPELL_TRANSFORM_TO_LYNX_25` | 43272 |
| `SPELL_HALAZZI_TRANSFORM_DUMMY` | 43615 |
| `SPELL_FLAMESHOCK` | 43303 |
| `SPELL_EARTHSHOCK` | 43305 |
| `SPELL_LIGHTNING_TOTEM` | 43302 |
| `SPELL_LIGHTNING` | 43301 |
| `SPELL_LYNX_FRENZY` | 43290 |
| `SPELL_SHRED_ARMOR` | 43243 |

| Action | Timer / flag |
|--------|----------------|
| `HALAZZI_ACTION_BERSERK` | `uint32(10 * MINUTE * IN_MILLISECONDS)` |
| `HALAZZI_ACTION_TRANSFORM` | `true` |
| `HALAZZI_ACTION_FRENZY` | `16000u` |
| `HALAZZI_ACTION_SABER_LASH` | `20000u` |
| `HALAZZI_ACTION_SHOCK` | `true` |
| `HALAZZI_ACTION_TOTEM` | `true` |
| `LYNX_ACTION_UNIFICATION` | `true` |
| `LYNX_ACTION_FRENZY` | `10000, 20000` |
| `LYNX_ACTION_SHRED_ARMOR` | `4000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/zulaman/boss_janalai.cpp`

SDName: Boss_Janalai

ScriptNames: `boss_janalai`, `npc_amanishi_hatcher`

| Token | Id |
|-------|---:|
| `NPC_FIRE_BOMB` | 23920 |
| `NPC_AMANI_HATCHER_1` | 23818 |
| `NPC_AMANI_HATCHER_2` | 24504 |

| Spell token | Id |
|-------------|---:|
| `SPELL_FLAME_BREATH` | 43140 |
| `SPELL_HATCH_ALL_EGGS` | 43144 |
| `SPELL_TELEPORT_TO_CENTER` | 43098 |
| `SPELL_SUMMON_ALL_PLAYERS` | 43096 |
| `SPELL_ENRAGE` | 44779 |
| `SPELL_BERSERK` | 47008 |
| `SPELL_SUMMON_HATCHER_1` | 43962 |
| `SPELL_SUMMON_HATCHER_2` | 45340 |
| `SPELL_FIRE_BOMB_CHANNEL` | 42621 |
| `SPELL_FIRE_BOMB_THROW` | 42628 |
| `SPELL_FIRE_BOMB_EXPLODE` | 42631 |
| `SPELL_HATCH_EGG_1` | 43734 |
| `SPELL_HATCH_EGG_2` | 42471 |
| `SPELL_FIRE_WALL` | 43113 |
| `SPELL_SUMMON_DRAGONHAWK` | 42493 |

| Action | Timer / flag |
|--------|----------------|
| `JANALAI_ACTION_BERSERK` | `uint32(10 * MINUTE * IN_MILLISECONDS)` |
| `JANALAI_ACTION_ENRAGE_HP` | `true` |
| `JANALAI_ACTION_ENRAGE_TIMER` | `uint32(5 * MINUTE * IN_MILLISECONDS)` |
| `JANALAI_ACTION_HATCH_ALL_EGGS` | `true` |
| `JANALAI_ACTION_SUMMON_HATCHER` | `10000u` |
| `JANALAI_ACTION_FIRE_BOMBS` | `55000u` |
| `JANALAI_ACTION_FIRE_BREATH` | `8000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/zulaman/boss_malacrass.cpp`

SDName: Boss_Malacrass

ScriptNames: `boss_malacrass`

| Spell token | Id |
|-------------|---:|
| `SPELL_SPIRIT_BOLTS` | 43383 |
| `SPELL_SIPHON_SOUL_DUMMY` | 43498 |
| `SPELL_SIPHON_SOUL` | 43501 |
| `SPELL_DRAIN_POWER` | 44131 |
| `SPELL_DK_DEATH_AND_DECAY` | 61603 |
| `SPELL_DK_PLAGUE_STRIKE` | 61600 |
| `SPELL_DK_MARK_OF_BLOOD` | 61606 |
| `SPELL_DR_THORNS` | 43420 |
| `SPELL_DR_LIFEBLOOM` | 43421 |
| `SPELL_DR_MOONFIRE` | 43545 |
| `SPELL_HU_EXPLOSIVE_TRAP` | 43444 |
| `SPELL_HU_FREEZING_TRAP` | 43447 |
| `SPELL_HU_SNAKE_TRAP` | 43449 |
| `SPELL_MG_FROST_NOVA` | 43426 |
| `SPELL_MG_ICE_LANCE` | 43427 |
| `SPELL_MG_FROSTBOLT` | 43428 |
| `SPELL_PA_CONSECRATION` | 43429 |
| `SPELL_PA_AVENGING_WRATH` | 43430 |
| `SPELL_PA_HOLY_LIGHT` | 43451 |
| `SPELL_PR_HEAL` | 41372 |
| `SPELL_PR_PSYCHIC_SCREAM` | 43432 |
| `SPELL_PR_MIND_CONTROL` | 43550 |
| `SPELL_RO_WOUND_POISON` | 39665 |
| `SPELL_RO_BLIND` | 43433 |
| `SPELL_RO_SLICE_DICE` | 43547 |
| `SPELL_SH_CHAIN_LIGHT` | 43435 |
| `SPELL_SH_FIRE_NOVA` | 43436 |
| `SPELL_SH_HEALING_WAVE` | 43548 |
| `SPELL_WL_CURSE_OF_DOOM` | 43439 |
| `SPELL_WL_RAIN_OF_FIRE` | 43440 |
| `SPELL_WL_UNSTABLE_AFFL` | 35183 |
| `SPELL_WR_MORTAL_STRIKE` | 43441 |
| `SPELL_WR_WHIRLWIND` | 43442 |
| `SPELL_WR_SPELL_REFLECT` | 43443 |

| Action | Timer / flag |
|--------|----------------|
| `MALACRASS_SPIRIT_BOLTS` | `30000u` |
| `MALACRASS_DRAIN_POWER_ENABLE` | `true` |
| `MALACRASS_DRAIN_POWER` | `true` |
| `MALACRASS_SIPHON_SOUL` | `true` |
| `MALACRASS_PLAYER_ABILITY_1` | `true` |
| `MALACRASS_PLAYER_ABILITY_2` | `true` |
| `MALACRASS_PLAYER_ABILITY_3` | `true` |
| `MALACRASS_PLAYER_ABILITY_4` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/zulaman/boss_nalorakk.cpp`

SDName: Boss_Nalorakk

ScriptNames: `boss_nalorakk`

| Spell token | Id |
|-------------|---:|
| `SPELL_BERSERK` | 45078 |
| `SPELL_BRUTAL_SWIPE` | 42384 |
| `SPELL_MANGLE` | 42389 |
| `SPELL_SURGE` | 42402 |
| `SPELL_SURGE_MELEE_SUPPRESS` | 44960 |
| `SPELL_BEAR_SHAPE` | 42377 |
| `SPELL_LACERATING_SLASH` | 42395 |
| `SPELL_REND_FLESH` | 42397 |
| `SPELL_DEAFENING_ROAR` | 42398 |

| Action | Timer / flag |
|--------|----------------|
| `NALORAKK_ACTION_BERSERK` | `uint32(10 * MINUTE * IN_MILLISECONDS)` |
| `NALORAKK_ACTION_BEAR_SHAPE` | `45000u` |
| `NALORAKK_ACTION_SWIPE` | `12000u` |
| `NALORAKK_ACTION_MANGLE` | `15000u` |
| `NALORAKK_ACTION_SURGE` | `20000u` |
| `NALORAKK_ACTION_SLASH` | `true` |
| `NALORAKK_ACTION_REND` | `true` |
| `NALORAKK_ACTION_ROAR` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/zulaman/boss_zuljin.cpp`

SDName: Boss_Zuljin

ScriptNames: `boss_zuljin`, `npc_feather_vortex`

| Token | Id |
|-------|---:|
| `NPC_FEATHER_VORTEX` | 24136 |
| `NPC_COLUMN_OF_FIRE` | 24187 |

| Spell token | Id |
|-------------|---:|
| `SPELL_WHIRLWIND` | 17207 |
| `SPELL_GRIEVOUS_THROW` | 43093 |
| `SPELL_CREEPING_PARALYSIS` | 43095 |
| `SPELL_OVERPOWER` | 43456 |
| `SPELL_ENERGY_STORM` | 43983 |
| `SPELL_SUMMON_CYCLONE` | 43112 |
| `SPELL_CYCLONE_VISUAL` | 43119 |
| `SPELL_CYCLONE_PASSIVE` | 43120 |
| `SPELL_CYCLONE` | 43121 |
| `SPELL_BALL_OF_ENERGY` | 43457 |
| `SPELL_DREAM_FOG` | 24780 |
| `SPELL_CLAW_RAGE` | 42583 |
| `SPELL_CLAW_RAGE_TRIGGER` | 43149 |
| `SPELL_LYNX_RUSH` | 43152 |
| `SPELL_LYNX_RUSH_CHARGE` | 43153 |
| `SPELL_FLAME_WHIRL` | 43213 |
| `SPELL_FLAME_BREATH` | 43215 |
| `SPELL_SUMMON_PILLAR` | 43216 |
| `SPELL_PILLAR_TRIGGER` | 43218 |
| `SPELL_BIRTH` | 40031 |
| `SPELL_SPIRIT_DRAINED` | 42520 |
| `SPELL_SPIRIT_DRAIN` | 42542 |
| `SPELL_SHAPE_OF_THE_BEAR` | 42594 |
| `SPELL_SHAPE_OF_THE_EAGLE` | 42606 |
| `SPELL_SHAPE_OF_THE_LYNX` | 42607 |
| `SPELL_SHAPE_OF_THE_DRAGONHAWK` | 42608 |
| `SPELL_BERSERK` | 45078 |
| `SPELL_COSMETIC_INCINERATE_BLUE` | 42567 |

| Action | Timer / flag |
|--------|----------------|
| `ZULJIN_ACTION_LYNX_RUSH_RE_CHARGE` | `false` |
| `ZULJIN_ACTION_PHASE_TRANSITION` | `true` |
| `ZULJIN_ACTION_WHIRLWIND` | `7000u` |
| `ZULJIN_ACTION_GRIEVOUS_THROW` | `8000u` |
| `ZULJIN_ACTION_PARALYSIS` | `true` |
| `ZULJIN_ACTION_OVERPOWER` | `true` |
| `ZULJIN_ACTION_CLAW_RAGE` | `true` |
| `ZULJIN_ACTION_LYNX_RUSH` | `true` |
| `ZULJIN_ACTION_FLAME_WHIRL` | `true` |
| `ZULJIN_ACTION_SUMMON_PILLAR` | `true` |
| `ZULJIN_ACTION_FLAME_BREATH` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/zulaman/zulaman.cpp`

SDName: Instance_Zulaman

ScriptNames: `instance_zulaman`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/zulaman/zulamanScripts.cpp`

SDName: Zulaman

ScriptNames: `npc_forest_frog`, `npc_harrison_jones_za`, `event_ritual_of_power`, `npc_amanishi_lookout`, `npc_amanishi_tempest`, `npc_harkor`, `npc_tanzar`, `npc_kraz`, `npc_ashli`, `npc_amanishi_scout`, `go_wooden_door`, `npc_eagle_trash_aggro_trigger`

| Token | Id |
|-------|---:|
| `NPC_FOREST_FROG` | 24396 |
| `NPC_MANNUTH` | 24397 |
| `NPC_DEEZ` | 24403 |
| `NPC_GALATHRYN` | 24404 |
| `NPC_ADARRAH` | 24405 |
| `NPC_FUDGERICK` | 24406 |
| `NPC_DARWEN` | 24407 |
| `NPC_GUNTER` | 24408 |
| `NPC_KYREN` | 24409 |
| `NPC_MITZI` | 24445 |
| `NPC_CHRISTIAN` | 24448 |
| `NPC_BRENNAN` | 24453 |
| `NPC_HOLLEE` | 24455 |
| `NPC_TEXT_ID_KRAZ_DONE` | 11602 |
| `NPC_TEXT_ID_KRAZ_DONE2` | 11604 |

| Spell token | Id |
|-------------|---:|
| `SPELL_REMOVE_AMANI_CURSE` | 43732 |
| `SPELL_PUSH_MOJO` | 43923 |
| `SPELL_SUMMON_AMANI_CHARM_1` | 43756 |
| `SPELL_SUMMON_AMANI_CHARM_2` | 43824 |
| `SPELL_SUMMON_AMANI_CHARM_3` | 43825 |
| `SPELL_SUMMON_AMANI_CHARM_4` | 43826 |
| `SPELL_SUMMON_AMANI_CHARM_5` | 43835 |
| `SPELL_SUMMON_MONEY_BAG` | 43774 |
| `SPELL_STEALTH` | 34189 |
| `SPELL_BANGING_THE_GONG` | 45225 |
| `SPELL_SPEAR_THROW` | 43647 |
| `SPELL_THUNDERCLAP` | 44033 |
| `SPELL_SUMMON_WARRIOR` | 43486 |
| `SPELL_SUMMON_EAGLE` | 43487 |
| `SPELL_CRATE_BURST` | 43255 |
| `SPELL_EXPLOSIVE_CHARGE` | 43418 |
| `SPELL_ASHLIS_FIREBALL` | 43515 |
| `SPELL_ASHLIS_FIREBALL_01` | 43520 |
| `SPELL_ASHLIS_FIREBALL_02` | 43525 |
| `SPELL_ALERT_DRUMS` | 42177 |
| `SPELL_SHOOT` | 16496 |
| `SPELL_MULTI_SHOT` | 43205 |
| `SPELL_SUMMON_AMANISHI_SENTRIES` | 42179 |
| `SPELL_CALL_OF_THE_BEAST` | 43360 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/zulaman/zulaman.h`

Encounter bits: `TYPE_EVENT_RUN`, `TYPE_AKILZON`, `TYPE_NALORAKK`, `TYPE_JANALAI`, `TYPE_HALAZZI`, `TYPE_MALACRASS`, `TYPE_ZULJIN`, `TYPE_RUN_EVENT_TIME`, `TYPE_TANZAR`, `TYPE_KRAZ`, `TYPE_ASHLI`, `TYPE_HARKOR`, `TYPE_AKILZON_GAUNTLET`, `TYPE_RAND_VENDOR_1`, `TYPE_RAND_VENDOR_2`

| Token | Id |
|-------|---:|
| `NPC_AKILZON` | 23574 |
| `NPC_NALORAKK` | 23576 |
| `NPC_JANALAI` | 23578 |
| `NPC_HALAZZI` | 23577 |
| `NPC_MALACRASS` | 24239 |
| `NPC_ZULJIN` | 23863 |
| `NPC_MEDICINE_MAN` | 23581 |
| `NPC_TRIBES_MAN` | 23582 |
| `NPC_AXETHROWER` | 23542 |
| `NPC_WARBRINGER` | 23580 |
| `NPC_TEMPEST` | 24549 |
| `NPC_LOOKOUT` | 24175 |
| `NPC_PROTECTOR` | 24180 |
| `NPC_WIND_WALKER` | 24179 |
| `NPC_HATCHLING` | 23598 |
| `NPC_DRAGONHAWK_EGG` | 23817 |
| `NPC_WORLD_TRIGGER_NOT_IMMUNE_PC` | 21252 |
| `NPC_ALYSON` | 24240 |
| `NPC_THURG` | 24241 |
| `NPC_SLITHER` | 24242 |
| `NPC_RADAAN` | 24243 |
| `NPC_GAZAKROTH` | 24244 |
| `NPC_FENSTALKER` | 24245 |
| `NPC_DARKHEART` | 24246 |
| `NPC_KORAGG` | 24247 |

| Spell token | Id |
|-------------|---:|
| `SPELL_ZULAMAN_OBJECT_VISUAL` | 45222 |
| `SPELL_RETURN_TO_SPIRIT_REALM` | 44035 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

