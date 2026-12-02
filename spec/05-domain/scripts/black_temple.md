# Black Temple

Map **564**. Source folder `scripts/outland/black_temple`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `outland/black_temple/black_temple.cpp`

SDName: Instance_Black_Temple

ScriptNames: `instance_black_temple`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/black_temple/black_templeScripts.cpp`

SDName: Black_Temple

ScriptNames: `npc_greater_shadowfiend`, `npc_bonechewer_brawler`, `npc_bonechewer_combatant`

| Token | Id |
|-------|---:|
| `NPC_BONECHEWER_BRAWLER` | 23222 |
| `NPC_BONECHEWER_COMBATANT` | 23239 |

| Spell token | Id |
|-------------|---:|
| `SPELL_COMBAT_RAGE` | 41251 |
| `SPELL_FRENZY` | 41254 |
| `SPELL_ENRAGE` | 8269 |
| `SPELL_CHAOTIC_CHARGE` | 41033 |
| `SPELL_FOCUSED` | 40085 |

| Action | Timer / flag |
|--------|----------------|
| `BONECHEWER_STOP_EVENT` | `true` |
| `BONECHEWER_ENRAGE` | `true` |
| `BONECHEWER_FRENZY` | `7000, 14000` |
| `BONECHEWER_STOP_EVENT` | `true` |
| `BONECHEWER_ENRAGE` | `true` |
| `BONECHEWER_FRENZY` | `5000, 7000` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/black_temple/boss_bloodboil.cpp`

SDName: Boss_Bloodboil

ScriptNames: `boss_gurtogg_bloodboil`

| Spell token | Id |
|-------------|---:|
| `SPELL_HIT_CHANCE` | 43689 |
| `SPELL_FEL_ACID_1` | 40508 |
| `SPELL_ARCING_SMASH_1` | 40457 |
| `SPELL_EJECT_1` | 40486 |
| `SPELL_ACIDIC_WOUND` | 40484 |
| `SPELL_BLOODBOIL` | 42005 |
| `SPELL_BEWILDERING_STRIKE` | 40491 |
| `SPELL_FEL_GEYSER_TARGETING` | 40606 |
| `SPELL_FEL_GEYSER` | 40591 |
| `SPELL_FEL_GEYSER_SUMMON` | 40569 |
| `SPELL_FEL_GEYSER_DAMAGE` | 40593 |
| `SPELL_BIRTH_NO_VISUAL` | 40031 |
| `SPELL_FEL_ACID_2` | 40595 |
| `SPELL_ARCING_SMASH_2` | 40599 |
| `SPELL_EJECT_2` | 40597 |
| `SPELL_INSIGNIFIGANCE` | 40618 |
| `SPELL_FEL_RAGE` | 40594 |
| `SPELL_FEL_RAGE_PLAYER_1` | 40604 |
| `SPELL_FEL_RAGE_PLAYER_2` | 40616 |
| `SPELL_FEL_RAGE_PLAYER_3` | 41625 |
| `SPELL_FEL_RAGE_PLAYER_4` | 46787 |
| `SPELL_TAUNT_GURTOGG` | 40603 |
| `SPELL_CHARGE` | 40602 |
| `SPELL_BERSERK` | 27680 |

| Action | Timer / flag |
|--------|----------------|
| `GURTOGG_ACTION_CHANGE_PHASE` | `GetInitialActionTimer(GURTOGG_ACTION_CHANGE_PHASE)` |
| `GURTOGG_ACTION_BERSERK` | `GetInitialActionTimer(GURTOGG_ACTION_BERSERK)` |
| `GURTOGG_ACTION_BLOODBOIL` | `GetInitialActionTimer(GURTOGG_ACTION_BLOODBOIL)` |
| `GURTOGG_ACTION_ARCING_SMASH` | `GetInitialActionTimer(GURTOGG_ACTION_ARCING_SMASH)` |
| `GURTOGG_ACTION_FEL_ACID` | `GetInitialActionTimer(GURTOGG_ACTION_FEL_ACID)` |
| `GURTOGG_ACTION_BEWILDERING_STRIKE` | `GetInitialActionTimer(GURTOGG_ACTION_BEWILDERING_STRIKE)` |
| `GURTOGG_ACTION_EJECT` | `GetInitialActionTimer(GURTOGG_ACTION_EJECT)` |
| `GURTOGG_ACTION_CHARGE` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/black_temple/boss_illidan.cpp`

SDName: Boss_Illidan_Stormrage

ScriptNames: `boss_illidan_stormrage`, `npc_akama_illidan`, `boss_maiev_shadowsong`, `mob_flame_of_azzinoth`, `mob_blade_of_azzinoth`, `mob_cage_trap_trigger`, `mob_shadow_demon`, `npc_parasitic_shadowfiend`, `go_cage_trap`

| Token | Id |
|-------|---:|
| `NPC_FLAME_CRASH` | 23336 |
| `NPC_PARASITIC_SHADOWFIEND` | 23498 |
| `NPC_BLADE_OF_AZZINOTH` | 22996 |
| `NPC_FLAME_OF_AZZINOTH` | 22997 |
| `NPC_ILLIDAN_TARGET` | 23070 |
| `NPC_DEMON_FIRE` | 23069 |
| `NPC_BLAZE` | 23259 |
| `NPC_SHADOW_DEMON` | 23375 |
| `NPC_CAGE_TRAP_DISTURB_TRIGGER` | 23304 |
| `NPC_CAGE_TRAP_TRIGGER_1` | 23292 |
| `NPC_CAGE_TRAP_TRIGGER_2` | 23293 |
| `NPC_CAGE_TRAP_TRIGGER_3` | 23294 |
| `NPC_CAGE_TRAP_TRIGGER_4` | 23295 |
| `NPC_CAGE_TRAP_TRIGGER_5` | 23296 |
| `NPC_CAGE_TRAP_TRIGGER_6` | 23297 |
| `NPC_CAGE_TRAP_TRIGGER_7` | 23298 |
| `NPC_CAGE_TRAP_TRIGGER_8` | 23299 |
| `GO_CAGE_TRAP` | 185916 |

| Spell token | Id |
|-------------|---:|
| `SPELL_SHEAR` | 41032 |
| `SPELL_FLAME_CRASH` | 40832 |
| `SPELL_DRAW_SOUL` | 40904 |
| `SPELL_PARASITIC_SHADOWFIEND_BOSS` | 41917 |
| `SPELL_SUMMON_PARASITICS` | 41915 |
| `SPELL_AGONIZING_FLAMES` | 40834 |
| `SPELL_FRENZY` | 40683 |
| `SPELL_THROW_GLAIVE` | 39635 |
| `SPELL_THROW_GLAIVE_VISUAL` | 39849 |
| `SPELL_GLAIVE_RETURNS` | 39873 |
| `SPELL_FIREBALL` | 40598 |
| `SPELL_DARK_BARRAGE` | 40585 |
| `SPELL_EYE_BLAST_DUMMY` | 39908 |
| `SPELL_DEMON_TRANSFORM_1` | 40511 |
| `SPELL_DEMON_TRANSFORM_2` | 40398 |
| `SPELL_DEMON_TRANSFORM_3` | 40510 |
| `SPELL_DEMON_FORM` | 40506 |
| `SPELL_SHADOW_BLAST` | 41078 |
| `SPELL_FLAME_BURST` | 41126 |
| `SPELL_SUMMON_SHADOW_DEMONS` | 41117 |
| `SPELL_KNEEL_INTRO` | 39656 |
| `SPELL_SUMMMON_MAIEV` | 40403 |
| `SPELL_TELEPORT_MAIEV` | 41221 |
| `SPELL_SHADOW_PRISON` | 40647 |
| `SPELL_CAGE_TRAP` | 40693 |
| `SPELL_DEATH` | 41218 |
| `SPELL_BERSERK` | 45078 |
| `SPELL_PASSIVE_HIT` | 43689 |
| `SPELL_EMOTE_TALK_QUESTION` | 41616 |
| `SPELL_AKAMA_DOOR_FAIL` | 41271 |
| `SPELL_AKAMA_DOOR_CHANNEL` | 41268 |
| `SPELL_DEATHSWORN_DOOR_CHANNEL` | 41269 |
| `SPELL_HEALING_POTION` | 40535 |
| `SPELL_CHAIN_LIGHTNING` | 40536 |
| `SPELL_AKAMA_DESPAWN` | 41242 |
| `SPELL_ARCANE_EXPL_VISUAL` | 35426 |
| `SPELL_SHADOW_STRIKE` | 40685 |
| `SPELL_THROW_DAGGER` | 41152 |
| `SPELL_CAGE_TRAP_SUMMON` | 40694 |
| `SPELL_TELEPORT_VISUAL` | 41236 |

| Action | Timer / flag |
|--------|----------------|
| `ILLIDAN_ACTION_BERSERK` | `1500000u` |
| `ILLIDAN_ACTION_AKAMA` | `true` |
| `ILLIDAN_ACTION_PHASE_2` | `true` |
| `ILLIDAN_ACTION_PHASE_3` | `false` |
| `ILLIDAN_ACTION_PHASE_5` | `true` |
| `ILLIDAN_ACTION_TRANSFORM` | `true` |
| `ILLIDAN_ACTION_ENRAGE` | `true` |
| `ILLIDAN_ACTION_TRAP` | `true` |
| `ILLIDAN_ACTION_SHADOW_DEMON` | `true` |
| `ILLIDAN_ACTION_FLAME_BURST` | `true` |
| `ILLIDAN_ACTION_SHADOW_BLAST` | `true` |
| `ILLIDAN_ACTION_AGONISING_FLAMES` | `true` |
| `ILLIDAN_ACTION_EYE_BLAST` | `true` |
| `ILLIDAN_ACTION_DARK_BARRAGE` | `true` |
| `ILLIDAN_ACTION_FIREBALL` | `true` |
| `ILLIDAN_ACTION_SHADOW_FIEND` | `true` |
| `ILLIDAN_ACTION_FLAME_CRASH` | `true` |
| `ILLIDAN_ACTION_SHEAR` | `true` |
| `ILLIDAN_ACTION_DRAW_SOUL` | `true` |
| `AKAMA_ACTION_CHAIN_LIGHTNING` | `true` |
| `AKAMA_ACTION_HEAL` | `0u` |
| `MAIEV_ACTION_SHADOW_STRIKE` | `4000, 8000` |
| `MAIEV_ACTION_THROW_DAGGER` | `6000, 10000` |
| `MAIEV_ACTION_TAUNT` | `40000, 60000` |
| `FLAME_ACTION_WRATH_CHECK` | `3000u` |
| `FLAME_ACTION_FLAME_BLAST` | `9500u, 10000u` |
| `FLAME_ACTION_SUMMON_BLAZE` | `9500u, 10000u` |
| `FLAME_ACTION_CHARGE` | `10000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/black_temple/boss_mother_shahraz.cpp`

SDName: Boss_Mother_Shahraz

ScriptNames: `boss_mother_shahraz`

| Spell token | Id |
|-------------|---:|
| `SPELL_SINFUL_PERIODIC` | 40862 |
| `SPELL_SINISTER_PERIODIC` | 40863 |
| `SPELL_VILE_PERIODIC` | 40865 |
| `SPELL_WICKED_PERIODIC` | 40866 |
| `SPELL_RANDOM_PERIODIC` | 40867 |
| `SPELL_FATAL_ATTRACTION` | 40869 |
| `SPELL_SILENCING_SHRIEK` | 40823 |
| `SPELL_SABER_LASH_PROC` | 40816 |
| `SPELL_FRENZY` | 23537 |
| `SPELL_BERSERK` | 45078 |

| Action | Timer / flag |
|--------|----------------|
| `SHAHRAZ_ACTION_BERSERK` | `GetInitialActionTimer(SHAHRAZ_ACTION_BERSERK)` |
| `SHAHRAZ_ACTION_FRENZY` | `true` |
| `SHAHRAZ_ACTION_FATAL_ATTRACTION` | `GetInitialActionTimer(SHAHRAZ_ACTION_FATAL_ATTRACTION)` |
| `SHAHRAZ_ACTION_BEAM` | `GetInitialActionTimer(SHAHRAZ_ACTION_BEAM)` |
| `SHAHRAZ_ACTION_SHRIEK` | `GetInitialActionTimer(SHAHRAZ_ACTION_SHRIEK)` |
| `SHAHRAZ_ACTION_PRISMATIC_SHIELD` | `GetInitialActionTimer(SHAHRAZ_ACTION_PRISMATIC_SHIELD)` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/black_temple/boss_reliquary_of_souls.cpp`

SDName: Boss_Reliquary_of_Souls

ScriptNames: `boss_reliquary_of_souls`, `boss_essence_of_suffering`, `boss_essence_of_desire`, `boss_essence_of_anger`, `npc_enslaved_soul`, `npc_reliquary_LOS_aggro_trigger`, `npc_reliquary_combat_trigger`

| Token | Id |
|-------|---:|
| `NPC_ESSENCE_SUFFERING` | 23418 |
| `NPC_ESSENCE_DESIRE` | 23419 |
| `NPC_ESSENCE_ANGER` | 23420 |

| Spell token | Id |
|-------------|---:|
| `SPELL_AURA_OF_SUFFERING` | 41292 |
| `SPELL_AURA_OF_SUFFERING_ARMOR` | 42017 |
| `SPELL_SUFFERING_PASSIVE` | 41296 |
| `SPELL_SUFFERING_PASSIVE_2` | 41623 |
| `SPELL_ENRAGE` | 41305 |
| `SPELL_SOUL_DRAIN` | 41303 |
| `SPELL_AURA_OF_DESIRE` | 41350 |
| `SPELL_AURA_OF_DESIRE_SELF_DMG` | 41352 |
| `SPELL_RUNE_SHIELD` | 41431 |
| `SPELL_DEADEN` | 41410 |
| `SPELL_SPIRIT_SHOCK` | 41426 |
| `SPELL_AURA_OF_ANGER` | 41337 |
| `SPELL_SEETHE` | 41364 |
| `SPELL_SOUL_SCREAM` | 41545 |
| `SPELL_SPITE` | 41376 |
| `SPELL_SUMMON_ESSENCE_SUFFERING` | 41488 |
| `SPELL_SUMMON_ESSENCE_DESIRE` | 41493 |
| `SPELL_SUMMON_ESSENCE_ANGER` | 41496 |
| `SPELL_SUMMON_ENSLAVED_SOUL` | 41537 |
| `SPELL_SUBMERGE_VISUAL` | 28819 |
| `SPELL_ENSLAVED_SOUL_PASSIVE` | 41535 |
| `SPELL_SOUL_RELEASE` | 41542 |

| Action | Timer / flag |
|--------|----------------|
| `SUFFERING_ACTION_ENRAGE` | `GetInitialActionTimer(SUFFERING_ACTION_ENRAGE)` |
| `SUFFERING_ACTION_SOUL_DRAIN` | `GetInitialActionTimer(SUFFERING_ACTION_SOUL_DRAIN)` |
| `DESIRE_ACTION_RUNE_SHIELD` | `GetInitialActionTimer(DESIRE_ACTION_RUNE_SHIELD)` |
| `DESIRE_ACTION_DEADEN` | `GetInitialActionTimer(DESIRE_ACTION_DEADEN)` |
| `DESIRE_ACTION_SPIRIT_SHOCK` | `GetInitialActionTimer(DESIRE_ACTION_SPIRIT_SHOCK)` |
| `ANGER_ACTION_SOUL_SCREAM` | `GetInitialActionTimer(ANGER_ACTION_SOUL_SCREAM)` |
| `ANGER_ACTION_SPITE` | `GetInitialActionTimer(ANGER_ACTION_SPITE)` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/black_temple/boss_shade_of_akama.cpp`

SDName: Boss_Shade_of_Akama

ScriptNames: `npc_akama_shade`, `boss_shade_of_akama`, `mob_ashtongue_channeler`, `mob_ashtongue_sorcerer`, `npc_creature_generator`

| Token | Id |
|-------|---:|
| `NPC_ASH_SORCERER` | 23215 |
| `NPC_ASH_DEFENDER` | 23216 |
| `NPC_ASH_ELEMENTAL` | 23523 |
| `NPC_ASH_ROGUE` | 23318 |
| `NPC_ASH_SPIRITBIND` | 23524 |
| `NPC_ASH_BROKEN` | 23319 |

| Spell token | Id |
|-------------|---:|
| `SPELL_STEALTH` | 34189 |
| `SPELL_DESTRUCTIVE_POISON` | 40874 |
| `SPELL_CHAIN_LIGHTNING` | 39945 |
| `SPELL_AKAMA_SOUL_CHANNEL` | 40447 |
| `SPELL_AKAMA_SOUL_RETRIEVE` | 40902 |
| `SPELL_AKAMA_SOUL_EXPEL_CHANNEL` | 40927 |
| `SPELL_ASHTONGUE_WAVE_B` | 42035 |
| `SPELL_ASHTONGUE_WAVE_A` | 42073 |
| `SPELL_SUMMON_DEFENDER` | 40474 |
| `SPELL_SUMMON_SORCERER` | 40476 |
| `SPELL_THREAT` | 41602 |
| `SPELL_FIXATE` | 40607 |
| `SPELL_SHADE_SOUL_CHANNEL` | 40401 |
| `SPELL_SUMMON_SHADE_TRIGGER` | 40955 |

| Action | Timer / flag |
|--------|----------------|
| `AKAMA_ACTION_LOW_HEALTH` | `true` |
| `AKAMA_ACTION_DESTRUCTIVE_POISON` | `true` |
| `AKAMA_ACTION_CHAIN_LIGHTNING` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/black_temple/boss_supremus.cpp`

SDName: Boss_Supremus

ScriptNames: `boss_supremus`

| Token | Id |
|-------|---:|
| `NPC_VOLCANO` | 23085 |
| `NPC_STALKER` | 23095 |

| Spell token | Id |
|-------------|---:|
| `SPELL_BERSERK` | 45078 |
| `SPELL_HATEFUL_STRIKE_PRIMER` | 41925 |
| `SPELL_HATEFUL_STRIKE` | 41926 |
| `SPELL_MOLTEN_PUNCH` | 40126 |
| `SPELL_MOLTEN_FLAME` | 40980 |
| `SPELL_CHARGE` | 41581 |
| `SPELL_VOLCANIC_ERUPTION` | 40276 |
| `SPELL_SNARE_SELF` | 41922 |
| `SPELL_RANDOM_TARGET` | 41951 |
| `SPELL_VOLCANIC_ERUPTION_SELF` | 40117 |
| `SPELL_TARGET_RANDOM_LOCATION` | 40118 |
| `SPELL_VOLCANO_AOE` | 42052 |
| `SPELL_TRIGGER_VOLCANO_AOE` | 42055 |

| Action | Timer / flag |
|--------|----------------|
| `SUPREMUS_ACTION_PHASE_SWITCH` | `GetInitialActionTimer(SUPREMUS_ACTION_PHASE_SWITCH)` |
| `SUPREMUS_ACTION_BERSERK` | `GetInitialActionTimer(SUPREMUS_ACTION_BERSERK)` |
| `SUPREMUS_ACTION_MOLTEN_PUNCH` | `GetInitialActionTimer(SUPREMUS_ACTION_MOLTEN_PUNCH)` |
| `SUPREMUS_ACTION_VOLCANIC_ERUPTION` | `true` |
| `SUPREMUS_ACTION_SWITCH_TARGET` | `true` |
| `SUPREMUS_ACTION_HATEFUL_STRIKE` | `GetInitialActionTimer(SUPREMUS_ACTION_HATEFUL_STRIKE)` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/black_temple/boss_teron_gorefiend.cpp`

SDName: Boss_Teron_Gorefiend

ScriptNames: `boss_teron_gorefiend`, `npc_doom_blossom`, `npc_shadow_construct`, `at_teron_gorefiend`

| Token | Id |
|-------|---:|
| `NPC_DOOM_BLOSSOM` | 23123 |

| Spell token | Id |
|-------------|---:|
| `SPELL_INCINERATE` | 40239 |
| `SPELL_CRUSHING_SHADOWS` | 40243 |
| `SPELL_SHADOW_OF_DEATH` | 40251 |
| `SPELL_BERSERK` | 45078 |
| `SPELL_SUMMON_DOOM_BLOSSOM` | 40188 |
| `SPELL_SUMMON_SPIRIT` | 40266 |
| `SPELL_SPIRITUAL_VENGEANCE` | 40268 |
| `SPELL_SUMMON_SKELETON_1` | 40270 |
| `SPELL_SUMMON_SKELETON_2` | 41948 |
| `SPELL_SUMMON_SKELETON_3` | 41949 |
| `SPELL_SUMMON_SKELETON_4` | 41950 |
| `SPELL_DESTROY_SPIRIT` | 41626 |
| `SPELL_DESTROY_ALL_SPIRITS` | 44659 |
| `SPELL_SHADOW_OF_DEATH_REMOVE` | 41999 |
| `SPELL_POSSESS_SPIRIT_IMMUNE` | 40282 |
| `SPELL_SHADOWY_CONSTRUCT` | 40326 |
| `SPELL_ATROPHY` | 40327 |
| `SPELL_SHADOW_STRIKES` | 40334 |
| `SPELL_SUMMON_BLOSSOM_MOVE_TARGET` | 40186 |
| `SPELL_SHADOW_BOLT` | 40185 |

| Action | Timer / flag |
|--------|----------------|
| `GOREFIEND_ACTION_DOOM_BLOSSOM` | `GetInitialActionTimer(GOREFIEND_ACTION_DOOM_BLOSSOM)` |
| `GOREFIEND_ACTION_INCINERATE` | `GetInitialActionTimer(GOREFIEND_ACTION_INCINERATE)` |
| `GOREFIEND_ACTION_SHADOW_OF_DEATH` | `GetInitialActionTimer(GOREFIEND_ACTION_SHADOW_OF_DEATH)` |
| `GOREFIEND_ACTION_CRUSHING_SHADOWS` | `GetInitialActionTimer(GOREFIEND_ACTION_CRUSHING_SHADOWS)` |
| `GOREFIEND_ACTION_BERSERK` | `GetInitialActionTimer(GOREFIEND_ACTION_BERSERK)` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/black_temple/boss_warlord_najentus.cpp`

SDName: Boss_Warlord_Najentus

ScriptNames: `boss_najentus`

| Spell token | Id |
|-------------|---:|
| `SPELL_CRASHINGWAVE` | 40100 |
| `SPELL_NEEDLE_SPINE_TARGETING` | 39992 |
| `SPELL_TIDAL_BURST` | 39878 |
| `SPELL_TIDAL_SHIELD` | 39872 |
| `SPELL_IMPALING_SPINE` | 39837 |
| `SPELL_CREATE_NAJENTUS_SPINE` | 39956 |
| `SPELL_HURL_SPINE` | 39948 |
| `SPELL_BERSERK` | 26662 |
| `SPELL_DOUBLE_ATTACK` | 19818 |

| Action | Timer / flag |
|--------|----------------|
| `NAJENTUS_ACTION_TIDAL_SHIELD` | `GetInitialActionTimer(NAJENTUS_ACTION_TIDAL_SHIELD)` |
| `NAJENTUS_ACTION_ENRAGE` | `GetInitialActionTimer(NAJENTUS_ACTION_ENRAGE)` |
| `NAJENTUS_ACTION_IMPALING_SPINE` | `GetInitialActionTimer(NAJENTUS_ACTION_IMPALING_SPINE)` |
| `NAJENTUS_ACTION_NEEDLE_SPINE` | `GetInitialActionTimer(NAJENTUS_ACTION_NEEDLE_SPINE)` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/black_temple/illidari_council.cpp`

SDName: Illidari_Council

ScriptNames: `mob_illidari_council`, `mob_blood_elf_council_voice_trigger`, `boss_gathios_the_shatterer`, `boss_lady_malande`, `boss_veras_darkshadow`, `boss_high_nethermancer_zerevor`

| Spell token | Id |
|-------------|---:|
| `SPELL_FLAMESTRIKE` | 41481 |
| `SPELL_BLIZZARD` | 41482 |
| `SPELL_ARCANE_BOLT` | 41483 |
| `SPELL_ARCANE_EXPLOSION` | 41524 |
| `SPELL_DAMPEN_MAGIC` | 41478 |
| `SPELL_EMPOWERED_SMITE` | 41471 |
| `SPELL_CIRCLE_OF_HEALING` | 41455 |
| `SPELL_REFLECTIVE_SHIELD` | 41475 |
| `SPELL_DIVINE_WRATH` | 41472 |
| `SPELL_BLESS_PROTECTION` | 41450 |
| `SPELL_BLESS_SPELLWARD` | 41451 |
| `SPELL_CONSECRATION` | 41541 |
| `SPELL_HAMMER_OF_JUSTICE` | 41468 |
| `SPELL_SEAL_OF_COMMAND` | 41469 |
| `SPELL_SEAL_OF_BLOOD` | 41459 |
| `SPELL_CHROMATIC_AURA` | 41453 |
| `SPELL_DEVOTION_AURA` | 41452 |
| `SPELL_JUDGMENT` | 41467 |
| `SPELL_DEADLY_STRIKE` | 41480 |
| `SPELL_DEADLY_POISON` | 41485 |
| `SPELL_ENVENOM` | 41487 |
| `SPELL_VANISH_TELEPORT` | 41479 |
| `SPELL_VANISH` | 41476 |
| `SPELL_INSTANT_SPAWN` | 40031 |
| `SPELL_ENVENOM_DUMMY_1` | 41509 |
| `SPELL_ENVENOM_DUMMY_2` | 41510 |
| `SPELL_BERSERK` | 45078 |
| `SPELL_BALANCE_OF_POWER` | 41341 |
| `SPELL_SHARED_RULE_DAM` | 41342 |
| `SPELL_SHARED_RULE_HEAL` | 41343 |
| `SPELL_EMPYREAL_EQUIVALENCY` | 41333 |
| `SPELL_EMPYREAL_BALANCE` | 41499 |
| `SPELL_QUIET_SUICIDE` | 3617 |

| Action | Timer / flag |
|--------|----------------|
| `GATHIOS_ACTION_JUDGEMENT` | `true` |
| `GATHIOS_ACTION_SEAL` | `0u` |
| `GATHIOS_ACTION_AURA` | `5000, 6000` |
| `GATHIOS_ACTION_BLESSING` | `19000, 26000` |
| `GATHIOS_ACTION_CONSECRATION` | `10000u` |
| `GATHIOS_ACTION_HAMMER_OF_JUSTICE` | `10000, 10000` |
| `ZEREVOR_ACTION_BLIZZARD` | `10000, 20000` |
| `ZEREVOR_ACTION_FLAMESTRIKE` | `10000, 20000` |
| `ZEREVOR_ACTION_ARCANE_BOLT` | `3000u` |
| `ZEREVOR_ACTION_DAMPEN_MAGIC` | `2000u` |
| `ZEREVOR_ACTION_ARCANE_EXPLOSION` | `13000u` |
| `MALANDE_ACTION_EMPOWERED_SMITE` | `0u` |
| `MALANDE_ACTION_CIRCLE_OF_HEALING` | `20000u` |
| `MALANDE_ACTION_DIVINE_WRATH` | `10000, 18000` |
| `MALANDE_ACTION_REFLECTIVE_SHIELD` | `26000, 32000` |
| `VERAS_ACTION_VANISH` | `10000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

