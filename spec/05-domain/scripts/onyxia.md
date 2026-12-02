# Onyxia's Lair

Map **249**. Source folder `scripts/kalimdor/onyxias_lair`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `kalimdor/onyxias_lair/boss_onyxia.cpp`

SDName: Boss_Onyxia

ScriptNames: `boss_onyxia`

| Spell token | Id |
|-------------|---:|
| `SPELL_WINGBUFFET` | 18500 |
| `SPELL_FLAMEBREATH` | 18435 |
| `SPELL_CLEAVE` | 19983 |
| `SPELL_TAILSWEEP` | 15847 |
| `SPELL_KNOCK_AWAY` | 19633 |
| `SPELL_FIREBALL` | 18392 |
| `SPELL_DRAGON_HOVER` | 18430 |
| `SPELL_SPEED_BURST` | 18391 |
| `SPELL_PACIFY_SELF` | 19951 |
| `SPELL_BREATH_NORTH_TO_SOUTH` | 17086 |
| `SPELL_BREATH_SOUTH_TO_NORTH` | 18351 |
| `SPELL_BREATH_EAST_TO_WEST` | 18576 |
| `SPELL_BREATH_WEST_TO_EAST` | 18609 |
| `SPELL_BREATH_SE_TO_NW` | 18564 |
| `SPELL_BREATH_NW_TO_SE` | 18584 |
| `SPELL_BREATH_SW_TO_NE` | 18596 |
| `SPELL_BREATH_NE_TO_SW` | 18617 |
| `SPELL_VISUAL_BREATH_A` | 4880 |
| `SPELL_VISUAL_BREATH_B` | 4919 |
| `SPELL_BREATH_ENTRANCE` | 21131 |
| `SPELL_BELLOWINGROAR` | 18431 |
| `SPELL_HEATED_GROUND` | 22191 |

| Action | Timer / flag |
|--------|----------------|
| `ONYXIA_PHASE_2_TRANSITION` | `true` |
| `ONYXIA_PHASE_3_TRANSITION` | `false` |
| `ONYXIA_BELLOWING_ROAR` | `true` |
| `ONYXIA_CHECK_IN_LAIR` | `3000u` |
| `ONYXIA_FLAME_BREATH` | `10000, 20000` |
| `ONYXIA_CLEAVE` | `2000, 5000` |
| `ONYXIA_TAIL_SWEEP` | `15000, 20000` |
| `ONYXIA_WING_BUFFET` | `10000, 20000` |
| `ONYXIA_KNOCK_AWAY` | `20000, 30000` |
| `ONYXIA_FIREBALL` | `true` |
| `ONYXIA_MOVEMENT` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `kalimdor/onyxias_lair/instance_onyxias_lair.cpp`

SDName: Instance_Onyxias_Lair

ScriptNames: `instance_onyxias_lair`

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

