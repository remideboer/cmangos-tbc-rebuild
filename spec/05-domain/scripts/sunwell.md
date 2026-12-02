# Sunwell Plateau

Map **580**. Source folder `scripts/eastern_kingdoms/sunwell_plateau`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `eastern_kingdoms/sunwell_plateau/boss_brutallus.cpp`

SDName: Boss_Brutallus

ScriptNames: `boss_brutallus`, `at_madrigosa`

| Token | Id |
|-------|---:|
| `NPC_BRUTALLUS_DEATH_CLOUD` | 25703 |

| Spell token | Id |
|-------------|---:|
| `SPELL_METEOR_SLASH` | 45150 |
| `SPELL_BURN` | 45141 |
| `SPELL_BURN_DAMAGE` | 46394 |
| `SPELL_STOMP` | 45185 |
| `SPELL_BERSERK` | 26662 |
| `SPELL_SUMMON_DEATH_CLOUD` | 45884 |
| `SPELL_DUAL_WEILD_PASSIVE` | 42459 |
| `SPELL_TAUNT_HIT_CHANCE` | 45210 |
| `SPELL_BRUTALLUS_DEATH_CLOUD` | 45212 |
| `SPELL_FELBLAZE_PREVIZUAL` | 44885 |
| `SPELL_SUMMON_FELBLAZE` | 45069 |
| `SPELL_FROST_BLAST` | 45203 |
| `SPELL_FREEZE` | 46609 |
| `SPELL_FREEZE_USE_GO` | 46610 |
| `SPELL_FROSTBOLT` | 44843 |
| `SPELL_FROST_BREATH` | 45065 |
| `SPELL_ENCAPSULATE` | 44883 |
| `SPELL_FEL_FIREBALL` | 44844 |
| `SPELL_CLEAR_DEBUFFS` | 34098 |
| `SPELL_FLAME_RING` | 44874 |
| `SPELL_CHARGE` | 44884 |
| `SPELL_BREAK_ICE` | 46637 |
| `SPELL_ARCANE_EXPLOSION_VISUAL` | 35426 |
| `SPELL_FULL_HEAL` | 17683 |
| `SPELL_PERMANENT_FEIGN_DEATH` | 29266 |
| `SPELL_SELF_STUN` | 45066 |

| Action | Timer / flag |
|--------|----------------|
| `BRUTALLUS_BERSERK` | `uint32(6 * MINUTE * IN_MILLISECONDS)` |
| `BRUTALLUS_SLASH` | `11000u` |
| `BRUTALLUS_STOMP` | `30000u` |
| `BRUTALLUS_BURN` | `20000u` |
| `BRUTALLUS_LOVE` | `10000, 17000` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/sunwell_plateau/boss_eredar_twins.cpp`

SDName: boss_eredar_twins

ScriptNames: `boss_alythess`, `boss_sacrolash`, `npc_shadow_image`

| Spell token | Id |
|-------------|---:|
| `SPELL_TWINS_ENRAGE` | 46587 |
| `SPELL_EMPOWER` | 45366 |
| `SPELL_DARK_FLAME` | 45345 |
| `SPELL_DARK_TOUCHED` | 45347 |
| `SPELL_SHADOW_BLADES` | 45248 |
| `SPELL_SHADOW_NOVA` | 45329 |
| `SPELL_CONFOUNDING_BLOW` | 45256 |
| `SPELL_SHADOW_NOVA_UNK` | 45332 |
| `SPELL_DUAL_WEILD` | 42459 |
| `SPELL_SHADOWFORM` | 45455 |
| `SPELL_SUMMON_SHADOW_IMAGES` | 45258 |
| `SPELL_SHADOWFURY` | 45270 |
| `SPELL_DARK_STRIKE` | 45271 |
| `SPELL_SHADOWSTEP` | 45273 |
| `SPELL_IMAGE_VISUAL` | 45263 |
| `SPELL_PYROGENICS` | 45230 |
| `SPELL_FLAME_TOUCHED` | 45348 |
| `SPELL_CONFLAGRATION` | 45342 |
| `SPELL_CONFLAGRATION_TICK` | 46768 |
| `SPELL_BLAZE` | 45235 |
| `SPELL_BLAZE_SUMMON` | 45236 |
| `SPELL_FLAME_SEAR` | 46771 |
| `SPELL_CONFLAGRATION_UNK` | 45333 |
| `SPELL_FIREFORM` | 45457 |
| `SPELL_DARK_FLAME_AURA_ALYTHESS` | 47300 |
| `SPELL_DARK_FLAME_AURA_SCAROLASH` | 45343 |
| `SPELL_BURN` | 45246 |
| `SPELL_INSTAKILL_TWINS` | 29878 |

| Action | Timer / flag |
|--------|----------------|
| `ALYTHESS_ENRAGE` | `uint32(6 * MINUTE * IN_MILLISECONDS)` |
| `ALYTHESS_PYROGENICS` | `20000, 27000` |
| `ALYTHESS_CONFLAGRATION` | `15000u` |
| `ALYTHESS_BLAZE` | `1000u` |
| `ALYTHESS_FLAME_SEAR` | `10000u` |
| `SACROLASH_ENRAGE` | `uint32(6 * MINUTE * IN_MILLISECONDS)` |
| `SACROLASH_SHADOW_NOVA` | `35000u` |
| `SACROLASH_CONFOUNDING_BLOW` | `25000, 27000` |
| `SACROLASH_SHADOW_BLADES` | `10000, 11000` |
| `SACROLASH_SUMMON_SHADOW_IMAGE` | `10000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/sunwell_plateau/boss_felmyst.cpp`

SDName: boss_felmyst

ScriptNames: `boss_felmyst`, `npc_demonic_vapor`

| Spell token | Id |
|-------------|---:|
| `SPELL_FELBLAZE_VISUAL` | 45068 |
| `SPELL_NOXIOUS_FUMES` | 47002 |
| `SPELL_SOUL_SEVER` | 45918 |
| `SPELL_SOUL_SEVER_INSTAKILL` | 45917 |
| `SPELL_BERSERK` | 26662 |
| `SPELL_CLEAVE` | 19983 |
| `SPELL_CORROSION` | 45866 |
| `SPELL_GAS_NOVA` | 45855 |
| `SPELL_ENCAPSULATE` | 45665 |
| `SPELL_ENCAPSULATE_CHANNEL` | 45661 |
| `SPELL_SUMMON_VAPOR` | 45391 |
| `SPELL_VAPOR_SPAWN_TRIGGER` | 45388 |
| `SPELL_SPEED_BURST` | 45495 |
| `SPELL_TRIGGER_TOP_STRAFE` | 45586 |
| `SPELL_TRIGGER_MIDDLE_STRAFE` | 45622 |
| `SPELL_TRIGGER_BOTTOM_STRAFE` | 45623 |
| `SPELL_STRAFE_TOP` | 45585 |
| `SPELL_STRAFE_MIDDLE` | 45633 |
| `SPELL_STRAFE_BOTTOM` | 45635 |
| `SPELL_DEMONIC_VAPOR_PER` | 45411 |
| `SPELL_DEMONIC_VAPOR` | 45399 |
| `SPELL_FOG_OF_CORRUPTION_CHARM` | 45717 |
| `SPELL_FOG_OF_CORRUPTION_BUFF` | 45726 |
| `SPELL_DUMMY_NUKE` | 21912 |

| Action | Timer / flag |
|--------|----------------|
| `FELMYST_BERSERK` | `uint32(10 * MINUTE * IN_MILLISECONDS)` |
| `FELMYST_PHASE_CHANGE` | `60000u` |
| `FELMYST_ENCAPSULATE` | `20000, 30000` |
| `FELMYST_CORROSION` | `13000u, 16000u` |
| `FELMYST_CLEAVE` | `5000, 14000` |
| `FELMYST_GAS_NOVA` | `18000, 20000` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/sunwell_plateau/boss_kalecgos.cpp`

SDName: Boss_Kalecgos

ScriptNames: `boss_kalecgos`, `boss_sathrovarr`, `boss_kalecgos_humanoid`

| Spell token | Id |
|-------------|---:|
| `SPELL_SPECTRAL_BLAST` | 44869 |
| `SPELL_SPECTRAL_REALM_NOTIFY` | 44845 |
| `SPELL_ARCANE_BUFFET` | 45018 |
| `SPELL_FROST_BREATH` | 44799 |
| `SPELL_TAIL_LASH` | 45122 |
| `SPELL_CRAZED_RAGE` | 44807 |
| `SPELL_CRAZED_RAGE_BUFF` | 44806 |
| `SPELL_SPECTRAL_REALM` | 44811 |
| `SPELL_SPECTRAL_REALM_FORCE_F` | 44852 |
| `SPELL_TELEPORT_SPECTRAL_REALM` | 46019 |
| `SPELL_SPECTRAL_BLAST_IMPACT` | 44866 |
| `SPELL_SPECTRAL_BLAST_VISUAL` | 46648 |
| `SPELL_CURSE_OF_BOUNDLESS_AGONY_REMOVAL` | 45050 |
| `SPELL_HEROIC_STRIKE` | 45026 |
| `SPELL_REVITALIZE` | 45027 |
| `SPELL_SPECTRAL_INVISIBILITY` | 44801 |
| `SPELL_CORRUPTING_STRIKE` | 45029 |
| `SPELL_CURSE_OF_BOUNDLESS_AGONY` | 45032 |
| `SPELL_SHADOW_BOLT_VOLLEY` | 45031 |
| `SPELL_BANISH` | 44836 |
| `SPELL_INSTAKILL_SELF` | 29878 |
| `SPELL_CURSE_OF_BOUNDLESS_AGONY_FRIENDLY` | 45034 |
| `SPELL_COBA_ANIM_1` | 45083 |
| `SPELL_COBA_ANIM_2` | 45084 |
| `SPELL_COBA_ANIM_3` | 45085 |

| Action | Timer / flag |
|--------|----------------|
| `KALECGOS_ENRAGE` | `true` |
| `KALECGOS_ARCANE_BUFFET` | `8000u` |
| `KALECGOS_FROST_BREATH` | `24000u` |
| `KALECGOS_WILD_MAGIC` | `6000u` |
| `KALECGOS_SPECTRAL_BLAST` | `15000, 18000` |
| `KALECGOS_TAIL_LASH` | `5000u` |
| `SATHROVARR_ENRAGE` | `true` |
| `SATHROVARR_CURSE_OF_BOUNDLESS_AGONY` | `40000u` |
| `SATHROVARR_SHADOW_BOLT_VOLLEY` | `10000u` |
| `SATHROVARR_CORRUPTING_STRIKE` | `5000u` |
| `KALEC_YELL_75` | `true` |
| `KALEC_YELL_50` | `true` |
| `KALEC_YELL_25` | `true` |
| `KALEC_REVITALIZE` | `30000u` |
| `KALEC_HEROIC_STRIKE` | `8000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/sunwell_plateau/boss_kiljaeden.cpp`

SDName: boss_kiljaeden

ScriptNames: `boss_kiljaeden`, `npc_kiljaeden_controller`, `npc_shield_orb`, `npc_power_blue_flight`, `npc_sinister_reflection`, `npc_core_of_entropius`

| Token | Id |
|-------|---:|
| `NPC_SHIELD_ORB` | 25502 |
| `NPC_ARMAGEDDON` | 25735 |
| `NPC_INERT_PORTAL` | 26254 |
| `NPC_CORE_ENTROPIUS` | 26262 |
| `NPC_SOLDIER` | 26259 |
| `NPC_RIFTWALKER` | 26289 |
| `NPC_SHATTRATH_PORTAL` | 26251 |

| Spell token | Id |
|-------------|---:|
| `SPELL_BIRTH` | 26586 |
| `SPELL_KNOCKBACK` | 47113 |
| `SPELL_SWAT` | 46548 |
| `SPELL_ENRAGE` | 26662 |
| `SPELL_DESTROY_DRAKES` | 46707 |
| `SPELL_SINISTER_REFLECTION` | 45892 |
| `SPELL_SINISTER_REFLECTION_SUMMON` | 45891 |
| `SPELL_SHADOW_SPIKE` | 46680 |
| `SPELL_WING_SWEEP_1` | 46625 |
| `SPELL_WING_SWEEP_2` | 46626 |
| `SPELL_WING_SWEEP_3` | 46627 |
| `SPELL_SOUL_FLAY` | 45442 |
| `SPELL_LEGION_LIGHTING` | 45664 |
| `SPELL_FIRE_BLOOM` | 45641 |
| `SPELL_FLAME_DART_MAIN` | 45737 |
| `SPELL_FLAME_DART_1` | 45740 |
| `SPELL_FLAME_DART_2` | 45741 |
| `SPELL_DARKNESS_OF_SOULS` | 46605 |
| `SPELL_ARMAGEDDON` | 45921 |
| `SPELL_SHADOW_BOLT_AURA` | 45679 |
| `SPELL_ANVEENA_PRISON` | 46367 |
| `SPELL_SACRIFICE_ANVEENA` | 46474 |
| `SPELL_ARCANE_BOLT` | 45670 |
| `SPELL_SINISTER_REFL_CLASS` | 45893 |
| `SPELL_SINISTER_REFL_CLONE` | 45785 |
| `SPELL_VENGEANCE_BLUE_FLIGHT` | 45839 |
| `SPELL_POSSESS_DRAKE_IMMUNE` | 45838 |
| `SPELL_SHIELD_OF_THE_BLUE_2` | 47314 |
| `SPELL_TELEPORT_VISUAL` | 12980 |
| `SPELL_KALEC_TELEPORT` | 46473 |
| `SPELL_ARCANE_PORTAL` | 42047 |
| `SPELL_CALL_ENTROPIUS` | 46818 |
| `SPELL_ENTROPIUS_BODY` | 46819 |
| `SPELL_BLAZE_TO_LIGHT` | 46821 |
| `SPELL_SUNWELL_IGNITION` | 46822 |
| `SPELL_PORTAL_FROM_SHATTRATH` | 46801 |
| `SPELL_DUAL_WEILD_PASSIVE` | 42459 |
| `SPELL_WING_CLIP` | 40652 |
| `SPELL_EARTH_SHOCK` | 47071 |
| `SPELL_WHIRLWIND` | 17207 |

| Action | Timer / flag |
|--------|----------------|
| `KILJAEDEN_ENRAGE` | `uint32(15 * MINUTE * IN_MILLISECONDS)` |
| `KILJAEDEN_85` | `true` |
| `KILJAEDEN_55` | `true` |
| `KILJAEDEN_25` | `true` |
| `KILJAEDEN_ARMAGEDDON` | `true` |
| `KILJAEDEN_DARKNESS_OF_SOULS` | `true` |
| `KILJAEDEN_FLAME_DART` | `true` |
| `KILJAEDEN_LEGION_LIGHTNING` | `true` |
| `KILJAEDEN_FIRE_BLOOM` | `true` |
| `KILJAEDEN_SHIELD_ORB` | `true` |
| `KILJAEDEN_SOUL_FLAY` | `true` |
| `SINISTER_WHIRLWIND` | `urand(10000, 15000)` |
| `SINISTER_HOLY_SHOCK` | `urand(10000, 20000)` |
| `SINISTER_HAMMER_OF_JUSTICE` | `urand(15000, 25000)` |
| `SINISTER_WING_CLIP` | `10000u` |
| `SINISTER_HEMORRHAGE` | `urand(10000, 15000)` |
| `SINISTER_HOLY_SMITE` | `urand(5000, 10000)` |
| `SINISTER_RENEW` | `10000u` |
| `SINISTER_EARTH_SHOCK` | `urand(10000, 15000)` |
| `SINISTER_FIREBALL` | `urand(2000, 5000)` |
| `SINISTER_SHADOW_BOLT` | `urand(10000, 15000)` |
| `SINISTER_CURSE_OF_AGONY` | `15000u` |
| `SINISTER_MOONFIRE` | `10000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/sunwell_plateau/boss_muru.cpp`

SDName: boss_muru

ScriptNames: `boss_muru`, `boss_entropius`, `npc_portal_target`, `npc_darkness`, `npc_singularity`, `npc_dark_fiend`

| Token | Id |
|-------|---:|
| `NPC_VOID_SENTINEL_SUMMONER` | 25782 |

| Spell token | Id |
|-------------|---:|
| `SPELL_NEGATIVE_ENERGY` | 46009 |
| `SPELL_DARKNESS` | 45996 |
| `SPELL_OPEN_PORTAL_PERIODIC` | 45994 |
| `SPELL_OPEN_PORTAL` | 45976 |
| `SPELL_OPEN_PORTAL_AURA` | 45977 |
| `SPELL_SUMMON_BERSERKER_1` | 46037 |
| `SPELL_SUMMON_BERSERKER_2` | 46040 |
| `SPELL_SUMMON_FURY_MAGE_1` | 46038 |
| `SPELL_SUMMON_FURY_MAGE_2` | 46039 |
| `SPELL_SUMMON_DARK_FIEND_1` | 46000 |
| `SPELL_SUMMON_DARK_FIEND_2` | 46001 |
| `SPELL_SUMMON_DARK_FIEND_3` | 46002 |
| `SPELL_SUMMON_DARK_FIEND_4` | 46003 |
| `SPELL_SUMMON_DARK_FIEND_5` | 46004 |
| `SPELL_SUMMON_DARK_FIEND_6` | 46005 |
| `SPELL_SUMMON_DARK_FIEND_7` | 46006 |
| `SPELL_SUMMON_DARK_FIEND_8` | 46007 |
| `SPELL_DARK_FIEND_TRIGGER` | 45936 |
| `SPELL_OPEN_ALL_PORTALS` | 46177 |
| `SPELL_SUMMON_ENTROPIUS` | 46217 |
| `SPELL_ENTROPIUS_SPAWN` | 46223 |
| `SPELL_NEGATIVE_ENERGY_ENT` | 46284 |
| `SPELL_NEGATIVE_ENERGY_DAMAGE` | 46285 |
| `SPELL_SUMMON_BLACK_HOLE` | 46282 |
| `SPELL_SUMMON_DARKNESS` | 46269 |
| `SPELL_SUMMON_BLOOD_ELVES_SCRIPT` | 46050 |
| `SPELL_SUMMON_BLOOD_ELVES_PERIODIC` | 46041 |
| `SPELL_SENTINEL_SUMMONER_VISUAL` | 45989 |
| `SPELL_SUMMON_VOID_SENTINEL` | 45988 |
| `SPELL_SUMMON_SENTINEL_SUMMONER` | 45978 |
| `SPELL_TRANSFORM_VISUAL_1` | 46178 |
| `SPELL_TRANSFORM_VISUAL_2` | 46208 |
| `SPELL_DARKNESS_PERIODIC` | 45998 |
| `SPELL_VOID_ZONE_VISUAL` | 46265 |
| `SPELL_VOID_ZONE_PERIODIC` | 46262 |
| `SPELL_SUMMON_DARK_FIEND` | 46263 |
| `SPELL_BLACK_HOLE_SUMMON_VISUAL` | 46242 |
| `SPELL_BLACK_HOLE_SUMMON_VISUAL_2` | 46247 |
| `SPELL_BLACK_HOLE_PASSIVE` | 46228 |
| `SPELL_BLACK_HOLE_VISUAL_2` | 46235 |

| Action | Timer / flag |
|--------|----------------|
| `MURU_TRANSITION` | `false` |
| `MURU_DARK_FIENDS` | `true` |
| `MURU_HUMANOIDS` | `15000u` |
| `ENTROPIUS_DARKNESS` | `20000u` |
| `ENTROPIUS_BLACK_HOLE` | `15000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/sunwell_plateau/sunwell_plateau.cpp`

SDName: Instance_Sunwell_Plateau

ScriptNames: `instance_sunwell_plateau`, `at_sunwell_plateau`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/sunwell_plateau/sunwell_plateauScripts.cpp`

SDName: Sunwell_Plateau

ScriptNames: `npc_sunblade_scout`, `npc_sunblade_protector`

| Spell token | Id |
|-------------|---:|
| `SPELL_STONED` | 10255 |
| `SPELL_DOUBLE_ATTACK` | 18943 |
| `SPELL_INVISIBILITY_AND_STEALTH_DETECTION` | 18950 |
| `SPELL_DUAL_WIELD_PASSIVE` | 42459 |
| `SPELL_SUNWELL_RADIANCE` | 45769 |
| `SPELL_ACTIVATE_SUNBLADE_PROTECTOR` | 46475 |
| `SPELL_SINISTER_STRIKE` | 46558 |
| `SPELL_FEL_LIGHTNING` | 46480 |

| Action | Timer / flag |
|--------|----------------|
| `SUNBLADE_SCOUT_ACTIVATE_SUNBLADE_PROTECTOR` | `true` |
| `SUNBLADE_SCOUT_SINISTER_STRIKE` | `7000, 10000` |
| `SUNBLADE_PROTECTOR_FEL_LIGHTNING` | `4000, 8000` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/sunwell_plateau/sunwell_plateau.h`

Encounter bits: `TYPE_KALECGOS`, `TYPE_BRUTALLUS`, `TYPE_FELMYST`, `TYPE_EREDAR_TWINS`, `TYPE_MURU`, `TYPE_KILJAEDEN`

| Token | Id |
|-------|---:|
| `NPC_KALECGOS_DRAGON` | 24850 |
| `NPC_KALECGOS_HUMAN` | 24891 |
| `NPC_SATHROVARR` | 24892 |
| `NPC_MADRIGOSA` | 24895 |
| `NPC_FLIGHT_TRIGGER_LEFT` | 25357 |
| `NPC_FLIGHT_TRIGGER_RIGHT` | 25358 |
| `NPC_WORLD_TRIGGER` | 22515 |
| `NPC_WORLD_TRIGGER_LARGE` | 23472 |
| `NPC_BRUTALLUS` | 24882 |
| `NPC_FELMYST` | 25038 |
| `NPC_KALECGOS_MADRIGOSA` | 24844 |
| `NPC_ALYTHESS` | 25166 |
| `NPC_SACROLASH` | 25165 |
| `NPC_SUNBLADE_PROTECTOR` | 25507 |
| `NPC_MURU` | 25741 |
| `NPC_ENTROPIUS` | 25840 |
| `NPC_BERSERKER` | 25798 |
| `NPC_FURY_MAGE` | 25799 |
| `NPC_DARK_FIEND` | 25744 |
| `NPC_VOID_SENTINEL` | 25772 |
| `NPC_HAND_OF_THE_DECEIVER` | 25588 |
| `NPC_KILJAEDEN` | 25315 |
| `NPC_KILJAEDEN_CONTROLLER` | 25608 |
| `NPC_ANVEENA` | 26046 |
| `NPC_KALECGOS` | 25319 |

| Spell token | Id |
|-------------|---:|
| `SPELL_RING_BLUE_FLAME` | 45825 |
| `SPELL_TELEPORT_NORMAL_REALM` | 46020 |
| `SPELL_SPECTRAL_REALM_AURA` | 46021 |
| `SPELL_SPECTRAL_EXHAUSTION` | 44867 |
| `SPELL_OPEN_BACK_DOOR` | 46650 |
| `SPELL_MURU_BERSERK` | 26662 |
| `SPELL_ANVEENA_DRAIN` | 46410 |
| `SPELL_FOG_CORRUPTION` | 45582 |
| `SPELL_CRYSTAL_CHANNEL` | 46174 |
| `SPELL_TRANSFORM_VISUAL_PERIODIC` | 46205 |
| `SPELL_SIMPLE_TELEPORT` | 12980 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

