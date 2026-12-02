# Gruul's Lair

Map **565**. Source folder `scripts/outland/gruuls_lair`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `outland/gruuls_lair/boss_gruul.cpp`

SDName: Boss_Gruul

ScriptNames: `boss_gruul`

| Spell token | Id |
|-------------|---:|
| `SPELL_GROWTH` | 36300 |
| `SPELL_CAVE_IN` | 36240 |
| `SPELL_GROUND_SLAM_DUMMY` | 39188 |
| `SPELL_LOOK_AROUND` | 33965 |
| `SPELL_GROUND_SLAM` | 33525 |
| `SPELL_REVERBERATION` | 36297 |
| `SPELL_SHATTER` | 33654 |
| `SPELL_SHATTER_EFFECT` | 33671 |
| `SPELL_HURTFUL_STRIKE` | 33812 |
| `SPELL_STONED` | 33652 |

| Action | Timer / flag |
|--------|----------------|
| `GRUUL_ACTION_SHATTER` | `false` |
| `GRUUL_ACTION_GROW` | `30000u` |
| `GRUUL_ACTION_CAVE_IN` | `10000u` |
| `GRUUL_ACTION_REVERBERATION` | `115000u` |
| `GRUUL_ACTION_GROUND_SLAM` | `35000, 40000` |
| `GRUUL_ACTION_HURTFUL_STRIKE` | `6000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/gruuls_lair/boss_high_king_maulgar.cpp`

SDName: Boss_High_King_Maulgar

ScriptNames: `boss_high_king_maulgar`, `boss_kiggler_the_crazed`, `boss_blindeye_the_seer`, `boss_olm_the_summoner`, `boss_krosh_firehand`

| Spell token | Id |
|-------------|---:|
| `SPELL_ARCING_SMASH` | 39144 |
| `SPELL_MIGHTY_BLOW` | 33230 |
| `SPELL_WHIRLWIND` | 33238 |
| `SPELL_FLURRY` | 33232 |
| `SPELL_CHARGE` | 26561 |
| `SPELL_FEAR` | 16508 |
| `SPELL_DARK_DECAY` | 33129 |
| `SPELL_DEATH_COIL` | 33130 |
| `SPELL_SUMMON_WILD_FELHUNTER` | 33131 |
| `SPELL_GREATER_POLYMORPH` | 33173 |
| `SPELL_LIGHTNING_BOLT` | 36152 |
| `SPELL_ARCANE_SHOCK` | 33175 |
| `SPELL_ARCANE_EXPLOSION` | 33237 |
| `SPELL_GREATER_PW_SHIELD` | 33147 |
| `SPELL_HEAL` | 33144 |
| `SPELL_PRAYEROFHEALING` | 33152 |
| `SPELL_GREATER_FIREBALL` | 33051 |
| `SPELL_SPELLSHIELD` | 33054 |
| `SPELL_BLAST_WAVE` | 33061 |

| Action | Timer / flag |
|--------|----------------|
| `MAULGAR_PHASE_2` | `true` |
| `MAULGAR_ARCING_SMASH` | `8000, 14000` |
| `MAULGAR_MIGHTY_BLOW` | `15000, 25000` |
| `MAULGAR_WHIRLWIND` | `30000u` |
| `MAULGAR_CHARGE` | `true` |
| `MAULGAR_FEAR` | `true` |
| `OLM_DARK_DECAY` | `18000u` |
| `OLM_DEATH_COIL` | `14000u` |
| `OLM_SUMMON` | `10000u` |
| `KIGGLER_ACTION_GREATER_POLYMORPH` | `5000u` |
| `KIGGLER_ACTION_ARCANE_EXPLOSION` | `30000u` |
| `KIGGLER_ACTION_ARCANE_SHOCK` | `20000u` |
| `KIGGLER_ACTION_LIGHTNING_BOLT` | `0u` |
| `BLINDEYE_GREATER_POWER_WORD_SHIELD` | `30000u` |
| `BLINDEYE_HEAL` | `25000, 40000` |
| `KROSH_BLAST_WAVE` | `4000u` |
| `KROSH_SPELL_SHIELD` | `1000u` |
| `KROSH_GREATER_FIREBALL` | `12000u` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/gruuls_lair/gruuls_lair.cpp`

SDName: Instance_Gruuls_Lair

ScriptNames: `instance_gruuls_lair`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

