# Sethekk Halls

Map **556**. Source folder `scripts/outland/auchindoun/sethekk_halls`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `outland/auchindoun/sethekk_halls/boss_anzu.cpp`

SDName: boss_anzu

ScriptNames: `boss_anzu`, `npc_anzu_bird_spirit`

| Token | Id |
|-------|---:|
| `NPC_HAWK_SPIRIT` | 23134 |
| `NPC_FALCON_SPIRIT` | 23135 |
| `NPC_EAGLE_SPIRIT` | 23136 |

| Spell token | Id |
|-------------|---:|
| `SPELL_SHADOWFORM` | 37816 |
| `SPELL_FLESH_RIP` | 40199 |
| `SPELL_SCREECH` | 40184 |
| `SPELL_SPELL_BOMB` | 40303 |
| `SPELL_CYCLONE` | 40321 |
| `SPELL_BANISH_SELF` | 42354 |
| `SPELL_DIVE` | 40279 |
| `SPELL_HATE_TO_ZERO` | 9205 |
| `SPELL_IMPROVED_DURATION` | 40250 |
| `SPELL_FREEZE_ANIM` | 16245 |
| `SPELL_SPIRIT_STONEFORM` | 40308 |
| `SPELL_PROTECTION_OF_THE_HAWK` | 40237 |
| `SPELL_SPITE_OF_THE_EAGLE` | 40240 |
| `SPELL_SPEED_OF_THE_FALCON` | 40241 |

| Action | Timer / flag |
|--------|----------------|
| `ANZU_ACTION_SPAWN_BROODS` | `true` |
| `ANZU_ACTION_BANISH` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/auchindoun/sethekk_halls/boss_darkweaver_syth.cpp`

SDName: Boss_Darkweaver_Syth

ScriptNames: `boss_darkweaver_syth`

| Token | Id |
|-------|---:|
| `NPC_FIRE_ELEMENTAL` | 19203 |
| `NPC_FROST_ELEMENTAL` | 19204 |
| `NPC_ARCANE_ELEMENTAL` | 19205 |
| `NPC_SHADOW_ELEMENTAL` | 19206 |

| Spell token | Id |
|-------------|---:|
| `SPELL_FROST_SHOCK` | 12548 |
| `SPELL_FROST_SHOCK_H` | 21401 |
| `SPELL_FLAME_SHOCK` | 15039 |
| `SPELL_FLAME_SHOCK_H` | 15616 |
| `SPELL_SHADOW_SHOCK` | 33620 |
| `SPELL_SHADOW_SHOCK_H` | 38136 |
| `SPELL_ARCANE_SHOCK` | 33534 |
| `SPELL_ARCANE_SHOCK_H` | 38135 |
| `SPELL_CHAIN_LIGHTNING` | 15659 |
| `SPELL_CHAIN_LIGHTNING_H` | 15305 |
| `SPELL_SUMMON_SYTH_FIRE` | 33537 |
| `SPELL_SUMMON_SYTH_ARCANE` | 33538 |
| `SPELL_SUMMON_SYTH_FROST` | 33539 |
| `SPELL_SUMMON_SYTH_SHADOW` | 33540 |

| Action | Timer / flag |
|--------|----------------|
| `SYTH_90` | `true` |
| `SYTH_55` | `true` |
| `SYTH_15` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/auchindoun/sethekk_halls/boss_talon_king_ikiss.cpp`

SDName: Boss_Talon_King_Ikiss

ScriptNames: `boss_talon_king_ikiss`

| Spell token | Id |
|-------------|---:|
| `SPELL_BLINK` | 38194 |
| `SPELL_MANA_SHIELD` | 38151 |
| `SPELL_ARCANE_BUBBLE` | 9438 |
| `SPELL_SLOW_H` | 35032 |
| `SPELL_POLYMORPH` | 38245 |
| `SPELL_POLYMORPH_H` | 43309 |
| `SPELL_ARCANE_VOLLEY` | 35059 |
| `SPELL_ARCANE_VOLLEY_H` | 40424 |
| `SPELL_ARCANE_EXPLOSION` | 38197 |
| `SPELL_ARCANE_EXPLOSION_H` | 40425 |

| Action | Timer / flag |
|--------|----------------|
| `TALON_KING_IKISS_MANA_SHIELD` | `true` |
| `TALON_KING_IKISS_BLINK_START` | `true` |
| `TALON_KING_IKISS_ACTION_SLOW` | `9000, 13000` |
| `TALON_KING_IKISS_ACTION_POLYMORPH` | `6000, 10000` |
| `TALON_KING_IKISS_ACTION_ARCANE_VOLLEY` | `5000, 12000` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/auchindoun/sethekk_halls/sethekk_halls.cpp`

SDName: Instance - Sethekk Halls

ScriptNames: `instance_sethekk_halls`, `event_spell_summon_raven_god`

| Spell token | Id |
|-------------|---:|
| `SPELL_OTHERWORLDLY_PORTAL` | 39952 |
| `SPELL_PURPLE_BANISH_STATE` | 32566 |
| `SPELL_RAVEN_GOD_SUMMON_BEAMS` | 39978 |
| `SPELL_ULTRIS_DESTROYED` | 35757 |
| `SPELL_RED_LIGHTNING_BOLT` | 39990 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/auchindoun/sethekk_halls/sethekk_halls.h`

Encounter bits: `TYPE_SYTH`, `TYPE_ANZU`, `TYPE_IKISS`

| Token | Id |
|-------|---:|
| `NPC_ANZU` | 23035 |
| `NPC_BROOD_OF_ANZU` | 23132 |
| `NPC_INVIS_RAVEN_GOD_PORTAL` | 23046 |
| `NPC_INVIS_RAVEN_GOD_TARGET` | 23057 |
| `NPC_INVIS_RAVEN_GOD_CASTER` | 23058 |
| `GO_IKISS_SWING_DOOR` | 183398 |
| `GO_IKISS_CHEST` | 187372 |
| `GO_RAVENS_CLAW` | 185554 |
| `GO_MOONSTONE` | 185590 |
| `GO_TEST_RIFT` | 185595 |

| Spell token | Id |
|-------------|---:|
| `SPELL_PORTAL` | 39952 |
| `SPELL_SUMMONING_BEAMS` | 39978 |
| `SPELL_RED_LIGHTNING` | 39990 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

