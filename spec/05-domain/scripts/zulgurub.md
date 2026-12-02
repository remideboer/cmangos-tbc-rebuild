# Zul'Gurub

Map **309**. Source folder `scripts/eastern_kingdoms/zulgurub`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `eastern_kingdoms/zulgurub/boss_arlokk.cpp`

SDName: Boss_Arlokk

ScriptNames: `boss_arlokk`, `npc_zulian_prowler`, `go_gong_of_bethekk`

| Spell token | Id |
|-------------|---:|
| `SPELL_SHADOW_WORD_PAIN` | 24212 |
| `SPELL_GOUGE` | 12540 |
| `SPELL_MARK_ARLOKK` | 24210 |
| `SPELL_RAVAGE` | 24213 |
| `SPELL_TRASH` | 3391 |
| `SPELL_WHIRLWIND` | 24236 |
| `SPELL_PANTHER_TRANSFORM` | 24190 |
| `SPELL_SUMMON_ZULIAN_PROWLERS` | 24247 |
| `SPELL_HATE_TO_ZERO` | 20538 |
| `SPELL_VANISH_TELEPORT` | 24228 |
| `SPELL_VANISH` | 24223 |
| `SPELL_SUPER_INVIS` | 24235 |
| `SPELL_TRANSFORM_VISUAL` | 24085 |
| `SPELL_SNEAK` | 22766 |
| `SPELL_LIST_PHASE_1` | 1451501 |
| `SPELL_LIST_PHASE_2` | 1451502 |

| Action | Timer / flag |
|--------|----------------|
| `ARLOKK_PHASE_TRANSITION` | `30000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/zulgurub/boss_hakkar.cpp`

SDName: Boss_Hakkar

ScriptNames: `boss_hakkar`

| Spell token | Id |
|-------------|---:|
| `SPELL_BLOOD_SIPHON` | 24324 |
| `SPELL_CORRUPTED_BLOOD` | 24328 |
| `SPELL_CAUSE_INSANITY` | 24327 |
| `SPELL_WILL_OF_HAKKAR` | 24178 |
| `SPELL_ENRAGE` | 24318 |
| `SPELL_DOUBLE_ATTACK` | 19818 |
| `SPELL_ASPECT_OF_JEKLIK` | 24687 |
| `SPELL_ASPECT_OF_VENOXIS` | 24688 |
| `SPELL_ASPECT_OF_MARLI` | 24686 |
| `SPELL_ASPECT_OF_THEKAL` | 24689 |
| `SPELL_ASPECT_OF_ARLOKK` | 24690 |

| Action | Timer / flag |
|--------|----------------|
| `HAKKAR_ENRAGE_LOW` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/zulgurub/boss_jeklik.cpp`

SDName: Boss_Jeklik

ScriptNames: `boss_jeklik`, `npc_gurubashi_bat_rider`

| Token | Id |
|-------|---:|
| `NPC_FRENZIED_BAT` | 14965 |
| `NPC_BAT_RIDER` | 14750 |

| Spell token | Id |
|-------------|---:|
| `SPELL_CHARGE` | 22911 |
| `SPELL_SONIC_BURST` | 23918 |
| `SPELL_SWOOP` | 23919 |
| `SPELL_ROOT_SELF` | 23973 |
| `SPELL_SUMMON_FRENZIED_BATS` | 23974 |
| `SPELL_BLOOD_LEECH` | 22644 |
| `SPELL_PIERCE_ARMOR` | 12097 |
| `SPELL_SHADOW_WORD_PAIN` | 23952 |
| `SPELL_MIND_FLAY` | 23953 |
| `SPELL_GREATER_HEAL` | 23954 |
| `SPELL_GREEN_CHANNELING` | 13540 |
| `SPELL_BAT_FORM` | 23966 |
| `SPELL_TRANSFORM_VISUAL` | 24085 |
| `SPELL_LIQUID_FIRE` | 23968 |
| `SPELL_UNSTABLE_CONCOCTION` | 24024 |
| `SPELL_THRASH` | 8876 |
| `SPELL_DEMORALIZING_SHOUT` | 23511 |
| `SPELL_BATTLE_COMMAND` | 5115 |
| `SPELL_INFECTED_BITE` | 16128 |
| `SPELL_LIST_PHASE_1` | 1451701 |
| `SPELL_LIST_PHASE_2` | 1451702 |

| Action | Timer / flag |
|--------|----------------|
| `JEKLIK_PHASE_2` | `true` |
| `JEKLIK_PHASE_BATS` | `true` |
| `BAT_RIDER_UNSTABLE_CONCOCTION` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/zulgurub/boss_mandokir.cpp`

SDName: Boss_Mandokir

ScriptNames: `boss_mandokir`, `mob_ohgan`

| Token | Id |
|-------|---:|
| `NPC_OHGAN` | 14988 |
| `NPC_CHAINED_SPIRIT` | 15117 |

| Spell token | Id |
|-------------|---:|
| `SPELL_CHARGE` | 24408 |
| `SPELL_CHARGE_GAZE` | 24315 |
| `SPELL_INTIMIDATING_SHOUT` | 29321 |
| `SPELL_WHIRLWIND` | 13736 |
| `SPELL_MORTAL_STRIKE` | 16856 |
| `SPELL_ENRAGE` | 23537 |
| `SPELL_THREATENING_GAZE` | 24314 |
| `SPELL_SUMMON_PLAYER` | 25104 |
| `SPELL_LEVEL_UP` | 24312 |
| `SPELL_OVERPOWER` | 24407 |
| `SPELL_SUMMON_BLOODLORDS_RAPTOR` | 24349 |
| `SPELL_SUNDERARMOR` | 24317 |
| `SPELL_REVIVE` | 24341 |
| `SPELL_DESPAWN_CHAINED_SPIRITS` | 24342 |

| Action | Timer / flag |
|--------|----------------|
| `0` | `5000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/zulgurub/boss_marli.cpp`

SDName: Boss_Marli

ScriptNames: `boss_marli`

| Spell token | Id |
|-------------|---:|
| `SPELL_CORROSIVE_POISON` | 24111 |
| `SPELL_CHARGE` | 22911 |
| `SPELL_ENVELOPING_WEBS` | 24110 |
| `SPELL_POISON_SHOCK` | 24112 |
| `SPELL_POISON_VOLLEY` | 24099 |
| `SPELL_DRAIN_LIFE` | 24300 |
| `SPELL_ENLARGE` | 24109 |
| `SPELL_SPIDER_EGG` | 24082 |
| `SPELL_SPIDER_FORM` | 24084 |
| `SPELL_TRANSFORM_BACK` | 24085 |
| `SPELL_TRASH` | 3391 |
| `SPELL_HATCH_EGGS` | 24083 |
| `SPELL_LIST_PHASE_1` | 1450701 |
| `SPELL_LIST_PHASE_2` | 1450702 |

| Action | Timer / flag |
|--------|----------------|
| `MARLI_PHASE_CHANGE` | `60000u` |
| `MARLI_CHARGE` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/zulgurub/boss_renataki.cpp`

SDName: Boss_Renataki

ScriptNames: `boss_renataki`

| Spell token | Id |
|-------------|---:|
| `SPELL_THOUSAND_BLADES` | 24649 |
| `SPELL_VANISH` | 24699 |
| `SPELL_GOUGE` | 24698 |
| `SPELL_TRASH` | 3391 |
| `SPELL_VANISH_TELEPORT` | 24700 |
| `SPELL_SPIRIT_PARTICLES` | 18951 |
| `SPELL_SPAWN_RED_LIGHTNING` | 24240 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/zulgurub/boss_thekal.cpp`

SDName: Boss_Thekal

ScriptNames: `boss_thekal`, `mob_zealot_lorkhan`, `mob_zealot_zath`

| Spell token | Id |
|-------------|---:|
| `SPELL_PACIFY_SELF` | 19951 |
| `SPELL_MORTAL_CLEAVE` | 22859 |
| `SPELL_SILENCE` | 22666 |
| `SPELL_FRENZY` | 23128 |
| `SPELL_FORCE_PUNCH` | 24189 |
| `SPELL_CHARGE` | 24408 |
| `SPELL_ENRAGE` | 8269 |
| `SPELL_SUMMON_TIGERS` | 24183 |
| `SPELL_TIGER_FORM` | 24169 |
| `SPELL_RESURRECT` | 24173 |
| `SPELL_THEKAL_TRIGGER` | 24172 |
| `SPELL_BLOODLUST` | 24185 |
| `SPELL_RESSURECTION_IMPACT_VISUAL` | 24171 |
| `SPELL_LIGHTNING_SHIELD` | 20545 |
| `SPELL_DISPEL_MAGIC` | 17201 |
| `SPELL_GREAT_HEAL` | 24208 |
| `SPELL_DISARM` | 6713 |
| `SPELL_SWEEPING_STRIKES` | 18765 |
| `SPELL_SINISTER_STRIKE` | 15581 |
| `SPELL_GOUGE` | 12540 |
| `SPELL_KICK` | 15614 |
| `SPELL_BLIND` | 21060 |
| `SPELL_LIST_PHASE_1` | 1450901 |
| `SPELL_LIST_PHASE_2` | 1450902 |

| Action | Timer / flag |
|--------|----------------|
| `THEKAL_TIGER_ENRAGE` | `false` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/zulgurub/boss_venoxis.cpp`

SDName: Boss_Venoxis

ScriptNames: `boss_venoxis`

| Spell token | Id |
|-------------|---:|
| `SPELL_HOLY_FIRE` | 23860 |
| `SPELL_HOLY_WRATH` | 23979 |
| `SPELL_HOLY_NOVA` | 23858 |
| `SPELL_DISPELL` | 23859 |
| `SPELL_RENEW` | 23895 |
| `SPELL_VENOMSPIT` | 23862 |
| `SPELL_POISON_CLOUD` | 23861 |
| `SPELL_PARASITIC_SERPENT` | 23867 |
| `SPELL_SNAKE_FORM` | 23849 |
| `SPELL_FRENZY` | 23537 |
| `SPELL_VIRULENT_POISON_PROC` | 22413 |
| `SPELL_TRASH` | 3391 |
| `SPELL_LIST_PHASE_1` | 1450701 |
| `SPELL_LIST_PHASE_2` | 1450702 |
| `SPELL_LIST_PHASE_3` | 1450703 |

| Action | Timer / flag |
|--------|----------------|
| `VENOXIS_PHASE_2` | `true` |
| `VENOXIS_PHASE_3` | `true` |
| `VENOXIS_FRENZY` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/zulgurub/zulgurub.cpp`

SDName: Instance_ZulGurub

ScriptNames: `instance_zulgurub`, `at_zulgurub`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/zulgurub/zulgurubScripts.cpp`

SDName: Zul'Gurub

ScriptNames: `npc_soulflayer`

| Spell token | Id |
|-------------|---:|
| `SPELL_SOUL_TAP` | 24619 |
| `SPELL_LIGHTNING_BREATH` | 20543 |
| `SPELL_THRASH` | 8876 |
| `SPELL_KNOCKDOWN` | 20276 |
| `SPELL_FEAR` | 22678 |
| `SPELL_FRENZY` | 28371 |
| `SPELL_ENRAGE` | 8269 |
| `SPELL_CHAIN_BURN` | 24684 |
| `SPELL_SLEEP` | 24664 |
| `SPELL_EARTH_SHOCK` | 24685 |
| `SPELL_SUMMON_ILLUSION_1` | 24681 |
| `SPELL_SUMMON_ILLUSION_2` | 24728 |
| `SPELL_SUMMON_ILLUSION_3` | 24729 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/zulgurub/zulgurub.h`

Encounter bits: `TYPE_JEKLIK`, `TYPE_VENOXIS`, `TYPE_MARLI`, `TYPE_THEKAL`, `TYPE_ARLOKK`, `TYPE_OHGAN`, `TYPE_LORKHAN`, `TYPE_ZATH`

| Token | Id |
|-------|---:|
| `NPC_LORKHAN` | 11347 |
| `NPC_ZATH` | 11348 |
| `NPC_THEKAL` | 14509 |
| `NPC_JINDO` | 11380 |
| `NPC_HAKKAR` | 14834 |
| `NPC_PANTHER_TRIGGER` | 15091 |
| `NPC_BLOODLORD_MANDOKIR` | 11382 |
| `NPC_MARLI` | 14510 |
| `GO_SPIDER_EGG` | 179985 |
| `GO_GONG_OF_BETHEKK` | 180526 |
| `GO_FORCEFIELD` | 180497 |

| Spell token | Id |
|-------------|---:|
| `SPELL_HAKKAR_POWER` | 24692 |
| `SPELL_HAKKAR_POWER_DOWN` | 24693 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

