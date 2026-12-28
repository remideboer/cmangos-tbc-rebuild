# Spell packets (cast, targets, start/go, result)

TBC has **no** `SMSG_CAST_FAILED`. Cast failure is `SMSG_CAST_RESULT` (`0x130`). Combat-log packets after a successful hit: [combat-log.md](combat-log.md).

All integers little-endian. Strings are UTF-8 null-terminated.

Source: `SpellCastTargets::read` / `::write` (`Spell.cpp` ~237–320), `Spell::SendSpellStart` / `SendSpellGo` / `SendCastResult`, `SpellHandler.cpp`.

## `CMSG_CAST_SPELL` (`0x12E`)

| Field | Type |
|-------|------|
| spellId | uint32 |
| castCount | uint8 | client-generated; echo in `SMSG_CAST_RESULT` / `SMSG_SPELL_START` |
| targets | SpellCastTargets | see below |

Passive spells and unknown ids: ignore (CMaNGOS logs and consumes remainder). Players may only cast known spells (or the spell on the item being used).

## SpellCastTargets

`uint32 m_targetMask` then optional fields. Object GUIDs in this block are **packed**. Mask `0` (`TARGET_FLAG_SELF`) means no further fields on **read**.

`Unit::CastSpell` with a victim always writes `UNIT`, for creatures, totems and traps too, and also when the victim is the caster. The 2.4.3 client launches a missile only at a unit, a game object or a location in this block of `SMSG_SPELL_GO` (`client-re/notes/p5-combat-log.md`); without one a miss with a missile speed never reaches the combat log (D-57).

### Flags (`SpellCastTargetFlags`)

| Value | Name | Wire extra (CMSG read) |
|------:|------|------------------------|
| `0x00000000` | `SELF` | none |
| `0x00000001` | `UNUSED1` | none |
| `0x00000002` | `UNIT` | packed GUID |
| `0x00000004` | `UNIT_RAID` | none |
| `0x00000008` | `UNIT_PARTY` | none |
| `0x00000010` | `ITEM` | packed GUID (player caster) |
| `0x00000020` | `SOURCE_LOCATION` | `float x,y,z` |
| `0x00000040` | `DEST_LOCATION` | `float x,y,z` |
| `0x00000080` | `UNIT_ENEMY` | packed GUID (with UNIT / MINIPET) |
| `0x00000100` | `UNIT_ALLY` | none |
| `0x00000200` | `CORPSE_ENEMY` | packed GUID (after string) |
| `0x00000400` | `UNIT_DEAD` | none |
| `0x00000800` | `GAMEOBJECT` | packed GUID |
| `0x00001000` | `TRADE_ITEM` | packed GUID (player caster) |
| `0x00002000` | `STRING` | C-string |
| `0x00004000` | `LOCKED` | packed GUID (GO) |
| `0x00008000` | `CORPSE_ALLY` | packed GUID (after string) |
| `0x00010000` | `UNIT_MINIPET` | packed GUID |

Several flags are unused in 2.4.3 DBC but the client can still set them.

### CMSG read order (`SpellCastTargets::read`)

1. `uint32` mask. If `mask == 0`, stop.
2. If `UNIT | UNIT_MINIPET | UNIT_ENEMY`: packed unit GUID.
3. If `GAMEOBJECT | LOCKED`: packed GO GUID.
4. If `ITEM | TRADE_ITEM` **and** caster is a player: packed item GUID.
5. If `SOURCE_LOCATION`: `float x,y,z` (reject invalid map coords).
6. If `DEST_LOCATION`: `float x,y,z`.
7. If `STRING`: null-terminated string.
8. If `CORPSE_ALLY | CORPSE_ENEMY`: packed corpse GUID (**after** the string).

### SMSG write order (`SpellCastTargets::write`) — **not the same**

1. `uint32` mask.
2. If `UNIT | CORPSE_ENEMY | GAMEOBJECT | CORPSE_ALLY | UNIT_MINIPET`: **exactly one** packed GUID, first match:
   - `UNIT` → unit pack GUID, else `uint8(0)`
   - else `GAMEOBJECT` → GO pack GUID, else `uint8(0)`
   - else corpse flags → corpse packed GUID
   - else `uint8(0)` (covers lone `UNIT_MINIPET`)
3. If `ITEM | TRADE_ITEM`: item pack GUID, else `uint8(0)`.
4. Source floats, dest floats, string — same as read.
5. **No** trailing corpse field. `LOCKED` alone does not write a GO GUID. `UNIT_ENEMY` alone does not write a unit GUID unless `UNIT` is also set.

Rebuilds must implement read and write separately. Do not round-trip CMSG bytes into SMSG.

## `SMSG_SPELL_START` (`0x131`)

Cast time begins. Sent to caster + nearby.

| Field | Type |
|-------|------|
| casterOrItem | packed GUID | cast item if present, else true caster |
| caster | packed GUID | empty packed GUID if true caster is a GO; else the unit caster |
| spellId | uint32 |
| castCount | uint8 |
| castFlags | uint16 | base `CAST_FLAG_UNKNOWN2 = 0x2`; OR `HIDDEN_COMBATLOG = 0x1` if aura-triggered; OR `AMMO = 0x20` if ammo required |
| timer | uint32 | remaining cast time (ms) |
| targets | SpellCastTargets | **write** order |
| ammo | optional | if `AMMO`: `uint32 displayId`, `uint32 inventoryType` |

## `SMSG_SPELL_GO` (`0x132`)

Spell executes (instant or after timer). **No** `castCount`.

| Field | Type |
|-------|------|
| casterOrItem | packed GUID | item / forwarded retain-item / else true caster |
| caster | packed GUID | empty if true caster is GO |
| spellId | uint32 |
| castFlags | uint16 | base `CAST_FLAG_UNKNOWN9 = 0x100`; plus hidden / ammo / `PERSISTENT_AA = 0x10` / `UNKNOWN7 = 0x40` if cast item |
| timestamp | uint32 | map current MS time |
| hits | | see below |
| misses | | see below |
| targets | SpellCastTargets | write order |
| ammo | optional | same as START |

### Hit / miss lists (GO only)

| Field | Type |
|-------|------|
| hitCount | uint8 | cap 255 |
| hits | hitCount × **raw uint64** GUID | units with `SPELL_MISS_NONE`, then all GO targets (GOs always hit) |
| missCount | uint8 | cap 255 |
| misses | per miss: **raw uint64** GUID, `uint8 missCondition`; if `SPELL_MISS_REFLECT` (`11`) extra `uint8 reflectResult` |

`SpellMissInfo`: [combat-log.md](combat-log.md).

## `SMSG_CAST_RESULT` (`0x130`)

Sent only to the caster session. **Not sent** if result is `SPELL_CAST_OK` (`0xFF`, server-only).

| Field | Type |
|-------|------|
| spellId | uint32 |
| result | uint8 | `SpellCastResult`; passive spells forced to `DONT_REPORT` (`0x19`) |
| castCount | uint8 | omitted on `SMSG_PET_CAST_FAILED` (`0x138`) |
| extra | variable | see switch below |

Pet casts use `SMSG_PET_CAST_FAILED` (spellId + result, no castCount, same extras).

### Extra payload (`SendCastResult` switch)

| Result | Extra |
|--------|--------|
| `REQUIRES_SPELL_FOCUS` (`0x61`) | `uint32` RequiredSpellFocus |
| `NOT_READY` (`0x3F`) | if cooldown-on-event attr: `uint32` permanent-cooldown bool |
| `REQUIRES_AREA` (`0x60`) | `uint32` area id (hardcoded for a few salves/elixirs; else spell AreaId) |
| `TOTEMS` (`0x7D`) | up to 2× `uint32` nonzero totem ids |
| `TOTEM_CATEGORY` (`0x7C`) | up to 2× `uint32` nonzero categories |
| `EQUIPPED_ITEM_CLASS` / `_MAINHAND` / `_OFFHAND` | `uint32` class, `uint32` subclass mask |
| `NEED_EXOTIC_AMMO` (`0x33`) | `uint32` subclass mask |
| `NEED_MORE_ITEMS` (`0x89`) | `uint32` param1, `uint32` param2 |
| `PREVENTED_BY_MECHANIC` (`0x92`) | `uint32` mechanic |
| `REAGENTS` (`0x5F`) | `uint32` item id |
| `MIN_SKILL` (`0x95`) | `uint32` `0` (placeholder SkillLine id) |

Other results: no extra bytes.

### `SpellCastResult` (client byte `0x00`–`0xA8`)

From `SpellDefines.h`. Prefix `SPELL_FAILED_` omitted. `SPELL_CAST_OK = 0xFF` must not appear on the wire.

| Hex | Name | Hex | Name |
|-----|------|-----|------|
| 00 | AFFECTING_COMBAT | 01 | ALREADY_AT_FULL_HEALTH |
| 02 | ALREADY_AT_FULL_MANA | 03 | ALREADY_AT_FULL_POWER |
| 04 | ALREADY_BEING_TAMED | 05 | ALREADY_HAVE_CHARM |
| 06 | ALREADY_HAVE_SUMMON | 07 | ALREADY_OPEN |
| 08 | AURA_BOUNCED | 09 | AUTOTRACK_INTERRUPTED |
| 0A | BAD_IMPLICIT_TARGETS | 0B | BAD_TARGETS |
| 0C | CANT_BE_CHARMED | 0D | CANT_BE_DISENCHANTED |
| 0E | CANT_BE_DISENCHANTED_SKILL | 0F | CANT_BE_PROSPECTED |
| 10 | CANT_CAST_ON_TAPPED | 11 | CANT_DUEL_WHILE_INVISIBLE |
| 12 | CANT_DUEL_WHILE_STEALTHED | 13 | CANT_STEALTH |
| 14 | CASTER_AURASTATE | 15 | CASTER_DEAD |
| 16 | CHARMED | 17 | CHEST_IN_USE |
| 18 | CONFUSED | 19 | DONT_REPORT |
| 1A | EQUIPPED_ITEM | 1B | EQUIPPED_ITEM_CLASS |
| 1C | EQUIPPED_ITEM_CLASS_MAINHAND | 1D | EQUIPPED_ITEM_CLASS_OFFHAND |
| 1E | ERROR | 1F | FIZZLE |
| 20 | FLEEING | 21 | FOOD_LOWLEVEL |
| 22 | HIGHLEVEL | 23 | HUNGER_SATIATED |
| 24 | IMMUNE | 25 | INTERRUPTED |
| 26 | INTERRUPTED_COMBAT | 27 | ITEM_ALREADY_ENCHANTED |
| 28 | ITEM_GONE | 29 | ITEM_NOT_FOUND |
| 2A | ITEM_NOT_READY | 2B | LEVEL_REQUIREMENT |
| 2C | LINE_OF_SIGHT | 2D | LOWLEVEL |
| 2E | LOW_CASTLEVEL | 2F | MAINHAND_EMPTY |
| 30 | MOVING | 31 | NEED_AMMO |
| 32 | NEED_AMMO_POUCH | 33 | NEED_EXOTIC_AMMO |
| 34 | NOPATH | 35 | NOT_BEHIND |
| 36 | NOT_FISHABLE | 37 | NOT_FLYING |
| 38 | NOT_HERE | 39 | NOT_INFRONT |
| 3A | NOT_IN_CONTROL | 3B | NOT_KNOWN |
| 3C | NOT_MOUNTED | 3D | NOT_ON_TAXI |
| 3E | NOT_ON_TRANSPORT | 3F | NOT_READY |
| 40 | NOT_SHAPESHIFT | 41 | NOT_STANDING |
| 42 | NOT_TRADEABLE | 43 | NOT_TRADING |
| 44 | NOT_UNSHEATHED | 45 | NOT_WHILE_GHOST |
| 46 | NO_AMMO | 47 | NO_CHARGES_REMAIN |
| 48 | NO_CHAMPION | 49 | NO_COMBO_POINTS |
| 4A | NO_DUELING | 4B | NO_ENDURANCE |
| 4C | NO_FISH | 4D | NO_ITEMS_WHILE_SHAPESHIFTED |
| 4E | NO_MOUNTS_ALLOWED | 4F | NO_PET |
| 50 | NO_POWER | 51 | NOTHING_TO_DISPEL |
| 52 | NOTHING_TO_STEAL | 53 | ONLY_ABOVEWATER |
| 54 | ONLY_DAYTIME | 55 | ONLY_INDOORS |
| 56 | ONLY_MOUNTED | 57 | ONLY_NIGHTTIME |
| 58 | ONLY_OUTDOORS | 59 | ONLY_SHAPESHIFT |
| 5A | ONLY_STEALTHED | 5B | ONLY_UNDERWATER |
| 5C | OUT_OF_RANGE | 5D | PACIFIED |
| 5E | POSSESSED | 5F | REAGENTS |
| 60 | REQUIRES_AREA | 61 | REQUIRES_SPELL_FOCUS |
| 62 | ROOTED | 63 | SILENCED |
| 64 | SPELL_IN_PROGRESS | 65 | SPELL_LEARNED |
| 66 | SPELL_UNAVAILABLE | 67 | STUNNED |
| 68 | TARGETS_DEAD | 69 | TARGET_AFFECTING_COMBAT |
| 6A | TARGET_AURASTATE | 6B | TARGET_DUELING |
| 6C | TARGET_ENEMY | 6D | TARGET_ENRAGED |
| 6E | TARGET_FRIENDLY | 6F | TARGET_IN_COMBAT |
| 70 | TARGET_IS_PLAYER | 71 | TARGET_IS_PLAYER_CONTROLLED |
| 72 | TARGET_NOT_DEAD | 73 | TARGET_NOT_IN_PARTY |
| 74 | TARGET_NOT_LOOTED | 75 | TARGET_NOT_PLAYER |
| 76 | TARGET_NO_POCKETS | 77 | TARGET_NO_WEAPONS |
| 78 | TARGET_UNSKINNABLE | 79 | THIRST_SATIATED |
| 7A | TOO_CLOSE | 7B | TOO_MANY_OF_ITEM |
| 7C | TOTEM_CATEGORY | 7D | TOTEMS |
| 7E | TRAINING_POINTS | 7F | TRY_AGAIN |
| 80 | UNIT_NOT_BEHIND | 81 | UNIT_NOT_INFRONT |
| 82 | WRONG_PET_FOOD | 83 | NOT_WHILE_FATIGUED |
| 84 | TARGET_NOT_IN_INSTANCE | 85 | NOT_WHILE_TRADING |
| 86 | TARGET_NOT_IN_RAID | 87 | DISENCHANT_WHILE_LOOTING |
| 88 | PROSPECT_WHILE_LOOTING | 89 | NEED_MORE_ITEMS |
| 8A | TARGET_FREEFORALL | 8B | NO_EDIBLE_CORPSES |
| 8C | ONLY_BATTLEGROUNDS | 8D | TARGET_NOT_GHOST |
| 8E | TOO_MANY_SKILLS | 8F | TRANSFORM_UNUSABLE |
| 90 | WRONG_WEATHER | 91 | DAMAGE_IMMUNE |
| 92 | PREVENTED_BY_MECHANIC | 93 | PLAY_TIME |
| 94 | REPUTATION | 95 | MIN_SKILL |
| 96 | NOT_IN_ARENA | 97 | NOT_ON_SHAPESHIFT |
| 98 | NOT_ON_STEALTHED | 99 | NOT_ON_DAMAGE_IMMUNE |
| 9A | NOT_ON_MOUNTED | 9B | TOO_SHALLOW |
| 9C | TARGET_NOT_IN_SANCTUARY | 9D | TARGET_IS_TRIVIAL |
| 9E | BM_OR_INVISGOD | 9F | EXPERT_RIDING_REQUIREMENT |
| A0 | ARTISAN_RIDING_REQUIREMENT | A1 | NOT_IDLE |
| A2 | NOT_INACTIVE | A3 | PARTIAL_PLAYTIME |
| A4 | NO_PLAYTIME | A5 | NOT_IN_BATTLEGROUND |
| A6 | ONLY_IN_ARENA | A7 | TARGET_LOCKED_TO_RAID_INSTANCE |
| A8 | UNKNOWN | | |

Slice 7 starters commonly hit `OUT_OF_RANGE`, `NO_POWER`, `NOT_READY`, `LINE_OF_SIGHT`, `MOVING`, `SILENCED`, `TRY_AGAIN`, `INTERRUPTED`.

## Cancel

| Opcode | Id | Payload |
|--------|-----|---------|
| `CMSG_CANCEL_CAST` | `0x12F` | `uint32` spellId |
| `CMSG_CANCEL_AURA` | `0x136` | `uint32` spellId |
| `CMSG_CANCEL_AUTO_REPEAT_SPELL` | `0x26D` | empty |

A client in a form sends `CMSG_CANCEL_AURA` for that form by itself before `CMSG_CAST_SPELL` (`006f9916` checks the form, `006f9932` calls `0060f610`), unless the spell needs another form (`ONLY_SHAPESHIFT`) or the form does not allow it (`0060aac0`). So Cat Form from Bear Form arrives as two packets, and the server may refuse a cast in the wrong form.

Interrupt also sends [combat-log.md](combat-log.md) `SMSG_SPELL_FAILURE` + `SMSG_SPELL_FAILED_OTHER`.

### `CMSG_CANCEL_CHANNELLING` (`0x13B`)

uint32 spellId (skipped). Interrupt `CURRENT_CHANNELED_SPELL`. Ignore if mover is another player.

### `MSG_CHANNEL_START` (`0x139`) / `MSG_CHANNEL_UPDATE` (`0x13A`)

START: packed caster, `uint32` spellId, `uint32` duration (ms). UPDATE: packed caster, `uint32` time left (ms); **0** ends the bar. Both to caster + nearby (`Spell::SendChannelStart`, `Spell::SendChannelUpdate`). The beam or pose comes from `UNIT_FIELD_CHANNEL_OBJECT` and `UNIT_CHANNEL_SPELL`.

### `SMSG_SPELL_DELAYED` (`0x1E2`)

Packed caster, `uint32` delay (ms). A direct hit moves the cast bar back: 1000 ms, then 200 ms less each time, at least 200 ms, never past the start (`Spell::Delayed`). To caster + nearby. Our server sends it for a companion too (custom); creatures and pets are not delayed.

### `CMSG_GAMEOBJ_USE` (`0x0B1`)

| Field | Type |
|-------|------|
| go | uint64 | **raw** |

Self-mover, not teleporting, in interact range, spawned, not GENERIC type, not `GO_FLAG_IN_USE` / `NO_INTERACT`, `CanUseNow`. Then `GameObject::Use`. Spell-locked GOs must not use this (cast instead).

### `CMSG_FAR_SIGHT` (`0x27A`)

uint8 op: **0** reset camera, **1** set view to `GetFarSightGuid()` object.

### `MSG_TALENT_WIPE_CONFIRM` (`0x2AA`)

S2C is the question: trainer guid **raw** uint64 + price uint32, after `SMSG_GOSSIP_COMPLETE` (`SendTalentWipeConfirm`). C2S is the yes: the same guid (`UNIT_NPC_FLAG_TRAINER`, `CanTrainAndResetTalentsOf`). `resetTalents()` sends `SMSG_REMOVED_SPELL` (`0x203`, uint16 spell id) per lost spell; the trainer then casts **14867**. Too little money: `SMSG_BUY_FAILED` 2, then S2C guid 0 + price 0.

### `CMSG_UNLEARN_SKILL` (`0x202`)

uint32 skillId. Must have `SKILL_FLAG_CAN_UNLEARN`. `SetSkillStep(skill, 0)`.

### `CMSG_SETSHEATHED` (`0x1E0`)

uint32 sheath (`< MAX_SHEATH_STATE`).

### `CMSG_STANDSTATECHANGE` (`0x101`)

uint32 stand/sit/sleep/kneel only. `PREVENT_ANIM` → ignore. Interrupt anim-cancel auras; `SetStandState`.

### `CMSG_CANCEL_GROWTH_AURA` (`0x29B`)

Empty; **no-op**.

### `CMSG_CANCEL_MOUNT_AURA` (`0x375`)

Empty. Not mounted / taxi flying → sys message. Else remove `SPELL_AURA_MOUNTED` and `Unmount`.

### `CMSG_GET_MIRRORIMAGE_DATA` (`0x400`)

Creature guid **raw**. Needs `SPELL_AURA_MIRROR_IMAGE`. `SMSG_MIRRORIMAGE_DATA` (`0x401`): guid, displayId uint32, race, gender (no classId on 8606), then if caster is player: skin/face/hair/haircolor/facial uint8, guildId uint32, equipment display ids (helm hidden → 0).

## Source

- `mangos-tbc/src/game/Spells/Spell.cpp` (`SpellCastTargets`, `SendCastResult`, `SendSpellStart`, `SendSpellGo`, `WriteSpellGoTargets`)
- `mangos-tbc/src/game/Spells/SpellTargetDefines.h`
- `mangos-tbc/src/game/Spells/SpellDefines.h` (`SpellCastResult`)
- `mangos-tbc/src/game/Spells/SpellHandler.cpp`
