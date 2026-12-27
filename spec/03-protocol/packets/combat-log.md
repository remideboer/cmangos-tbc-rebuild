# Combat log and melee

Damage/heal numbers in these packets **must match** the health (or power) delta applied to the unit. Hit-table math: [combat-and-threat.md](../../05-domain/combat-and-threat.md). This file is wire only.

Cast start/go/result: [spell.md](spell.md). Loot window after a creature dies: [loot.md](loot.md).

All integers little-endian. Packed GUID vs raw `uint64` is called out per opcode — they are **not** interchangeable.

## Client: selection and auto-attack

### `CMSG_SET_SELECTION` (`0x13D`)

| Field | Type |
|-------|------|
| guid | uint64 | target; `0` clears |

Sets the player's (and mover's) selection. No reply.

### `CMSG_ATTACKSWING` (`0x141`)

| Field | Type |
|-------|------|
| guid | uint64 | victim (must be a unit) |

Starts melee auto-attack if the mover can attack now (`Unit::CanAttackNow`). Server replies with `SMSG_ATTACKSTART` (attacker = player) to nearby, including the attacker.

Out of melee range: also `SMSG_ATTACKSWING_NOTINRANGE`. Not facing the victim (`HasInArc` `2π/3`): `SMSG_ATTACKSWING_BADFACING` (empty payload); no `SMSG_ATTACKERSTATEUPDATE`. The creature does **not** `AttackStart` from this opcode. Hostile NPCs pull via `MoveInLineOfSight` / `DetectOrAttack` when the player is inside `GetAttackDistance`. Neutral NPCs pull only after a melee (or spell) hit (`AttackedBy`).

### `CMSG_ATTACKSTOP` (`0x142`)

Empty. Stops auto-attack; server sends `SMSG_ATTACKSTOP`.

## `SMSG_ATTACKSTART` (`0x143`)

| Field | Type |
|-------|------|
| attacker | **uint64** GUID |
| victim | **uint64** GUID |

## `SMSG_ATTACKSTOP` (`0x144`)

| Field | Type |
|-------|------|
| attacker | packed GUID |
| victim | packed GUID |
| nowDead | uint32 | `1` if the **attacker** is dead, else `0` |

## `SMSG_ATTACKERSTATEUPDATE` (`0x14A`)

One melee swing result. Source: `Unit::SendAttackStateUpdate`.

| Field | Type |
|-------|------|
| hitInfo | uint32 | melee `HitInfo` bits |
| attacker | packed GUID |
| target | packed GUID |
| totalDamage | uint32 |
| lineCount | uint8 | weapon damage lines |
| lines | lineCount × (see below) |
| targetState | uint32 | `VictimState` |
| unk | uint32 | always `0` |
| spellId | uint32 | always `0` on this path (`HITINFO_NOACTION` if a spell swing) |
| blocked | uint32 |
| debug | optional | only if `hitInfo & HITINFO_UNK0` — do not set for slice 6 |

Per line:

| Field | Type |
|-------|------|
| damageSchoolMask | uint32 |
| damage | float | same magnitude as the integer |
| damage | uint32 |
| absorb | uint32 |
| resist | int32 |

Rebuild slice 6: `lineCount = 1`, no debug blob.

### Melee `HitInfo`

| Name | Value |
|------|------:|
| `NORMALSWING` | `0x00000000` |
| `UNK0` | `0x00000001` | extends packet; leave unset |
| `NORMALSWING2` | `0x00000002` |
| `LEFTSWING` | `0x00000004` |
| `MISS` | `0x00000010` |
| `ABSORB` | `0x00000020` |
| `RESIST` | `0x00000040` |
| `CRITICALHIT` | `0x00000080` |
| `BLOCK` | `0x00000800` |
| `GLANCING` | `0x00004000` |
| `CRUSHING` | `0x00008000` |
| `NOACTION` | `0x00010000` |
| `SWINGNOHITSOUND` | `0x00080000` |

### `VictimState`

| Name | Value |
|------|------:|
| `UNAFFECTED` | 0 |
| `NORMAL` | 1 |
| `DODGE` | 2 |
| `PARRY` | 3 |
| `INTERRUPT` | 4 |
| `BLOCKS` | 5 |
| `EVADES` | 6 |
| `IS_IMMUNE` | 7 |
| `DEFLECTS` | 8 |

## `SMSG_SPELLNONMELEEDAMAGELOG` (`0x250`)

Spell (and ranged) damage line. `HitInfo` here is **`SpellHitType`**, not melee `HitInfo`.

| Field | Type |
|-------|------|
| target | packed GUID |
| attacker | packed GUID |
| spellId | uint32 |
| damage | uint32 | after absorb/resist/block accounting |
| schoolMask | uint8 |
| absorb | uint32 |
| resist | int32 |
| periodicLog | uint8 | `1` → client uses periodic-style text |
| unused | uint8 |
| blocked | uint32 |
| hitInfo | uint32 | `SpellHitType` |
| debugExtend | uint8 | `0` unless debug bits; slice 7: always `0` |

### `SpellHitType`

| Name | Value |
|------|------:|
| `CRIT_DEBUG` | `0x01` |
| `CRIT` | `0x02` |
| `HIT_DEBUG` | `0x04` |
| `SPLIT` | `0x08` |
| `VICTIM_IS_ATTACKER` | `0x10` |
| `ATTACK_TABLE_DEBUG` | `0x20` |

Starter spell crit: set `CRIT` only.

## `SMSG_PERIODICAURALOG` (`0x24E`)

DoT / HoT / energize tick. CMaNGOS always sends `count = 1`.

| Field | Type |
|-------|------|
| target | packed GUID |
| caster | packed GUID |
| spellId | uint32 |
| count | uint32 | `1` |
| auraId | uint32 | `SPELL_AURA_*` |
| payload | | by `auraId` |

| Aura | Payload |
|------|---------|
| `PERIODIC_DAMAGE` / `PERIODIC_DAMAGE_PERCENT` | `uint32` damage, `uint32` schoolMask, `uint32` absorb, `int32` resist |
| `PERIODIC_HEAL` / `OBS_MOD_HEALTH` | `uint32` amount |
| `OBS_MOD_MANA` / `PERIODIC_ENERGIZE` | `uint32` powerType, `uint32` amount |
| `PERIODIC_MANA_LEECH` | `uint32` powerType, `uint32` amount, `float` multiplier |
| other | do **not** send |

## `SMSG_SPELLORDAMAGE_IMMUNE` (`0x263`)

A periodic tick or a damage shield that did nothing because the target is immune. CMaNGOS `Unit::SendSpellOrDamageImmune`. A cast that is stopped is on the miss list of `SMSG_SPELL_GO` with reason `7`.

| Field | Type |
|-------|------|
| caster | uint64 GUID |
| target | uint64 GUID |
| spellId | uint32 |
| debugExtend | uint8 | `0` |

## `SMSG_SPELLLOGMISS` (`0x24B`)

Only for a damage shield that missed (CMaNGOS `Unit.cpp:2415`). The client writes every one of these as `DAMAGE_SHIELD_MISSED`. An ordinary miss, resist, dodge or immune is on the miss list of `SMSG_SPELL_GO`, from which the client writes `SPELL_MISSED`; sending both shows the miss twice (`client-re/notes/p5-combat-log.md`). A hit without a cast of its own, such as an extra target of a cleave, gets its own `SMSG_SPELL_GO` when it misses.

| Field | Type |
|-------|------|
| spellId | uint32 |
| caster | **uint64** GUID |
| unk | uint8 | `0` |
| targetCount | uint32 | `1` on this path |
| target | **uint64** GUID |
| missInfo | uint8 | `SpellMissInfo` |

### `SpellMissInfo`

| Name | Value |
|------|------:|
| `NONE` | 0 |
| `MISS` | 1 |
| `RESIST` | 2 |
| `DODGE` | 3 |
| `PARRY` | 4 |
| `BLOCK` | 5 |
| `EVADE` | 6 |
| `IMMUNE` | 7 |
| `IMMUNE2` | 8 |
| `DEFLECT` | 9 |
| `ABSORB` | 10 |
| `REFLECT` | 11 |

Used on `SMSG_SPELL_GO` miss rows and this opcode.

## `SMSG_SPELL_FAILURE` (`0x133`) / `SMSG_SPELL_FAILED_OTHER` (`0x2A6`)

`Spell::SendInterrupted` sends **both** to the set (caster included).

`SMSG_SPELL_FAILURE`: packed caster GUID, `uint32` spellId, `uint8` result (`SpellCastResult`).

`SMSG_SPELL_FAILED_OTHER`: packed caster GUID, `uint32` spellId — **no** result byte.

## `SMSG_SPELLLOGEXECUTE` (`0x24C`) — frame only

Not required for a damaging starter spell (use `SPELLNONMELEEDAMAGELOG`). Frame:

| Field | Type |
|-------|------|
| caster | packed GUID |
| spellId | uint32 |
| effectCount | uint32 | patched at send |
| per effect | `uint32` `SPELL_EFFECT_*`, `uint32` targetCount, then per-target fields |

Per-effect target payloads vary (`SpellEffects.cpp`). Slice 7 may omit this opcode. Do not invent extra fields.

## `SMSG_ENVIRONMENTALDAMAGELOG` (`0x1FC`)

`Unit::SendEnvironmentalDamageLog`, to the player and everybody near.

| Field | Type | Notes |
|-------|------|-------|
| guid | uint64 | raw, not packed |
| type | uint8 | 0 exhausted, 1 drowning, 2 fall, 3 lava, 4 slime, 5 fire. The server's own 6 (fall to void) goes out as 2 |
| damage | uint32 | |
| absorbed | uint32 | |
| resisted | int32 | |

Fire (5) is a campfire or another trap with effect 7 (`Spell::EffectEnvironmentalDMG`): `SMSG_SPELLNONMELEEDAMAGELOG` goes out first, and this one repeats the damage that was left, with 0 absorbed and 0 resisted. Always the least of the damage of the spell, no critical hit, and only for players.

A fall hurts from 14.57 yards by `0.018 × (yards − Safe Fall) − 0.2426` of the full health; Feather Fall, hover, flight, transports and physical immunity take it away. Drowning and exhaustion cost a fifth of the full health plus up to a point per level. Lava costs 605 to 610, less fire absorption. A deadly fall wears the gear by 10 %; the others, and a fall out of the world (z below −500, full health), do not.

## Source

- `mangos-tbc/src/game/Combat/CombatHandler.cpp`
- `mangos-tbc/src/game/Entities/Unit.cpp` (`SendMeleeAttackStart/Stop`, `SendAttackStateUpdate`, `SendSpellNonMeleeDamageLog`, `SendPeriodicAuraLog`, `SendSpellMiss`)
- `mangos-tbc/src/game/Entities/Unit.h` (`HitInfo`, `VictimState`)
- `mangos-tbc/src/game/Globals/SharedDefines.h` (`SpellMissInfo`, `SpellHitType`)
- `mangos-tbc/src/game/Spells/Spell.cpp` (`SendInterrupted`, `SpellLog`)
