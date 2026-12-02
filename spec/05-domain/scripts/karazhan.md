# Karazhan

Map **532**. Source folder `scripts/eastern_kingdoms/karazhan`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `eastern_kingdoms/karazhan/boss_curator.cpp`

SDName: Boss_Curator

ScriptNames: `boss_curator`

| Token | Id |
|-------|---:|
| `NPC_ASTRAL_FLARE_1` | 17096 |
| `NPC_ASTRAL_FLARE_2` | 19781 |
| `NPC_ASTRAL_FLARE_3` | 19782 |
| `NPC_ASTRAL_FLARE_4` | 19783 |

| Spell token | Id |
|-------------|---:|
| `SPELL_ASTRAL_FLARE_NE` | 30236 |
| `SPELL_ASTRAL_FLARE_NW` | 30239 |
| `SPELL_ASTRAL_FLARE_SE` | 30240 |
| `SPELL_ASTRAL_FLARE_SW` | 30241 |
| `SPELL_ASTRAL_FLARE_PASSIVE` | 30234 |
| `SPELL_ASTRAL_FLARE_VISUAL` | 30237 |
| `SPELL_HATEFUL_BOLT` | 30383 |
| `SPELL_EVOCATION` | 30254 |
| `SPELL_ARCANE_INFUSION` | 30403 |
| `SPELL_ARCANE_DECONSTRUCTION` | 30407 |
| `SPELL_ASTRAL_ARMOR` | 29476 |

| Action | Timer / flag |
|--------|----------------|
| `CURATOR_ACTION_ARCANE_INFUSION` | `true` |
| `CURATOR_ACTION_BERSERK` | `uint32(10 * MINUTE * IN_MILLISECONDS)` |
| `CURATOR_ACTION_FLARE` | `11000u` |
| `CURATOR_ACTION_HATEFUL_BOLT` | `15000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/karazhan/boss_maiden_of_virtue.cpp`

SDName: Boss_Maiden_of_Virtue

ScriptNames: `boss_maiden_of_virtue`

| Spell token | Id |
|-------------|---:|
| `SPELL_REPENTANCE` | 29511 |
| `SPELL_HOLYFIRE` | 29522 |
| `SPELL_HOLYWRATH` | 32445 |
| `SPELL_HOLYGROUND` | 29512 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/karazhan/boss_midnight.cpp`

SDName: Boss_Midnight

ScriptNames: `boss_attumen`, `boss_midnight`

| Token | Id |
|-------|---:|
| `NPC_ATTUMEN_MOUNTED` | 16152 |

| Spell token | Id |
|-------------|---:|
| `SPELL_MOUNT` | 29770 |
| `SPELL_KNOCKDOWN` | 29711 |
| `SPELL_SUMMON_ATTUMEN` | 29714 |
| `SPELL_SUMMON_ATTUMEN_MOUNTED` | 29799 |
| `SPELL_SET_PHASE_1` | 1615101 |
| `SPELL_SET_PHASE_2` | 1615102 |
| `SPELL_SHADOWCLEAVE` | 29832 |
| `SPELL_INTANGIBLE_PRESENCE` | 29833 |
| `SPELL_UPPERCUT` | 29850 |
| `SPELL_CHARGE` | 29847 |
| `SPELL_SPAWN_SMOKE_1` | 10389 |
| `SPELL_SPAWN_SMOKE_2` | 29802 |

| Action | Timer / flag |
|--------|----------------|
| `ATTUMEN_MOUNT` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/karazhan/boss_moroes.cpp`

SDName: Boss_Moroes

ScriptNames: `boss_moroes`

| Spell token | Id |
|-------------|---:|
| `SPELL_VANISH` | 29448 |
| `SPELL_GARROTE` | 37066 |
| `SPELL_BLIND` | 34694 |
| `SPELL_GOUGE` | 29425 |
| `SPELL_TAUNT` | 37017 |
| `SPELL_FRENZY` | 37023 |

| Action | Timer / flag |
|--------|----------------|
| `MOROES_ACTION_VANISH` | `40000u` |
| `MOROES_ACTION_BLIND` | `30000u` |
| `MOROES_ACTION_GOUGE` | `21000u` |
| `MOROES_ACTION_ENRAGE` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/karazhan/boss_netherspite.cpp`

SDName: Boss_Netherspite

ScriptNames: `boss_netherspite`, `npc_netherspite_portal`

| Token | Id |
|-------|---:|
| `NPC_PORTAL_GREEN` | 17367 |
| `NPC_PORTAL_BLUE` | 17368 |
| `NPC_PORTAL_RED` | 17369 |
| `NPC_VOID_ZONE` | 16697 |

| Spell token | Id |
|-------------|---:|
| `SPELL_NETHERBURN` | 30522 |
| `SPELL_VOID_ZONE` | 37063 |
| `SPELL_NETHERBREATH` | 38523 |
| `SPELL_EMPOWERMENT` | 38549 |
| `SPELL_NETHER_INFUSION` | 38688 |
| `SPELL_NETHERSPITE_ROAR` | 38684 |
| `SPELL_SHADOWFORM` | 38542 |
| `SPELL_FACE_RANDOM_TARGET` | 38546 |
| `SPELL_PORTAL_ATTUNEMENT` | 30425 |
| `SPELL_DUMMY_NUKE` | 21912 |
| `SPELL_CONSUMPTION` | 28865 |
| `SPELL_CONSUMPTION_TIMER` | 28874 |
| `SPELL_ROOT` | 18373 |
| `SPELL_SERENITY_NS` | 30467 |
| `SPELL_SERENITY_PLR` | 30422 |
| `SPELL_DOMINANCE_NS` | 30468 |
| `SPELL_DOMINANCE_PLR` | 30423 |
| `SPELL_PERSEVERENCE_NS` | 30466 |
| `SPELL_PERSEVERENCE_PLR` | 30421 |
| `SPELL_EXHAUSTION_PER` | 38637 |
| `SPELL_EXHAUSTION_SER` | 38638 |
| `SPELL_EXHAUSTION_DOM` | 38639 |
| `SPELL_BEAM_PER` | 30400 |
| `SPELL_BEAM_SER` | 30401 |
| `SPELL_BEAM_DOM` | 30402 |
| `SPELL_BEAM_GREEN` | 30464 |
| `SPELL_BEAM_BLUE` | 30463 |
| `SPELL_BEAM_RED` | 30465 |
| `SPELL_GREEN_PORTAL` | 30490 |
| `SPELL_BLUE_PORTAL` | 30491 |
| `SPELL_RED_PORTAL` | 30487 |
| `SPELL_PERSEVERANCE_PASSIVE` | 30396 |
| `SPELL_SERENITY_PASSIVE` | 30397 |
| `SPELL_DOMINANCE_PASSIVE` | 30398 |

| Action | Timer / flag |
|--------|----------------|
| `NETHERSPITE_PHASE_CHANGE` | `uint32(MINUTE * IN_MILLISECONDS)` |
| `NETHERSPITE_ENRAGE` | `uint32(9 * MINUTE * IN_MILLISECONDS)` |
| `NETHERSPITE_EMPOWERMENT` | `10000u` |
| `NETHERSPITE_VOID_ZONE` | `15000u` |
| `NETHERSPITE_NETHERBREATH` | `true` |
| `NETHERSPITE_FACE_RANDOM_TARGET` | `true` |
| `NETHERSPITE_DUMMY_NUKE` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/karazhan/boss_nightbane.cpp`

SDName: Boss_Nightbane

ScriptNames: `boss_nightbane`, `event_spell_summon_nightbane`

| Spell token | Id |
|-------------|---:|
| `SPELL_BELLOWING_ROAR` | 36922 |
| `SPELL_CHARRED_EARTH` | 30129 |
| `SPELL_CHARRED_EARTH_TARGETING` | 30209 |
| `SPELL_SMOLDERING_BREATH` | 30210 |
| `SPELL_TAIL_SWEEP` | 25653 |
| `SPELL_CLEAVE` | 30131 |
| `SPELL_DISTRACTING_ASH_GROUND` | 30280 |
| `SPELL_DISTRACTING_ASH` | 30130 |
| `SPELL_RAIN_OF_BONES` | 37098 |
| `SPELL_SMOKING_BLAST` | 37057 |
| `SPELL_FIREBALL_BARRAGE` | 30282 |

| Action | Timer / flag |
|--------|----------------|
| `NIGHTBANE_PHASE_RESET` | `true` |
| `NIGHTBANE_PHASE_2` | `true` |
| `NIGHTBANE_BELLOWING_ROAR` | `55000, 60000` |
| `NIGHTBANE_CHARRED_EARTH` | `10000, 15000` |
| `NIGHTBANE_SMOLDERING_BREATH` | `9000, 13000` |
| `NIGHTBANE_TAIL_SWEEP` | `12000, 15000` |
| `NIGHTBANE_CLEAVE` | `4000, 8000` |
| `NIGHTBANE_DISTRACTING_ASH` | `16000, 22000` |
| `NIGHTBANE_RAIN_OF_BONES` | `true` |
| `NIGHTBANE_SMOKING_BLAST` | `true` |
| `NIGHTBANE_FIREBALL_BARRAGE` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/karazhan/boss_prince_malchezaar.cpp`

SDName: Boss_Prince_Malchezzar

ScriptNames: `boss_malchezaar`

| Token | Id |
|-------|---:|
| `NPC_NETHERSPITE_INFERNAL` | 17646 |
| `NPC_MALCHEZARS_AXE` | 17650 |

| Spell token | Id |
|-------------|---:|
| `SPELL_ENFEEBLE` | 30843 |
| `SPELL_ENFEEBLE_EFFECT` | 41624 |
| `SPELL_SHADOW_NOVA` | 30852 |
| `SPELL_SW_PAIN_PHASE1` | 30854 |
| `SPELL_SW_PAIN_PHASE3` | 30898 |
| `SPELL_SUNDER_ARMOR` | 30901 |
| `SPELL_THRASH` | 3391 |
| `SPELL_SUMMON_AXES` | 30891 |
| `SPELL_EQUIP_AXES` | 30857 |
| `SPELL_AMPLIFY_DAMAGE` | 39095 |
| `SPELL_INFERNAL_RELAY` | 30834 |
| `SPELL_INFERNAL_RELAY_SUMMON` | 30835 |

| Action | Timer / flag |
|--------|----------------|
| `MALCHEZAAR_PHASE_2` | `true` |
| `MALCHEZAAR_PHASE_3` | `true` |
| `MALCHEZAAR_SUNDER_ARMOR` | `true` |
| `MALCHEZAAR_THRASH` | `true` |
| `MALCHEZAAR_AMPLIFY_DAMAGE` | `true` |
| `MALCHEZAAR_INFERNAL` | `40000u` |
| `MALCHEZAAR_SHADOW_NOVA` | `35500u` |
| `MALCHEZAAR_SHADOW_WORD_PAIN` | `20000u` |
| `MALCHEZAAR_ENFEEBLE` | `30000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/karazhan/boss_shade_of_aran.cpp`

SDName: Boss_Shade_of_Aran

ScriptNames: `boss_shade_of_aran`

| Token | Id |
|-------|---:|
| `NPC_WATER_ELEMENTAL` | 17167 |
| `NPC_SHADOW_OF_ARAN` | 18254 |

| Spell token | Id |
|-------------|---:|
| `SPELL_FROSTBOLT` | 29954 |
| `SPELL_FIREBALL` | 29953 |
| `SPELL_ARCANE_MISSILES` | 29955 |
| `SPELL_DRAGONS_BREATH` | 29964 |
| `SPELL_CHAINS_OF_ICE` | 29991 |
| `SPELL_COUNTERSPELL` | 29961 |
| `SPELL_MASS_POLYMORPH` | 29963 |
| `SPELL_CONJURE_WATER` | 29975 |
| `SPELL_MANA_POTION` | 32453 |
| `SPELL_PYROBLAST` | 29978 |
| `SPELL_DISPEL_BLIZZARD` | 29970 |
| `SPELL_FLAME_WREATH` | 30004 |
| `SPELL_SUMMON_BLIZZARD` | 29969 |
| `SPELL_BLINK_CENTER` | 29967 |
| `SPELL_MASSIVE_MAGNETIC_PULL` | 29979 |
| `SPELL_MASS_SLOW` | 30035 |
| `SPELL_ARCANE_EXPLOSION` | 29973 |
| `SPELL_SUMMON_WATER_ELEM_1` | 29962 |
| `SPELL_SUMMON_WATER_ELEM_2` | 37051 |
| `SPELL_SUMMON_WATER_ELEM_3` | 37052 |
| `SPELL_SUMMON_WATER_ELEM_4` | 37053 |

| Action | Timer / flag |
|--------|----------------|
| `ARAN_ACTION_DRINK` | `true` |
| `ARAN_ACTION_POTION` | `true` |
| `ARAN_ACTION_ELEMENTALS` | `true` |
| `ARAN_ACTION_BERSERK` | `uint32(12 * MINUTE * IN_MILLISECONDS)` |
| `ARAN_ACTION_DRAGONS_BREATH` | `true` |
| `ARAN_ACTION_SUPERSPELL` | `5000, 10000` |
| `ARAN_ACTION_SECONDARY_SPELL` | `5000u` |
| `ARAN_ACTION_PRIMARY_SPELL` | `0u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/karazhan/boss_terestian_illhoof.cpp`

SDName: Boss_Terestian_Illhoof

ScriptNames: `boss_terestian_illhoof`

| Token | Id |
|-------|---:|
| `NPC_DEMONCHAINS` | 17248 |
| `NPC_FIENDISHIMP` | 17267 |
| `NPC_PORTAL` | 17265 |
| `NPC_KILREK` | 17229 |

| Spell token | Id |
|-------------|---:|
| `SPELL_SUMMON_DEMONCHAINS` | 30120 |
| `SPELL_SHADOW_BOLT` | 30055 |
| `SPELL_SACRIFICE` | 30115 |
| `SPELL_BERSERK` | 32965 |
| `SPELL_SUMMON_IMP` | 30066 |
| `SPELL_FIENDISH_PORTAL` | 30171 |
| `SPELL_FIENDISH_PORTAL_1` | 30179 |
| `SPELL_DEMON_CHAINS` | 30206 |
| `SPELL_SUMMON_FIENDISH_IMP` | 30184 |
| `SPELL_BROKEN_PACT` | 30065 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/karazhan/bosses_opera.cpp`

SDName: Bosses_Opera

ScriptNames: `boss_dorothee`, `boss_strawman`, `boss_tinhead`, `boss_roar`, `boss_crone`, `npc_grandmother`, `boss_bigbadwolf`, `boss_julianne`, `boss_romulo`

| Token | Id |
|-------|---:|
| `NPC_TITO` | 17548 |
| `NPC_CYCLONE` | 18412 |
| `NPC_BIG_BAD_WOLF` | 17521 |

| Spell token | Id |
|-------------|---:|
| `SPELL_WATERBOLT` | 31012 |
| `SPELL_FRIGHTENEDSCREAM` | 31013 |
| `SPELL_SUMMONTITO` | 31014 |
| `SPELL_BRAIN_BASH` | 31046 |
| `SPELL_BRAIN_WIPE` | 31069 |
| `SPELL_CONFLAG_PROC` | 31073 |
| `SPELL_CLEAVE` | 31043 |
| `SPELL_RUST` | 31086 |
| `SPELL_MANGLE` | 31041 |
| `SPELL_SHRED` | 31042 |
| `SPELL_FRIGHTENED_SCREAM` | 31013 |
| `SPELL_CHAIN_LIGHTNING` | 32337 |
| `SPELL_FIERY_BROOM_PROC` | 32339 |
| `SPELL_CYCLONE` | 32334 |
| `SPELL_CYCLONE_VISUAL` | 32332 |
| `SPELL_PICK_RED_RIDING_HOOD` | 30769 |
| `SPELL_LITTLE_RED_RIDING_HOOD` | 30768 |
| `SPELL_RED_RIDING_HOOD` | 30756 |
| `SPELL_TERRIFYING_HOWL` | 30752 |
| `SPELL_WIDE_SWIPE` | 30761 |
| `SPELL_BLINDING_PASSION` | 30890 |
| `SPELL_DEVOTION` | 30887 |
| `SPELL_ETERNAL_AFFECTION` | 30878 |
| `SPELL_POWERFUL_ATTRACTION` | 30889 |
| `SPELL_DRINK_POISON` | 30907 |
| `SPELL_BACKWARD_LUNGE` | 30815 |
| `SPELL_DARING` | 30841 |
| `SPELL_DEADLY_SWATHE` | 30817 |
| `SPELL_POISON_THRUST` | 30822 |
| `SPELL_FULL_HEALTH` | 43979 |
| `SPELL_UNDYING_LOVE` | 30951 |
| `SPELL_SUICIDE_WHILE_DEAD` | 30966 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/karazhan/chess_event.cpp`

SDName: chess_event

ScriptNames: `npc_echo_of_medivh`, `npc_king_llane`, `npc_warchief_blackhand`, `npc_human_conjurer`, `npc_orc_warlock`, `npc_human_footman`, `npc_orc_grunt`, `npc_water_elemental`, `npc_summoned_daemon`, `npc_human_charger`, `npc_orc_wolf`, `npc_human_cleric`, `npc_orc_necrolyte`

| Token | Id |
|-------|---:|
| `NPC_FURY_MEDIVH_VISUAL` | 22521 |

| Spell token | Id |
|-------------|---:|
| `SPELL_MOVE_GENERIC` | 30012 |
| `SPELL_MOVE_1` | 32312 |
| `SPELL_MOVE_2` | 37388 |
| `SPELL_CHANGE_FACING` | 30284 |
| `SPELL_FACE_SQUARE` | 30270 |
| `SPELL_MOVE_TO_SQUARE` | 30253 |
| `SPELL_MOVE_COOLDOWN` | 30543 |
| `SPELL_MOVE_MARKER` | 32261 |
| `SPELL_DISABLE_SQUARE` | 32745 |
| `SPELL_IS_SQUARE_USED` | 39400 |
| `SPELL_IN_GAME` | 30532 |
| `SPELL_CONTROL_PIECE` | 30019 |
| `SPELL_RECENTLY_IN_GAME` | 30529 |
| `SPELL_CHESS_AI_ATTACK_TIMER` | 32226 |
| `SPELL_ACTION_MELEE` | 32225 |
| `SPELL_MELEE_DAMAGE` | 32247 |
| `SPELL_MELEE_FOOTMAN` | 32227 |
| `SPELL_MELEE_WATER_ELEM` | 37142 |
| `SPELL_MELEE_CHARGER` | 37143 |
| `SPELL_MELEE_CLERIC` | 37147 |
| `SPELL_MELEE_CONJURER` | 37149 |
| `SPELL_MELEE_KING_LLANE` | 37150 |
| `SPELL_MELEE_GRUNT` | 32228 |
| `SPELL_MELEE_DAEMON` | 37220 |
| `SPELL_MELEE_NECROLYTE` | 37337 |
| `SPELL_MELEE_WOLF` | 37339 |
| `SPELL_MELEE_WARLOCK` | 37345 |
| `SPELL_MELEE_WARCHIEF_BLACKHAND` | 37348 |
| `SPELL_HAND_OF_MEDIVH_HORDE` | 39338 |
| `SPELL_HAND_OF_MEDIVH_ALLIANCE` | 39342 |
| `SPELL_FURY_OF_MEDIVH_HORDE` | 39341 |
| `SPELL_FURY_OF_MEDIVH_ALLIANCE` | 39344 |
| `SPELL_FURY_OF_MEDIVH_AURA` | 39383 |
| `SPELL_HEROISM` | 37471 |
| `SPELL_SWEEP` | 37474 |
| `SPELL_BLOODLUST` | 37472 |
| `SPELL_CLEAVE` | 37476 |
| `SPELL_HEROIC_BLOW` | 37406 |
| `SPELL_SHIELD_BLOCK` | 37414 |
| `SPELL_VICIOUS_STRIKE` | 37413 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/karazhan/karazhan.cpp`

SDName: Instance_Karazhan

ScriptNames: `instance_karazhan`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/karazhan/karazhanScripts.cpp`

SDName: Karazhan

ScriptNames: `npc_barnes`, `npc_image_of_medivh`, `npc_image_arcanagos`, `event_spell_medivh_journal`

| Token | Id |
|-------|---:|
| `NPC_SPOTLIGHT` | 19525 |

| Spell token | Id |
|-------------|---:|
| `SPELL_TUXEDO` | 32616 |
| `SPELL_REFLECTION` | 30969 |
| `SPELL_FIREBALL_REFLECT` | 30971 |
| `SPELL_CONFLAG_BLAST` | 30977 |
| `SPELL_EVOCATION` | 30972 |
| `SPELL_FIREBALL` | 30967 |
| `SPELL_MANA_SHIELD` | 30973 |
| `SPELL_BLINK` | 29884 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/karazhan/karazhan.h`

Encounter bits: `TYPE_ATTUMEN`, `TYPE_MOROES`, `TYPE_MAIDEN`, `TYPE_OPERA`, `TYPE_CURATOR`, `TYPE_TERESTIAN`, `TYPE_ARAN`, `TYPE_NETHERSPITE`, `TYPE_CHESS`, `TYPE_MALCHEZZAR`, `TYPE_NIGHTBANE`, `TYPE_OPERA_PERFORMANCE`

| Token | Id |
|-------|---:|
| `NPC_ATTUMEN` | 15550 |
| `NPC_MIDNIGHT` | 16151 |
| `NPC_MOROES` | 15687 |
| `NPC_BARNES` | 16812 |
| `NPC_NIGHTBANE` | 17225 |
| `NPC_NIGHTBANE_HELPER` | 17260 |
| `NPC_NETHERSPITE` | 15689 |
| `NPC_ECHO_MEDIVH` | 16816 |
| `NPC_INVISIBLE_STALKER` | 22519 |
| `NPC_CHESS_STATUS_BAR` | 22520 |
| `NPC_CHESS_VICTORY_CONTROLLER` | 22524 |
| `NPC_SQUARE_WHITE` | 17208 |
| `NPC_SQUARE_BLACK` | 17305 |
| `NPC_VICTORY_DUMMY_TOOL` | 22523 |
| `NPC_LADY_KEIRA_BERRYBUCK` | 17007 |
| `NPC_LADY_CATRIONA_VON_INDI` | 19872 |
| `NPC_LORD_CRISPIN_FERENCE` | 19873 |
| `NPC_BARON_RAFE_DREUGER` | 19874 |
| `NPC_BARONESS_DOROTHEA_MILLSTIPE` | 19875 |
| `NPC_LORD_ROBIN_DARIS` | 19876 |
| `NPC_DOROTHEE` | 17535 |
| `NPC_ROAR` | 17546 |
| `NPC_TINHEAD` | 17547 |
| `NPC_STRAWMAN` | 17543 |
| `NPC_CRONE` | 18168 |

| Spell token | Id |
|-------------|---:|
| `SPELL_HELLFIRE` | 30859 |
| `SPELL_CLEAR_BOARD` | 37366 |
| `SPELL_GAME_IN_SESSION` | 39331 |
| `SPELL_FORCE_KILL_BUNNY` | 45260 |
| `SPELL_GAME_OVER` | 39401 |
| `SPELL_BOARD_VISUAL` | 39390 |
| `SPELL_VICTORY_VISUAL` | 39395 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

