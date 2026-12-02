# Auchenai Crypts

Map **558**. Source folder `scripts/outland/auchindoun/auchenai_crypts`. Algorithms from C++ timers and spell ids — do not invent phases.



## Boss template fields

Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.

### `outland/auchindoun/auchenai_crypts/boss_exarch_maladaar.cpp`

SDName: Boss_Exarch_Maladaar

ScriptNames: `boss_exarch_maladaar`, `mob_stolen_soul`

| Token | Id |
|-------|---:|
| `NPC_STOLEN_SOUL` | 18441 |
| `NPC_DORE` | 19412 |
| `NPC_AVATAR_MARTYRED` | 18478 |

| Spell token | Id |
|-------------|---:|
| `SPELL_STOLEN_SOUL_DISPEL` | 33326 |
| `SPELL_MOONFIRE` | 37328 |
| `SPELL_FIREBALL` | 37329 |
| `SPELL_MIND_FLAY` | 37330 |
| `SPELL_HEMORRHAGE` | 37331 |
| `SPELL_FROSTSHOCK` | 37332 |
| `SPELL_CURSE_OF_AGONY` | 37334 |
| `SPELL_MORTAL_STRIKE` | 37335 |
| `SPELL_FREEZING_TRAP` | 37368 |
| `SPELL_HAMMER_OF_JUSTICE` | 37369 |
| `SPELL_PLAGUE_STRIKE` | 58339 |
| `SPELL_SET_BASE` | 1844100 |
| `SPELL_RIBBON_OF_SOULS` | 32422 |
| `SPELL_SOUL_SCREAM` | 32421 |
| `SPELL_STOLEN_SOUL` | 32346 |
| `SPELL_STOLEN_SOUL_VISUAL` | 32395 |
| `SPELL_SUMMON_AVATAR` | 32424 |
| `SPELL_PHASE_IN` | 33422 |
| `SPELL_STOLEN_SOUL_SUMMON` | 32360 |

| Action | Timer / flag |
|--------|----------------|
| `MALADAAR_SUMMON_AVATAR` | `true` |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

### `outland/auchindoun/auchenai_crypts/boss_shirrak.cpp`

SDName: boss_shirrak

ScriptNames: `boss_shirrak`

| Token | Id |
|-------|---:|
| `NPC_FOCUS_FIRE` | 18374 |

| Spell token | Id |
|-------------|---:|
| `SPELL_CARNIVOROUS_BITE` | 36383 |
| `SPELL_CARNIVOROUS_BITE_H` | 39382 |
| `SPELL_INHIBIT_MAGIC` | 32264 |
| `SPELL_INHIBIT_MAGIC_TRIGGER` | 33460 |
| `SPELL_ATTRACT_MAGIC` | 32265 |
| `SPELL_FOCUS_TARGET_VISUAL` | 32286 |
| `SPELL_BIRTH` | 26262 |
| `SPELL_FOCUS_FIRE_SUMMON` | 32283 |
| `SPELL_FOCUS_FIRE_CALLBACK` | 32300 |
| `SPELL_FOCUS_FIRE_AURA` | 32291 |

Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.

