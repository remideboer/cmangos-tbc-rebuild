# Blackwing Lair

Map **469**. Source folder `scripts/eastern_kingdoms/blackwing_lair`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `eastern_kingdoms/blackwing_lair/blackwing_lair.cpp`

SDName: Instance_Blackwing_Lair

ScriptNames: `instance_blackwing_lair`, `go_suppression`, `event_weekly_chromatic_selection`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/blackwing_lair/boss_broodlord_lashlayer.cpp`

SDName: Boss_Broodlord_Lashlayer

ScriptNames: `boss_broodlord`

| Spell token | Id |
|-------------|---:|
| `SPELL_CLEAVE` | 15284 |
| `SPELL_KNOCK_AWAY` | 18670 |
| `SPELL_BLAST_WAVE` | 23331 |
| `SPELL_MORTAL_STRIKE` | 24573 |

| Action | Timer / flag |
|--------|----------------|
| `BROODLORD_CLEAVE` | `8000u` |
| `BROODLORD_KNOCK_AWAY` | `12000u` |
| `BROODLORD_BLAST_WAVE` | `20000u` |
| `BROODLORD_MORTAL_STRIKE` | `30000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/blackwing_lair/boss_chromaggus.cpp`

SDName: Boss_Chromaggus

ScriptNames: `boss_chromaggus`

| Spell token | Id |
|-------------|---:|
| `SPELL_BREATH_SELECTION` | 23195 |
| `SPELL_BROOD_AFFLICTION` | 23173 |
| `SPELL_ELEMENTAL_SHIELD_BWL` | 22276 |
| `SPELL_FRENZY` | 23128 |
| `SPELL_ENRAGE` | 23537 |

| Action | Timer / flag |
|--------|----------------|
| `CHROMAGGUS_ENRAGE` | `true` |
| `CHROMAGGUS_ELEMENTAL_SHIELD` | `0u` |
| `CHROMAGGUS_BREATH_LEFT` | `30000u` |
| `CHROMAGGUS_BREATH_RIGHT` | `60000u` |
| `CHROMAGGUS_BROOD_AFFLICTION` | `uint32(7 * IN_MILLISECONDS)` |
| `CHROMAGGUS_FRENZY` | `15000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/blackwing_lair/boss_ebonroc.cpp`

SDName: Boss_Ebonroc

ScriptNames: `boss_ebonroc`

| Spell token | Id |
|-------------|---:|
| `SPELL_SHADOW_FLAME` | 22539 |
| `SPELL_WING_BUFFET` | 23339 |
| `SPELL_SHADOW_OF_EBONROC` | 23340 |
| `SPELL_THRASH` | 3391 |

| Action | Timer / flag |
|--------|----------------|
| `EBONROC_SHADOW_OF_EBONROC` | `45000u` |
| `EBONROC_SHADOW_FLAME` | `uint32(18 * IN_MILLISECONDS)` |
| `EBONROC_WING_BUFFET` | `uint32(30 * IN_MILLISECONDS)` |
| `EBONROC_THRASH` | `uint32(6 * IN_MILLISECONDS)` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/blackwing_lair/boss_firemaw.cpp`

SDName: Boss_Firemaw

ScriptNames: `boss_firemaw`

| Spell token | Id |
|-------------|---:|
| `SPELL_SHADOW_FLAME` | 22539 |
| `SPELL_WING_BUFFET` | 23339 |
| `SPELL_FLAME_BUFFET` | 23341 |
| `SPELL_THRASH` | 3391 |

| Action | Timer / flag |
|--------|----------------|
| `FIREMAW_SHADOW_FLAME` | `uint32(18 * IN_MILLISECONDS)` |
| `FIREMAW_WING_BUFFET` | `uint32(30 * IN_MILLISECONDS)` |
| `FIREMAW_FLAME_BUFFET` | `5000u` |
| `FIREMAW_THRASH` | `uint32(6 * IN_MILLISECONDS)` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/blackwing_lair/boss_flamegor.cpp`

SDName: Boss_Flamegor

ScriptNames: `boss_flamegor`

| Spell token | Id |
|-------------|---:|
| `SPELL_SHADOW_FLAME` | 22539 |
| `SPELL_WING_BUFFET` | 23339 |
| `SPELL_FRENZY` | 23342 |
| `SPELL_THRASH` | 3391 |

| Action | Timer / flag |
|--------|----------------|
| `FLAMEGOR_FRENZY` | `10000u` |
| `FLAMEGOR_SHADOW_FLAME` | `uint32(18 * IN_MILLISECONDS)` |
| `FLAMEGOR_WING_BUFFET` | `uint32(30 * IN_MILLISECONDS)` |
| `FLAMEGOR_THRASH` | `uint32(6 * IN_MILLISECONDS)` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/blackwing_lair/boss_nefarian.cpp`

SDName: Boss_Nefarian

ScriptNames: `boss_nefarian`

| Token | Id |
|-------|---:|
| `NPC_BONE_CONSTRUCT` | 14605 |

| Spell token | Id |
|-------------|---:|
| `SPELL_SHADOW_FLAME_PASSIVE` | 22992 |
| `SPELL_SHADOWFLAME` | 22539 |
| `SPELL_BELLOWING_ROAR` | 22686 |
| `SPELL_VEIL_OF_SHADOW` | 22687 |
| `SPELL_CLEAVE` | 19983 |
| `SPELL_TAIL_LASH` | 23364 |
| `SPELL_RAISE_DRAKONID` | 23362 |
| `SPELL_DOUBLE_ATTACK` | 19818 |
| `SPELL_SPEED_BURST` | 25184 |
| `SPELL_MAGE` | 23410 |
| `SPELL_WARRIOR` | 23397 |
| `SPELL_DRUID` | 23398 |
| `SPELL_PRIEST` | 23401 |
| `SPELL_PALADIN` | 23418 |
| `SPELL_SHAMAN` | 23425 |
| `SPELL_WARLOCK` | 23427 |
| `SPELL_HUNTER` | 23436 |
| `SPELL_ROGUE` | 23414 |

| Action | Timer / flag |
|--------|----------------|
| `NEFARIAN_PHASE_3` | `true` |
| `NEFARIAN_LOW_HP_YELL` | `true` |
| `NEFARIAN_SHADOW_FLAME` | `true` |
| `NEFARIAN_BELLOWING_ROAR` | `true` |
| `NEFARIAN_VEIL_OF_SHADOW` | `true` |
| `NEFARIAN_CLEAVE` | `true` |
| `NEFARIAN_TAIL_LASH` | `true` |
| `NEFARIAN_CLASS_CALL` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/blackwing_lair/boss_razorgore.cpp`

SDName: Boss_Razorgore

ScriptNames: `boss_razorgore`, `npc_blackwing_orb`, `event_razorgore_possess`

| Spell token | Id |
|-------------|---:|
| `SPELL_POSSESS_VISUAL` | 23014 |
| `SPELL_DESTROY_EGG` | 19873 |
| `SPELL_DRAGON_ORB` | 23021 |
| `SPELL_MIND_EXHAUSTION` | 23958 |
| `SPELL_CLEAVE` | 19632 |
| `SPELL_WARSTOMP` | 24375 |
| `SPELL_FIREBALL_VOLLEY` | 22425 |
| `SPELL_CONFLAGRATION` | 23023 |
| `SPELL_DOUBLE_ATTACK` | 18943 |

| Action | Timer / flag |
|--------|----------------|
| `RAZORGORE_CONFLAGRATION` | `10000, 15000` |
| `RAZORGORE_FIREBALL_VOLLEY` | `15000, 20000` |
| `RAZORGORE_WAR_STOMP` | `30000u` |
| `RAZORGORE_CLEAVE` | `4000, 8000` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/blackwing_lair/boss_vaelastrasz.cpp`

SDName: Boss_Vaelastrasz

ScriptNames: `boss_vaelastrasz`, `at_vaelastrasz`

| Token | Id |
|-------|---:|
| `NPC_BLACKWING_TECHNICIAN` | 13996 |

| Spell token | Id |
|-------------|---:|
| `SPELL_ESSENCE_OF_THE_RED` | 23513 |
| `SPELL_FLAME_BREATH` | 23461 |
| `SPELL_FIRE_NOVA` | 23462 |
| `SPELL_TAIL_SWEEP` | 15847 |
| `SPELL_BURNING_ADRENALINE_TANK` | 18173 |
| `SPELL_BURNING_ADRENALINE` | 23620 |
| `SPELL_CLEAVE` | 19983 |
| `SPELL_NEFARIUS_CORRUPTION` | 23642 |
| `SPELL_RED_LIGHTNING` | 19484 |

| Action | Timer / flag |
|--------|----------------|
| `VAEL_LOW_HP_YELL` | `true` |
| `VAEL_BURNING_ADRENALINE_TANK` | `45000u` |
| `VAEL_BURNING_ADRENALINE_TARGET` | `15000u` |
| `VAEL_FLAME_BREATH` | `11000u` |
| `VAEL_FIRE_NOVA` | `5000u` |
| `VAEL_CLEAVE` | `8000u` |
| `VAEL_TAIL_SWEEP` | `20000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/blackwing_lair/boss_victor_nefarius.cpp`

SDName: Boss_Victor_Nefarius

ScriptNames: `boss_victor_nefarius`

| Spell token | Id |
|-------------|---:|
| `SPELL_NEFARIUS_BARRIER` | 22663 |
| `SPELL_SHADOWBLINK` | 22664 |
| `SPELL_SHADOWBOLT_VOLLEY` | 22665 |
| `SPELL_SILENCE` | 22666 |
| `SPELL_SHADOW_COMMAND` | 22667 |
| `SPELL_SHADOWBOLT` | 22677 |
| `SPELL_FEAR` | 22678 |
| `SPELL_TUNNEL_SELECTION` | 23343 |

| Action | Timer / flag |
|--------|----------------|
| `NEFARIUS_SHADOW_BOLT` | `uint32(3 * IN_MILLISECONDS)` |
| `NEFARIUS_FEAR` | `uint32(8 * IN_MILLISECONDS)` |
| `NEFARIUS_SHADOWBOLT_VOLLEY` | `uint32(13 * IN_MILLISECONDS)` |
| `NEFARIUS_SILENCE` | `uint32(23 * IN_MILLISECONDS)` |
| `NEFARIUS_SHADOW_COMMAND` | `uint32(30 * IN_MILLISECONDS)` |
| `NEFARIUS_SHADOW_BLINK` | `uint32(40 * IN_MILLISECONDS)` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/blackwing_lair/blackwing_lair.h`

Encounter bits: `TYPE_RAZORGORE`, `TYPE_VAELASTRASZ`, `TYPE_LASHLAYER`, `TYPE_FIREMAW`, `TYPE_EBONROC`, `TYPE_FLAMEGOR`, `TYPE_CHROMAGGUS`, `TYPE_NEFARIAN`, `TYPE_QUEST_SCEPTER`, `TYPE_CHROMA_LBREATH`, `TYPE_CHROMA_RBREATH`, `TYPE_NEFA_LTUNNEL`, `TYPE_NEFA_RTUNNEL`

| Token | Id |
|-------|---:|
| `NPC_RAZORGORE` | 12435 |
| `NPC_VAELASTRASZ` | 13020 |
| `NPC_LASHLAYER` | 12017 |
| `NPC_FIREMAW` | 11983 |
| `NPC_EBONROC` | 14601 |
| `NPC_FLAMEGOR` | 11981 |
| `NPC_CHROMAGGUS` | 14020 |
| `NPC_NEFARIAN` | 11583 |
| `NPC_LORD_VICTOR_NEFARIUS` | 10162 |
| `NPC_GRETHOK_CONTROLLER` | 12557 |
| `NPC_BLACKWING_GUARDSMAN` | 14456 |
| `NPC_BLACKWING_ORB_TRIGGER` | 14449 |
| `NPC_NEFARIANS_TROOPS` | 14459 |
| `NPC_MONSTER_GENERATOR` | 12434 |
| `NPC_ORB_DOMINATION` | 14453 |
| `NPC_BLACKWING_LEGIONNAIRE` | 12416 |
| `NPC_BLACKWING_MAGE` | 12420 |
| `NPC_DRAGONSPAWN` | 12422 |
| `GO_DOOR_RAZORGORE_ENTER` | 176964 |
| `GO_DOOR_RAZORGORE_EXIT` | 176965 |
| `GO_DOOR_NEFARIAN` | 176966 |
| `GO_DOOR_CHROMAGGUS_EXIT` | 179117 |
| `GO_DOOR_VAELASTRASZ` | 179364 |
| `GO_DOOR_LASHLAYER` | 179365 |
| `GO_ORB_OF_DOMINATION` | 177808 |

| Spell token | Id |
|-------------|---:|
| `SPELL_SUMMON_LEGIONNAIRE` | 19826 |
| `SPELL_SUMMON_MAGE` | 19827 |
| `SPELL_SUMMON_DRAGONSPAWN` | 19828 |
| `SPELL_WARMING_FLAMES` | 23040 |
| `SPELL_CONTROL_ORB` | 23018 |
| `SPELL_FIREBALL` | 23024 |
| `SPELL_EXPLODE_ORB` | 20037 |
| `SPELL_POSSESS` | 19832 |
| `SPELL_SHADOWBLINK_OUTRO` | 22681 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

