# Naxxramas

Map **533**. Source folder `scripts/eastern_kingdoms/naxxramas`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `eastern_kingdoms/naxxramas/boss_anubrekhan.cpp`

SDName: Boss_Anubrekhan

| Spell token | Id |
|-------------|---:|
| `SPELL_DOUBLE_ATTACK` | 18943 |
| `SPELL_IMPALE` | 28783 |
| `SPELL_LOCUSTSWARM` | 28785 |
| `SPELL_ANUB_AURA` | 29103 |
| `SPELL_SUMMON_GUARD` | 29508 |
| `SPELL_DESPAWN_GUARDS` | 29379 |
| `SPELL_SPAWN_CORPSE_SCARABS` | 28961 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/naxxramas/boss_faerlina.cpp`

SDName: Boss_Faerlina

| Spell token | Id |
|-------------|---:|
| `SPELL_POISONBOLT_VOLLEY` | 28796 |
| `SPELL_ENRAGE` | 28798 |
| `SPELL_RAIN_OF_FIRE` | 28794 |
| `SPELL_WIDOWS_EMBRACE` | 28732 |
| `SPELL_WIDOWS_EMBRACE_CD` | 28797 |
| `SPELL_INSTAKILL_SELF` | 28748 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/naxxramas/boss_four_horsemen.cpp`

SDName: Boss_Four_Horsemen

| Spell token | Id |
|-------------|---:|
| `SPELL_SHIELDWALL` | 29061 |
| `SPELL_MARK_OF_BLAUMEUX` | 28833 |
| `SPELL_VOID_ZONE` | 28863 |
| `SPELL_SPIRIT_BLAUMEUX` | 28931 |
| `SPELL_MARK_OF_MOGRAINE` | 28834 |
| `SPELL_RIGHTEOUS_FIRE` | 28882 |
| `SPELL_SPIRIT_MOGRAINE` | 28928 |
| `SPELL_MARK_OF_KORTHAZZ` | 28832 |
| `SPELL_METEOR` | 28884 |
| `SPELL_SPIRIT_KORTHAZZ` | 28932 |
| `SPELL_MARK_OF_ZELIEK` | 28835 |
| `SPELL_HOLY_WRATH` | 28883 |
| `SPELL_SPIRIT_ZELIEK` | 28934 |

| Action | Timer / flag |
|--------|----------------|
| `BLAUMEUX_SPECIAL` | `5s, 120s` |
| `BLAUMEUX_ENRAGE` | `20min` |
| `BLAUMEUX_SHIELD_WALL_50` | `true` |
| `BLAUMEUX_SHIELD_WALL_20` | `true` |
| `MOGRAINE_SPECIAL` | `5s, 120s` |
| `MOGRAINE_ENRAGE` | `20min` |
| `MOGRAINE_SHIELD_WALL_50` | `true` |
| `MOGRAINE_SHIELD_WALL_20` | `true` |
| `KORTHAZ_SPECIAL` | `5s, 120s` |
| `KORTHAZ_ENRAGE` | `20min` |
| `KORTHAZ_SHIELD_WALL_50` | `true` |
| `KORTHAZ_SHIELD_WALL_20` | `true` |
| `ZELIEK_SPECIAL` | `5s, 120s` |
| `ZELIEK_ENRAGE` | `20min` |
| `ZELIEK_SHIELD_WALL_50` | `true` |
| `ZELIEK_SHIELD_WALL_20` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/naxxramas/boss_gluth.cpp`

SDName: Boss_Gluth

| Token | Id |
|-------|---:|
| `NPC_WORLD_TRIGGER` | 15384 |

| Spell token | Id |
|-------------|---:|
| `SPELL_DOUBLE_ATTACK` | 19818 |
| `SPELL_MORTALWOUND` | 25646 |
| `SPELL_DECIMATE` | 28374 |
| `SPELL_DECIMATE_DAMAGE` | 28375 |
| `SPELL_FRENZY` | 28371 |
| `SPELL_BERSERK` | 26662 |
| `SPELL_TERRIFYING_ROAR` | 29685 |
| `SPELL_SUMMON_ZOMBIE_CHOW` | 28216 |
| `SPELL_CALL_ALL_ZOMBIE_CHOW` | 29681 |
| `SPELL_ZOMBIE_CHOW_SEARCH` | 28235 |
| `SPELL_ZOMBIE_CHOW_SEARCH_HEAL` | 28238 |
| `SPELL_ZOMBIE_CHOW_SEARCH_KILL` | 28239 |

| Action | Timer / flag |
|--------|----------------|
| `GLUTH_CHOW_DELAY` | `true` |
| `GLUTH_MORTAL_WOUND` | `10u * IN_MILLISECONDS` |
| `GLUTH_DECIMATE` | `105u * IN_MILLISECONDS` |
| `GLUTH_ENRAGE` | `10u * IN_MILLISECONDS` |
| `GLUTH_ROAR` | `20u * IN_MILLISECONDS` |
| `GLUTH_BERSERK` | `uint32(390 * IN_MILLISECONDS)` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/naxxramas/boss_gothik.cpp`

SDName: Boss_Gothik

| Spell token | Id |
|-------------|---:|
| `SPELL_TELEPORT_RIGHT` | 28025 |
| `SPELL_TELEPORT_LEFT` | 28026 |
| `SPELL_HARVESTSOUL` | 28679 |
| `SPELL_SHADOWBOLT` | 29317 |
| `SPELL_IMMUNE_ALL` | 29230 |
| `SPELL_RESET_GOTHIK_EVENT` | 28035 |
| `SPELL_SUMMON_SPECTRAL_TRAINEE` | 27921 |
| `SPELL_SUMMON_SPECTRAL_KNIGHT` | 27932 |
| `SPELL_SUMMON_SPECTRAL_RIVENDARE` | 27939 |
| `SPELL_CHECK_SPECTRAL_SIDE` | 28749 |
| `SPELL_CHECK_UNRELENTING_SIDE` | 29875 |

| Action | Timer / flag |
|--------|----------------|
| `GOTHIK_STOP_TELE` | `true` |
| `GOTHIK_TELEPORT` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/naxxramas/boss_grobbulus.cpp`

SDName: Boss_Grobbulus

| Spell token | Id |
|-------------|---:|
| `SPELL_SLIME_STREAM` | 28137 |
| `SPELL_MUTATING_INJECTION` | 28169 |
| `SPELL_EMBALMING_CLOUD` | 28322 |
| `SPELL_MUTAGEN_EXPLOSION` | 28206 |
| `SPELL_POISON_CLOUD` | 28240 |
| `SPELL_SLIME_SPRAY` | 28157 |
| `SPELL_SUMMON_FALLOUT_SLIME` | 28218 |
| `SPELL_BERSERK` | 26662 |
| `SPELL_DESPAWN_SUMMONS` | 30134 |

| Action | Timer / flag |
|--------|----------------|
| `GROBBULUS_SLIME_STREAM` | `true` |
| `GROBBULUS_CHECK_MELEE` | `5s` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/naxxramas/boss_heigan.cpp`

SDName: Boss_Heigan

| Token | Id |
|-------|---:|
| `NPC_PLAGUE_WAVE` | 17293 |
| `NPC_WORLD_TRIGGER` | 15384 |

| Spell token | Id |
|-------------|---:|
| `SPELL_DECREPIT_FEVER` | 29998 |
| `SPELL_MANA_BURN` | 29310 |
| `SPELL_TELEPORT_SELF` | 30211 |
| `SPELL_TELEPORT_PLAYERS` | 29273 |
| `SPELL_PLAGUE_CLOUD` | 29350 |
| `SPELL_PLAGUE_WAVE_SLOW` | 29351 |
| `SPELL_PLAGUE_WAVE_FAST` | 30114 |
| `SPELL_TELEPORT_TRIGGER` | 29499 |

| Action | Timer / flag |
|--------|----------------|
| `HEIGAN_PHASE_PLATFORM` | `90s` |
| `HEIGAN_TAUNT` | `25u * IN_MILLISECONDS, 90u * IN_MILLISECONDS` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/naxxramas/boss_kelthuzad.cpp`

SDName: Boss_KelThuzad

| Token | Id |
|-------|---:|
| `NPC_WORLD_TRIGGER` | 15384 |

| Spell token | Id |
|-------------|---:|
| `SPELL_SUMMON_TYPE_A` | 28421 |
| `SPELL_SUMMON_TYPE_B` | 28422 |
| `SPELL_SUMMON_TYPE_C` | 28423 |
| `SPELL_CHANNEL_VISUAL_EFFECT` | 29422 |
| `SPELL_SUMMON_PERIODIC_A_1` | 29410 |
| `SPELL_SUMMON_PERIODIC_A_2` | 29391 |
| `SPELL_SUMMON_PERIODIC_A_3` | 28425 |
| `SPELL_SUMMON_PERIODIC_A_4` | 29392 |
| `SPELL_SUMMON_PERIODIC_A_5` | 29409 |
| `SPELL_SUMMON_PERIODIC_B_1` | 28426 |
| `SPELL_SUMMON_PERIODIC_B_2` | 29393 |
| `SPELL_SUMMON_PERIODIC_B_3` | 29394 |
| `SPELL_SUMMON_PERIODIC_B_4` | 29398 |
| `SPELL_SUMMON_PERIODIC_B_5` | 29411 |
| `SPELL_SUMMON_PERIODIC_C_1` | 29399 |
| `SPELL_SUMMON_PERIODIC_C_2` | 29400 |
| `SPELL_SUMMON_PERIODIC_C_3` | 28427 |
| `SPELL_SUMMON_PERIODIC_C_4` | 29401 |
| `SPELL_SUMMON_PERIODIC_C_5` | 29412 |
| `SPELL_FROST_BOLT` | 28478 |
| `SPELL_FROST_BOLT_NOVA` | 28479 |
| `SPELL_CHAINS_OF_KELTHUZAD` | 28408 |
| `SPELL_CHAINS_OF_KELTHUZAD_SCALE` | 28409 |
| `SPELL_CHAINS_OF_KELTHUZAD_TARGET` | 28410 |
| `SPELL_MANA_DETONATION` | 27819 |
| `SPELL_SHADOW_FISSURE` | 27810 |
| `SPELL_FROST_BLAST` | 27808 |
| `SPELL_FROST_BLAST_DAMAGE` | 29879 |
| `SPELL_SUMMON_TYPE_D` | 28454 |
| `SPELL_SUMMON_PERIODIC_D` | 28453 |
| `SPELL_GUARDIAN_INIT` | 29898 |
| `SPELL_GUARDIAN_PASSIVE` | 29897 |
| `SPELL_GUARDIAN_SHACKLE` | 29899 |
| `SPELL_BLOOD_TAP` | 28470 |

| Action | Timer / flag |
|--------|----------------|
| `KELTHUZAD_PHASE_GUARDIANS` | `false` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/naxxramas/boss_loatheb.cpp`

SDName: Boss_Loatheb

| Token | Id |
|-------|---:|
| `NPC_SPORE` | 16286 |

| Spell token | Id |
|-------------|---:|
| `SPELL_CORRUPTED_MIND` | 29201 |
| `SPELL_POISON_AURA` | 29865 |
| `SPELL_INEVITABLE_DOOM` | 29204 |
| `SPELL_SUMMON_SPORE` | 29234 |
| `SPELL_REMOVE_CURSE` | 30281 |

| Action | Timer / flag |
|--------|----------------|
| `LOATHEB_SOFT_ENRAGE` | `5min` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/naxxramas/boss_maexxna.cpp`

SDName: Boss_Maexxna

| Token | Id |
|-------|---:|
| `NPC_SPIDERLING` | 17055 |
| `NPC_INVISIBLE_MAN` | 17286 |

| Spell token | Id |
|-------------|---:|
| `SPELL_DOUBLE_ATTACK` | 19818 |
| `SPELL_WEBSPRAY` | 29484 |
| `SPELL_POISONSHOCK` | 28741 |
| `SPELL_NECROTICPOISON` | 28776 |
| `SPELL_FRENZY` | 28747 |
| `SPELL_WEB_WRAP_INIT` | 28617 |
| `SPELL_SUMMON_SPIDERLING_1` | 29434 |
| `SPELL_WEB_WRAP_200` | 28618 |
| `SPELL_WEB_WRAP_300` | 28619 |
| `SPELL_WEB_WRAP_400` | 28620 |
| `SPELL_WEB_WRAP_500` | 28621 |
| `SPELL_WEBWRAP_STUN` | 28622 |
| `SPELL_WEB_WRAP_SUMMON` | 28627 |
| `SPELL_CLEAR_WEB_WRAP_TARGET` | 28628 |
| `SPELL_CLEAR_WEB_WRAP_SELF` | 28629 |
| `SPELL_SELF_STUN` | 29826 |
| `SPELL_KILL_WEBWRAP` | 29108 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/naxxramas/boss_noth.cpp`

SDName: Boss_Noth

| Token | Id |
|-------|---:|
| `NPC_PLAGUED_WARRIOR` | 16984 |

| Spell token | Id |
|-------------|---:|
| `SPELL_TELEPORT` | 29216 |
| `SPELL_TELEPORT_RETURN` | 29231 |
| `SPELL_BLINK_1` | 29208 |
| `SPELL_BLINK_2` | 29209 |
| `SPELL_BLINK_3` | 29210 |
| `SPELL_BLINK_4` | 29211 |
| `SPELL_CRIPPLE` | 29212 |
| `SPELL_CURSE_PLAGUEBRINGER` | 29213 |
| `SPELL_IMMUNE_ALL` | 29230 |
| `SPELL_SUMMON_WARRIOR_1` | 29247 |
| `SPELL_SUMMON_WARRIOR_2` | 29248 |
| `SPELL_SUMMON_WARRIOR_3` | 29249 |
| `SPELL_SUMMON_WARRIOR_THREE` | 29237 |
| `SPELL_SUMMON_CHAMP01` | 29217 |
| `SPELL_SUMMON_CHAMP02` | 29227 |
| `SPELL_SUMMON_CHAMP03` | 29224 |
| `SPELL_SUMMON_CHAMP04` | 29225 |
| `SPELL_SUMMON_CHAMP05` | 29258 |
| `SPELL_SUMMON_CHAMP06` | 29262 |
| `SPELL_SUMMON_CHAMP07` | 29255 |
| `SPELL_SUMMON_CHAMP08` | 29257 |
| `SPELL_SUMMON_CHAMP09` | 29267 |
| `SPELL_SUMMON_CHAMP10` | 29238 |
| `SPELL_SUMMON_GUARD01` | 29226 |
| `SPELL_SUMMON_GUARD02` | 29239 |
| `SPELL_SUMMON_GUARD03` | 29256 |
| `SPELL_SUMMON_GUARD04` | 29268 |
| `SPELL_SUMMON_SKELETONS` | 29252 |
| `SPELL_SUMMON_CONSTR01` | 29269 |
| `SPELL_SUMMON_CONSTR02` | 29240 |
| `SPELL_DESPAWN_SUMMONS` | 30228 |

| Action | Timer / flag |
|--------|----------------|
| `NOTH_SUMMON` | `12u * IN_MILLISECONDS` |
| `NOTH_PHASE_BALCONY` | `90s` |
| `NOTH_PHASE_GROUND` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/naxxramas/boss_patchwerk.cpp`

SDName: Boss_Patchwerk

| Spell token | Id |
|-------------|---:|
| `SPELL_HATEFULSTRIKE_PRIMER` | 28307 |
| `SPELL_HATEFULSTRIKE` | 28308 |
| `SPELL_ENRAGE` | 28131 |
| `SPELL_BERSERK` | 26662 |
| `SPELL_SLIMEBOLT` | 32309 |

| Action | Timer / flag |
|--------|----------------|
| `PATCHWERK_BERSERK_HP_CHECK` | `true` |
| `PATCHWERK_BERSERK` | `7u * MINUTE * IN_MILLISECONDS` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/naxxramas/boss_razuvious.cpp`

SDName: Boss_Razuvious

| Spell token | Id |
|-------------|---:|
| `SPELL_UNBALANCING_STRIKE` | 26613 |
| `SPELL_DISRUPTING_SHOUT` | 29107 |
| `SPELL_HOPELESS` | 29125 |
| `SPELL_TAUNT` | 29060 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/naxxramas/boss_sapphiron.cpp`

SDName: Boss_Sapphiron

| Token | Id |
|-------|---:|
| `NPC_BLIZZARD` | 16474 |

| Spell token | Id |
|-------------|---:|
| `SPELL_DOUBLE_ATTACK` | 19818 |
| `SPELL_FROST_AURA` | 28529 |
| `SPELL_BESERK` | 26662 |
| `SPELL_CLEAVE` | 19983 |
| `SPELL_TAIL_SWEEP` | 15847 |
| `SPELL_LIFE_DRAIN` | 28542 |
| `SPELL_SUMMON_BLIZZARD_INIT` | 28560 |
| `SPELL_SUMMON_BLIZZARD` | 28561 |
| `SPELL_DRAGON_HOVER` | 18430 |
| `SPELL_ICEBOLT_INIT` | 28526 |
| `SPELL_ICEBOLT` | 28522 |
| `SPELL_ICEBOLT_IMMUNITY` | 31800 |
| `SPELL_ICEBLOCK_SUMMON` | 28535 |
| `SPELL_FROST_BREATH_DUMMY` | 30101 |
| `SPELL_FROST_BREATH` | 28524 |
| `SPELL_DESPAWN_ICEBLOCK_GO` | 28523 |
| `SPELL_SUMMON_WING_BUFFET` | 29329 |
| `SPELL_DESPAWN_WING_BUFFET` | 29330 |
| `SPELL_DESPAWN_BUFFET_EFFECT` | 29336 |

| Action | Timer / flag |
|--------|----------------|
| `SAPPHIRON_BERSERK` | `15u * MINUTE * IN_MILLISECONDS` |
| `SAPPHIRON_AIR_PHASE` | `46s` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/naxxramas/boss_thaddius.cpp`

SDName: Boss_Thaddius

| Spell token | Id |
|-------------|---:|
| `SPELL_THADIUS_SPAWN` | 28160 |
| `SPELL_THADIUS_LIGHTNING_VISUAL` | 28136 |
| `SPELL_BALL_LIGHTNING` | 28299 |
| `SPELL_CHAIN_LIGHTNING` | 28167 |
| `SPELL_POLARITY_SHIFT` | 28089 |
| `SPELL_POSITIVE_CHARGE` | 28059 |
| `SPELL_NEGATIVE_CHARGE` | 28084 |
| `SPELL_POSITIVE_CHARGE_BUFF` | 29659 |
| `SPELL_NEGATIVE_CHARGE_BUFF` | 29660 |
| `SPELL_POSITIVE_CHARGE_DAMAGE` | 28062 |
| `SPELL_NEGATIVE_CHARGE_DAMAGE` | 28085 |
| `SPELL_BESERK` | 27680 |
| `SPELL_WARSTOMP` | 28125 |
| `SPELL_MAGNETIC_PULL_A` | 28338 |
| `SPELL_MAGNETIC_PULL_B` | 28339 |
| `SPELL_STATIC_FIELD` | 28135 |
| `SPELL_POWERSURGE` | 28134 |
| `SPELL_FEUGEN_CHAIN` | 28111 |
| `SPELL_STALAGG_CHAIN` | 28096 |
| `SPELL_FEUGEN_TESLA_PASSIVE` | 28109 |
| `SPELL_STALAGG_TESLA_PASSIVE` | 28097 |
| `SPELL_SHOCK_OVERLOAD` | 28159 |
| `SPELL_TRIGGER_TESLAS` | 28359 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/naxxramas/naxxramas.cpp`

SDName: Instance_Naxxramas

| Spell token | Id |
|-------------|---:|
| `SPELL_STONEFORM` | 29154 |
| `SPELL_STEALTH_DETECTION` | 18950 |
| `SPELL_STONESKIN` | 28995 |
| `SPELL_ACID_VOLLEY` | 29325 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/naxxramas/naxxramas.h`

Encounter bits: `TYPE_ANUB_REKHAN`, `TYPE_FAERLINA`, `TYPE_MAEXXNA`, `TYPE_NOTH`, `TYPE_HEIGAN`, `TYPE_LOATHEB`, `TYPE_RAZUVIOUS`, `TYPE_GOTHIK`, `TYPE_FOUR_HORSEMEN`, `TYPE_PATCHWERK`, `TYPE_GROBBULUS`, `TYPE_GLUTH`, `TYPE_THADDIUS`, `TYPE_SAPPHIRON`, `TYPE_KELTHUZAD`

| Token | Id |
|-------|---:|
| `NPC_ANUB_REKHAN` | 15956 |
| `NPC_FAERLINA` | 15953 |
| `NPC_NAXXRAMAS_CULTIST` | 15980 |
| `NPC_NAXXRAMAS_ACOLYTE` | 15981 |
| `NPC_CORPSE_SCARAB` | 16698 |
| `NPC_ZOMBIE_CHOW` | 16360 |
| `NPC_GLUTH` | 15932 |
| `NPC_THADDIUS` | 15928 |
| `NPC_STALAGG` | 15929 |
| `NPC_FEUGEN` | 15930 |
| `NPC_TESLA_COIL` | 16218 |
| `NPC_NAXXRAMAS_TRIGGER` | 16082 |
| `NPC_TOXIC_TUNNEL` | 16400 |
| `NPC_MOGRAINE` | 16062 |
| `NPC_ZELIEK` | 16063 |
| `NPC_THANE` | 16064 |
| `NPC_BLAUMEUX` | 16065 |
| `NPC_SPIRIT_OF_MOGRAINE` | 16775 |
| `NPC_SPIRIT_OF_BLAUMEUX` | 16776 |
| `NPC_SPIRIT_OF_ZELIREK` | 16777 |
| `NPC_SPIRIT_OF_KORTHAZZ` | 16778 |
| `NPC_SAPPHIRON` | 15989 |
| `NPC_KELTHUZAD` | 15990 |
| `NPC_THE_LICHKING` | 16980 |
| `NPC_MR_BIGGLESWORTH` | 16998 |

| Spell token | Id |
|-------------|---:|
| `SPELL_SUMMON_TRAINEE_PERIODIC` | 28007 |
| `SPELL_SUMMON_KNIGHT_PERIODIC` | 28009 |
| `SPELL_SUMMON_MOUNTED_KNIGHT_PERIODIC` | 28011 |
| `SPELL_SPECTRAL_ASSAULT` | 28781 |
| `SPELL_UNRELENTING_ASSAULT` | 29874 |
| `SPELL_DARK_CHANNELING` | 21157 |
| `SPELL_CHANNEL_VISUAL` | 29423 |
| `SPELL_CLEAR_ALL_SHACKLES` | 29910 |
| `SPELL_EXPLODE` | 28433 |
| `SPELL_A_TO_ANCHOR_1` | 27892 |
| `SPELL_B_TO_ANCHOR_1` | 27928 |
| `SPELL_C_TO_ANCHOR_1` | 27935 |
| `SPELL_A_TO_ANCHOR_2` | 27893 |
| `SPELL_B_TO_ANCHOR_2` | 27929 |
| `SPELL_C_TO_ANCHOR_2` | 27936 |
| `SPELL_A_TO_SKULL` | 27915 |
| `SPELL_B_TO_SKULL` | 27931 |
| `SPELL_C_TO_SKULL` | 27937 |
| `SPELL_CHOOSE_RANDOM_SKULL_PILE_A` | 27896 |
| `SPELL_CHOOSE_RANDOM_SKULL_PILE_B` | 27930 |
| `SPELL_CHOOSE_RANDOM_SKULL_PILE_C` | 27938 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

