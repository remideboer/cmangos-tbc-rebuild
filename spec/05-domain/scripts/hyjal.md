# Hyjal Summit

Map **534**. Source folder `scripts/kalimdor/caverns_of_time/hyjal`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `kalimdor/caverns_of_time/hyjal/boss_anetheron.cpp`

ScriptNames: `boss_anetheron`

| Spell token | Id |
|-------------|---:|
| `SPELL_CARRION_SWARM` | 31306 |
| `SPELL_SLEEP` | 31298 |
| `SPELL_INFERNO` | 31299 |
| `SPELL_VAMPIRIC_AURA` | 31317 |
| `SPELL_ENRAGE` | 26662 |
| `SPELL_INFERNAL_STUN` | 31302 |
| `SPELL_INFERNAL_IMMOLATION` | 31304 |

| Action | Timer / flag |
|--------|----------------|
| `ANETHERON_ACTION_CARRION_SWARM` | `20000, 28000` |
| `ANETHERON_ACTION_SLEEP` | `25000, 32000` |
| `ANETHERON_ACTION_INFERNO` | `30000, 48000` |
| `ANETHERON_ACTION_ENRAGE` | `600000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `kalimdor/caverns_of_time/hyjal/boss_archimonde.cpp`

SDName: Boss_Archimonde

ScriptNames: `boss_archimonde`, `npc_doomfire_targeting`

| Token | Id |
|-------|---:|
| `NPC_DOOMFIRE` | 18095 |
| `NPC_DOOMFIRE_TARGETING` | 18104 |
| `NPC_CHANNEL_TARGET` | 22418 |

| Spell token | Id |
|-------------|---:|
| `SPELL_DRAIN_TREE` | 39140 |
| `SPELL_FINGER_OF_DEATH` | 31984 |
| `SPELL_FINGER_OF_DEATH_COOLUP` | 39314 |
| `SPELL_HAND_OF_DEATH` | 35354 |
| `SPELL_AIR_BURST` | 32014 |
| `SPELL_GRIP_OF_THE_LEGION` | 31972 |
| `SPELL_DOOMFIRE_STRIKE` | 31903 |
| `SPELL_DOOMFIRE_SPAWN` | 32074 |
| `SPELL_DOOMFIRE` | 31945 |
| `SPELL_SOUL_SELECTOR` | 32044 |
| `SPELL_SOUL_CHARGE_YELLOW` | 32054 |
| `SPELL_SOUL_CHARGE_GREEN` | 32057 |
| `SPELL_SOUL_CHARGE_RED` | 32053 |
| `SPELL_FEAR` | 31970 |
| `SPELL_FINGER_DEATH_SCRIPT` | 32111 |
| `SPELL_FINGER_DEATH_DUMMY` | 39369 |
| `SPELL_PROTECTION_OF_ELUNE` | 38528 |
| `SPELL_DENOUEMENT_WISP` | 32124 |
| `SPELL_SUICIDE_ARCHIMONDE` | 32116 |
| `SPELL_SUMMON_WISP` | 32114 |
| `SPELL_ANCIENT_SPARK` | 39349 |

| Action | Timer / flag |
|--------|----------------|
| `ARCHIMONDE_ACTION_PHASE_2` | `true` |
| `ARCHIMONDE_ACTION_GRIP_OF_THE_LEGION` | `5000, 25000` |
| `ARCHIMONDE_ACTION_AIR_BURST` | `25000, 40000` |
| `ARCHIMONDE_ACTION_FEAR` | `42000, 50000` |
| `ARCHIMONDE_ACTION_DOOMFIRE` | `15000u` |
| `ARCHIMONDE_ACTION_FINGER_OF_DEATH` | `false` |
| `ARCHIMONDE_ACTION_FINGER_OF_DEATH_COOLUP` | `10000u` |
| `ARCHIMONDE_ACTION_HAND_OF_DEATH` | `uint32(10 * MINUTE * IN_MILLISECONDS)` |
| `ARCHIMONDE_ACTION_SOUL_CHARGE` | `5000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `kalimdor/caverns_of_time/hyjal/boss_azgalor.cpp`

ScriptNames: `boss_azgalor`

| Spell token | Id |
|-------------|---:|
| `SPELL_CLEAVE` | 31345 |
| `SPELL_RAIN_OF_FIRE` | 31340 |
| `SPELL_HOWL_OF_AZGALOR` | 31344 |
| `SPELL_DOOM` | 31347 |
| `SPELL_ENRAGE` | 26662 |

| Action | Timer / flag |
|--------|----------------|
| `AZGALOR_ACTION_CLEAVE` | `GetInitialActionTimer(AZGALOR_ACTION_CLEAVE)` |
| `AZGALOR_RAIN_OF_FIRE` | `GetInitialActionTimer(AZGALOR_RAIN_OF_FIRE)` |
| `AZGALOR_HOWL_OF_AZGALOR` | `GetInitialActionTimer(AZGALOR_HOWL_OF_AZGALOR)` |
| `AZGALOR_DOOM` | `GetInitialActionTimer(AZGALOR_DOOM)` |
| `AZGALOR_ENRAGE` | `GetInitialActionTimer(AZGALOR_ENRAGE)` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `kalimdor/caverns_of_time/hyjal/boss_kazrogal.cpp`

ScriptNames: `boss_kazrogal`

| Spell token | Id |
|-------------|---:|
| `SPELL_MALEVOLENT_CLEAVE` | 31436 |
| `SPELL_WAR_STOMP` | 31480 |
| `SPELL_CRIPPLE` | 31477 |
| `SPELL_MARK_OF_KAZROGAL` | 31447 |

| Action | Timer / flag |
|--------|----------------|
| `KAZROGAL_ACTION_MALEVOLENT_CLEAVE` | `GetInitialActionTimer(KAZROGAL_ACTION_MALEVOLENT_CLEAVE)` |
| `KAZROGAL_ACTION_WAR_STOMP` | `GetInitialActionTimer(KAZROGAL_ACTION_WAR_STOMP)` |
| `KAZROGAL_ACTION_CRIPPLE` | `GetInitialActionTimer(KAZROGAL_ACTION_CRIPPLE)` |
| `KAZROGAL_ACTION_MARK_OF_KAZROGAL` | `GetInitialActionTimer(KAZROGAL_ACTION_MARK_OF_KAZROGAL)` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `kalimdor/caverns_of_time/hyjal/boss_rage_winterchill.cpp`

ScriptNames: `boss_rage_winterchill`

| Spell token | Id |
|-------------|---:|
| `SPELL_ICEBOLT` | 31249 |
| `SPELL_FROST_NOVA` | 31250 |
| `SPELL_DEATH_AND_DECAY` | 31258 |
| `SPELL_FROST_ARMOR` | 31256 |
| `SPELL_ENRAGE` | 26662 |

| Action | Timer / flag |
|--------|----------------|
| `WINTERCHILL_ACTION_FROST_ARMOR` | `GetInitialActionTimer(WINTERCHILL_ACTION_FROST_ARMOR)` |
| `WINTERCHILL_ACTION_ICEBOLT` | `GetInitialActionTimer(WINTERCHILL_ACTION_ICEBOLT)` |
| `WINTERCHILL_ACTION_FROST_NOVA` | `GetInitialActionTimer(WINTERCHILL_ACTION_FROST_NOVA)` |
| `WINTERCHILL_ACTION_DEATH_AND_DECAY` | `GetInitialActionTimer(WINTERCHILL_ACTION_DEATH_AND_DECAY)` |
| `WINTERCHILL_ACTION_ENRAGE` | `GetInitialActionTimer(WINTERCHILL_ACTION_ENRAGE)` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `kalimdor/caverns_of_time/hyjal/hyjal.cpp`

SDName: Instance_Mount_Hyjal

ScriptNames: `instance_hyjal`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `kalimdor/caverns_of_time/hyjal/hyjalScripts.cpp`

SDName: Hyjal

ScriptNames: `npc_jaina_proudmoore`, `npc_thrall`, `npc_tyrande_whisperwind`, `npc_building_trigger`

| Action | Timer / flag |
|--------|----------------|
| `JAINA_20` | `true` |
| `JAINA_BLIZZARD` | `15000, 35000` |
| `JAINA_PYROBLAST` | `2000, 9000` |
| `JAINA_SUMMON_ELEMENTALS` | `15000, 45000` |
| `THRALL_FERAL_SPIRITS` | `60000u` |
| `THRALL_CHAIN_LIGHTNING` | `6000, 8000` |
| `TYRANDE_STARFALL` | `60000, 70000` |
| `TYRANDE_TRUESHOT_AURA` | `4000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `kalimdor/caverns_of_time/hyjal/hyjal.h`

Encounter bits: `TYPE_WINTERCHILL`, `TYPE_ANETHERON`, `TYPE_KAZROGAL`, `TYPE_AZGALOR`, `TYPE_ARCHIMONDE`, `TYPE_WIN`

| Token | Id |
|-------|---:|
| `NPC_JAINA` | 17772 |
| `NPC_GUARDIAN_WATER_ELEMENTAL` | 18001 |
| `NPC_ALLIANCE_PEASANT` | 17931 |
| `NPC_ALLIANCE_KNIGHT` | 17920 |
| `NPC_ALLIANCE_FOOTMAN` | 17919 |
| `NPC_ALLIANCE_RIFLEMAN` | 17921 |
| `NPC_ALLIANCE_PRIEST` | 17928 |
| `NPC_ALLIANCE_SORCERESS` | 17922 |
| `NPC_HYJAL_DESPAWN_TRIGGER` | 18410 |
| `NPC_BUILDING_TRIGGER` | 18304 |
| `NPC_THRALL` | 17852 |
| `NPC_DIRE_WOLF` | 17854 |
| `NPC_HORDE_HEADHUNTER` | 17934 |
| `NPC_HORDE_SHAMAN` | 17936 |
| `NPC_HORDE_GRUNT` | 17932 |
| `NPC_HORDE_HEALING_WARD` | 18036 |
| `NPC_TAUREN_WARRIOR` | 17933 |
| `NPC_HORDE_WITCH_DOCTOR` | 17935 |
| `NPC_HORDE_PEON` | 17937 |
| `NPC_INFERNAL_RELAY` | 18242 |
| `NPC_INFERNAL_TARGET` | 21075 |
| `NPC_TYRANDE` | 17948 |
| `NPC_NELF_WISP` | 18502 |
| `NPC_DRUID_OF_THE_TALON` | 3794 |
| `NPC_DRUID_OF_THE_CLAW` | 3795 |

| Spell token | Id |
|-------------|---:|
| `SPELL_SUMMON_INFERNAL` | 32148 |
| `SPELL_SOUL_CHARGE_YELLOW_CHARGE` | 32045 |
| `SPELL_SOUL_CHARGE_GREEN_CHARGE` | 32051 |
| `SPELL_SOUL_CHARGE_RED_CHARGE` | 32052 |
| `SPELL_CHOOSE_TARGET_UNUSED` | 32121 |
| `SPELL_SUPER_INVIS` | 8149 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `kalimdor/caverns_of_time/hyjal/hyjalAI.h`

| Token | Id |
|-------|---:|
| `NPC_WATER_ELEMENTAL` | 18001 |
| `NPC_FERAL_SPIRIT` | 17854 |

| Spell token | Id |
|-------------|---:|
| `SPELL_MASS_TELEPORT` | 16807 |
| `SPELL_BRILLIANCE_AURA` | 31260 |
| `SPELL_BLIZZARD` | 31266 |
| `SPELL_PYROBLAST` | 31263 |
| `SPELL_SUMMON_ELEMENTALS` | 31264 |
| `SPELL_CHAIN_LIGHTNING` | 31330 |
| `SPELL_FERAL_SPIRIT` | 31331 |
| `SPELL_STARFALL` | 20687 |
| `SPELL_TRUESHOT_AURA` | 31519 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

