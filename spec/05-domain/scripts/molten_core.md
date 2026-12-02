# Molten Core

Map **409**. Source folder `scripts/eastern_kingdoms/molten_core`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `eastern_kingdoms/molten_core/boss_baron_geddon.cpp`

SDName: Boss_Baron_Geddon

ScriptNames: `boss_baron_geddon`

| Spell token | Id |
|-------------|---:|
| `SPELL_INFERNO` | 19695 |
| `SPELL_IGNITE_MANA` | 19659 |
| `SPELL_LIVING_BOMB` | 20475 |
| `SPELL_ARMAGEDDON` | 20478 |

| Action | Timer / flag |
|--------|----------------|
| `GEDDON_ARMAGEDDON` | `true` |
| `GEDDON_INFERNO` | `45000u` |
| `GEDDON_IGNITE_MANA` | `30000u` |
| `GEDDON_LIVING_BOMB` | `35000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/molten_core/boss_garr.cpp`

SDName: Boss_Garr

ScriptNames: `boss_garr`, `mob_firesworn`

| Spell token | Id |
|-------------|---:|
| `SPELL_ANTIMAGICPULSE` | 19492 |
| `SPELL_MAGMASHACKLES` | 19496 |
| `SPELL_ENRAGE` | 19516 |
| `SPELL_SUMMON_PLAYER` | 20477 |
| `SPELL_ERUPTION_TRIGGER` | 20482 |
| `SPELL_SEPARATION_ANXIETY` | 23487 |
| `SPELL_ERUPTION` | 19497 |
| `SPELL_ENRAGE_TRIGGER` | 19515 |
| `SPELL_MASSIVE_ERUPTION` | 20483 |
| `SPELL_THRASH` | 8876 |
| `SPELL_IMMOLATE` | 15733 |

| Action | Timer / flag |
|--------|----------------|
| `GARR_ANTI_MAGIC_PULSE` | `10 * IN_MILLISECONDS, 15 * IN_MILLISECONDS` |
| `GARR_MAGMA_SHACKLES` | `5 * IN_MILLISECONDS, 10 * IN_MILLISECONDS` |
| `GARR_MASSIVE_ERUPTION` | `uint32(6 * MINUTE * IN_MILLISECONDS)` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/molten_core/boss_gehennas.cpp`

SDName: Boss_Gehennas

ScriptNames: `boss_gehennas`

| Spell token | Id |
|-------------|---:|
| `SPELL_GEHENNAS_CURSE` | 19716 |
| `SPELL_RAIN_OF_FIRE` | 19717 |
| `SPELL_SHADOW_BOLT_RANDOM` | 19729 |
| `SPELL_SHADOW_BOLT_TARGET` | 19728 |

| Action | Timer / flag |
|--------|----------------|
| `GEHENNAS_GEHENNAS_CURSE` | `5 * IN_MILLISECONDS, 10 * IN_MILLISECONDS` |
| `GEHENNAS_RAIN_OF_FIRE` | `6 * IN_MILLISECONDS, 12 * IN_MILLISECONDS` |
| `GEHENNAS_SHADOW_BOLT_RANDOM` | `3 * IN_MILLISECONDS, 6 * IN_MILLISECONDS` |
| `GEHENNAS_SHADOW_BOLT_TARGET` | `3 * IN_MILLISECONDS, 6 * IN_MILLISECONDS` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/molten_core/boss_golemagg.cpp`

SDName: Boss_Golemagg

ScriptNames: `boss_golemagg`, `mob_core_rager`

| Spell token | Id |
|-------------|---:|
| `SPELL_MAGMA_SPLASH` | 13879 |
| `SPELL_PYROBLAST` | 20228 |
| `SPELL_EARTHQUAKE` | 19798 |
| `SPELL_GOLEMAGG_TRUST` | 20556 |
| `SPELL_DOUBLE_ATTACK` | 18943 |
| `SPELL_QUIET_SUICIDE` | 3617 |
| `SPELL_THRASH` | 12787 |
| `SPELL_FULL_HEAL` | 17683 |
| `SPELL_MANGLE` | 19820 |

| Action | Timer / flag |
|--------|----------------|
| `GOLEMAGG_ENRAGE` | `true` |
| `GOLEMAGG_PYROBLAST` | `uint32(7 * IN_MILLISECONDS)` |
| `GOLEMAGG_EARTHQUAKE` | `true` |
| `CORE_RAGER_HEAL` | `true` |
| `CORE_RAGER_MANGLE` | `uint32(7 * IN_MILLISECONDS)` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/molten_core/boss_lucifron.cpp`

SDName: Boss_Lucifron

ScriptNames: `boss_lucifron`

| Spell token | Id |
|-------------|---:|
| `SPELL_SHADOWSHOCK` | 19460 |
| `SPELL_IMPENDINGDOOM` | 19702 |
| `SPELL_LUCIFRONCURSE` | 19703 |

| Action | Timer / flag |
|--------|----------------|
| `LUCIFRON_IMPENDING_DOOM` | `5 * IN_MILLISECONDS, 10 * IN_MILLISECONDS` |
| `LUCIFRON_LUCIFRONS_CURSE` | `10 * IN_MILLISECONDS, 15 * IN_MILLISECONDS` |
| `LUCIFRON_SHADOWSHOCK` | `3 * IN_MILLISECONDS, 6 * IN_MILLISECONDS` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/molten_core/boss_magmadar.cpp`

SDName: Boss_Magmadar

ScriptNames: `boss_magmadar`

| Spell token | Id |
|-------------|---:|
| `SPELL_FRENZY` | 19451 |
| `SPELL_MAGMASPIT` | 19449 |
| `SPELL_PANIC` | 19408 |
| `SPELL_LAVABOMB` | 19411 |
| `SPELL_LAVABOMB_MANA` | 20474 |

| Action | Timer / flag |
|--------|----------------|
| `MAGMADAR_FRENZY` | `30000u` |
| `MAGMADAR_PANIC` | `6000, 10000` |
| `MAGMADAR_LAVABOMB` | `12000u` |
| `MAGMADAR_LAVABOMB_MANA` | `18000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/molten_core/boss_majordomo_executus.cpp`

SDName: Boss_Majordomo_Executus

ScriptNames: `boss_majordomo`

| Spell token | Id |
|-------------|---:|
| `SPELL_MAGIC_REFLECTION` | 20619 |
| `SPELL_DAMAGE_REFLECTION` | 21075 |
| `SPELL_AEGIS` | 20620 |
| `SPELL_TELEPORT_RANDOM` | 20618 |
| `SPELL_TELEPORT_TARGET` | 20534 |
| `SPELL_HATE_TO_ZERO` | 20538 |
| `SPELL_IMMUNE_POLY` | 21087 |
| `SPELL_SEPARATION_ANXIETY` | 21094 |
| `SPELL_ENCOURAGEMENT` | 21086 |
| `SPELL_CHAMPION` | 21090 |
| `SPELL_TELEPORT_SELF` | 19484 |
| `SPELL_SUMMON_RAGNAROS` | 19774 |
| `SPELL_ELEMENTAL_FIRE` | 19773 |
| `SPELL_RAGNA_EMERGE` | 20568 |

| Action | Timer / flag |
|--------|----------------|
| `MAJORDOMO_REFLECTION_SHIELD` | `15000u` |
| `MAJORDOMO_TELEPORT_RANDOM` | `15000u` |
| `MAJORDOMO_TELEPORT_TARGET` | `30000u` |
| `MAJORDOMO_AEGIS` | `5000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/molten_core/boss_ragnaros.cpp`

SDName: Boss_Ragnaros

ScriptNames: `boss_ragnaros`

| Token | Id |
|-------|---:|
| `NPC_SON_OF_FLAME` | 12143 |
| `NPC_FLAME_OF_RAGNAROS` | 13148 |

| Spell token | Id |
|-------------|---:|
| `SPELL_WRATH_OF_RAGNAROS` | 20566 |
| `SPELL_ELEMENTAL_FIRE` | 20563 |
| `SPELL_MAGMA_BLAST` | 20565 |
| `SPELL_MELT_WEAPON` | 21387 |
| `SPELL_RAGNA_SUBMERGE` | 21107 |
| `SPELL_RAGNA_SUBMERGE_VISUAL` | 20567 |
| `SPELL_RAGNA_EMERGE` | 20568 |
| `SPELL_SUBMERGE_EFFECT` | 21859 |
| `SPELL_ELEMENTAL_FIRE_KILL` | 19773 |
| `SPELL_MIGHT_OF_RAGNAROS` | 21154 |
| `SPELL_INTENSE_HEAT` | 21155 |
| `SPELL_LAVA_BURST` | 21908 |
| `SPELL_SUMMON_SONS_FLAME` | 21108 |
| `SPELL_DOUBLE_ATTACK` | 19818 |
| `SPELL_LAVA_SHIELD` | 21857 |

| Action | Timer / flag |
|--------|----------------|
| `RAGNAROS_PHASE_TRANSITION` | `uint32(3 * MINUTE * IN_MILLISECONDS)` |
| `RAGNAROS_WRATH_OF_RAGNAROS` | `30000u` |
| `RAGNAROS_MIGHT_OF_RAGNAROS` | `11000u` |
| `RAGNAROS_MAGMA_BLAST` | `2000u` |
| `RAGNAROS_LAVA_BURST` | `uint32(20 * IN_MILLISECONDS)` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/molten_core/boss_shazzrah.cpp`

SDName: Boss_Shazzrah

ScriptNames: `boss_shazzrah`

| Spell token | Id |
|-------------|---:|
| `SPELL_ARCANE_EXPLOSION` | 19712 |
| `SPELL_SHAZZRAH_CURSE` | 19713 |
| `SPELL_MAGIC_GROUNDING` | 19714 |
| `SPELL_COUNTERSPELL` | 19715 |
| `SPELL_GATE_OF_SHAZZRAH` | 23138 |

| Action | Timer / flag |
|--------|----------------|
| `SHAZZRAH_ARCANE_EXPLOSION` | `6000u` |
| `SHAZZRAH_SHAZZRAH_CURSE` | `10000u` |
| `SHAZZRAH_COUNTERSPELL` | `15000u` |
| `SHAZZRAH_MAGIC_GROUNDING` | `24000u` |
| `SHAZZRAH_GATE_OF_SHAZZRAH` | `30000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/molten_core/boss_sulfuron_harbinger.cpp`

SDName: Boss_Sulfuron_Harbringer

ScriptNames: `boss_sulfuron`, `mob_flamewaker_priest`

| Spell token | Id |
|-------------|---:|
| `SPELL_DEMORALIZING_SHOUT` | 19778 |
| `SPELL_INSPIRE` | 19779 |
| `SPELL_HAND_OF_RAGNAROS` | 19780 |
| `SPELL_FLAMESPEAR` | 19781 |
| `SPELL_DARK_STRIKE` | 19777 |
| `SPELL_HEAL` | 19775 |
| `SPELL_SHADOWWORD_PAIN` | 19776 |
| `SPELL_IMMOLATE` | 20294 |

| Action | Timer / flag |
|--------|----------------|
| `SULFURON_DEMORALIZING_SHOUT` | `15000u` |
| `SULFURON_INSPIRE` | `3000u` |
| `SULFURON_HAND_OF_RAGNAROS` | `6000u` |
| `SULFURON_FLAME_SPEAR` | `2000u` |
| `FLAMEWAKER_PRIEST_DARK_STRIKE` | `10000u` |
| `FLAMEWAKER_PRIEST_DARK_MENDING` | `15000, 30000` |
| `FLAMEWAKER_PRIEST_SHADOW_WORD_PAIN` | `2000u` |
| `FLAMEWAKER_PRIEST_IMMOLATE` | `8000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/molten_core/molten_core.cpp`

SDName: Instance_Molten_Core

ScriptNames: `instance_molten_core`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `eastern_kingdoms/molten_core/molten_coreScripts.cpp`

SDName: Molten_Core

ScriptNames: `go_molten_core_rune`, `npc_core_hound`

| Token | Id |
|-------|---:|
| `NPC_CORE_HOUND` | 11671 |

| Spell token | Id |
|-------------|---:|
| `SPELL_FULL_HEAL` | 17683 |
| `SPELL_FIRE_NOVA_VISUAL` | 19823 |
| `SPELL_PACIFY_SELF` | 19951 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

