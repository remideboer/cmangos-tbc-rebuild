# Pet, stable, totem packets

Hunter pets, warlock summons, charm/possess bars, hunter stables, shaman totems. Domain: [pets.md](../../05-domain/pets.md). GUIDs on this path are **raw uint64** unless noted.

All integers little-endian. Action-bar packed dword: `MAKE_UNIT_ACTION_BUTTON(action, type)` = `action | (type << 24)` (`action` low 24 bits).

```mermaid
flowchart TB
  summon[SUMMON_PET / tame]
  bar[SMSG_PET_SPELLS]
  act[CMSG_PET_ACTION]
  stable[MSG_LIST_STABLED_PETS]
  summon --> bar
  bar --> act
  bar --> stable
```

## What the client needs of the pet itself (8606, read in `Wow.exe`)

- **Class.** The pet window takes the class byte of `UNIT_FIELD_BYTES_0` minus 1 as an index into the gt tables for hit and critical strikes (`0060B750` calls `006ED920`, the lookup is `006ED9D0`). Class 0 gives a null row and ERROR #132 at `006ED9FF`. Every creature therefore has a class: `creature_template.UnitClass`, a companion that of its character, a tamed beast warrior.
- **Whole GUID.** The unit "pet" is `UNIT_FIELD_CHARM`, else `UNIT_FIELD_SUMMON` (`00540F70`). When no object has that GUID and the upper half is 0, `SetPortraitTexture` (`00546EF0`) takes it for a player and uses race and gender from the name cache; race 0 gives ERROR #132 at `0055DD41`. A values update with the lower half of a GUID field always carries the upper half too.

## Action / command

### `CMSG_PET_ACTION` (`0x175`)

| Field | Type |
|-------|------|
| pet | uint64 | **raw** |
| data | uint32 | packed action: spell/command in low 24, `ActiveStates` in high 8 |
| target | uint64 | **raw** (attack / spell target; 0 if none) |

Must be the player's pet or charm (`GetMasterGuid`). Dead → `SMSG_PET_ACTION_FEEDBACK` `FEEDBACK_PET_DEAD` (1). Possessed units only accept `ACT_COMMAND` (`0x07`).

`ACT_COMMAND` (`0x07`) + command id:

| Command | Id | Effect |
|---------|----|--------|
| STAY | 0 | stop attack; `COMMAND_STAY` |
| FOLLOW | 1 | retreat + follow |
| ATTACK | 2 | attack `target`; path/LOS/habitat checks; no path → feedback 3 |
| DISMISS | 3 | warlock/temp: despawn; hunter: **no-op** (must use Dismiss Pet spell); charm: break |

`ACT_REACTION` (`0x06`): `REACT_PASSIVE` (0) / `DEFENSIVE` (1) / `AGGRESSIVE` (2).

`ACT_ENABLED` (`0xC1`) / `ACT_DISABLED` (`0x81`) / `ACT_PASSIVE` (`0x01`): cast learned non-passive spell at `target` (`TRIGGERED_PET_CAST`). Out of range: open spell then attack-move.

### `CMSG_PET_STOP_ATTACK` (`0x2EA`)

| Field | Type |
|-------|------|
| pet | uint64 | **raw** |

`AttackStop` if owned and alive.

### `CMSG_PET_SET_ACTION` (`0x174`)

| Field | Type |
|-------|------|
| pet | uint64 | **raw** |
| position | uint32 | bar index `< 10` |
| data | uint32 | packed button |

Packet size **24** bytes after header → **two** (position, data) pairs (swap). Command/reaction buttons cannot be removed (count==1 with those types → ignore).

### `CMSG_PET_CAST_SPELL` (`0x1F0`)

| Field | Type |
|-------|------|
| pet | uint64 | **raw** |
| spellId | uint32 |
| targets | SpellCastTargets | [spell.md](spell.md) `ReadForCaster(pet)` |

Learned, non-passive, ready. `TRIGGERED_PET_CAST`. Hunter pets may `CheckLearning`.

### `CMSG_PET_SPELL_AUTOCAST` (`0x2F3`)

| Field | Type |
|-------|------|
| pet | uint64 | **raw** |
| spellId | uint32 |
| state | uint8 | 1 on, 0 off |

Must know spell and be autocastable.

### `CMSG_PET_CANCEL_AURA` (`0x26B`)

| Field | Type |
|-------|------|
| pet | uint64 | **raw** |
| spellId | uint32 |

Own pet or charm. Dead → feedback 1.

## Name / abandon / unlearn

### `CMSG_PET_NAME_QUERY` (`0x052`)

| Field | Type |
|-------|------|
| petNumber | uint32 | `UNIT_FIELD_PETNUMBER` |
| pet | uint64 | **raw** |

### `SMSG_PET_NAME_QUERY_RESPONSE` (`0x053`)

Unknown pet: `petNumber`, uint8 0, uint32 0, uint8 0.

Else:

| Field | Type |
|-------|------|
| petNumber | uint32 |
| name | string |
| timestamp | uint32 | `UNIT_FIELD_PET_NAME_TIMESTAMP`, never 0: set anew whenever the pet gets a body |
| declined | uint8 | 1 → five declined-name strings |

### `CMSG_PET_RENAME` (`0x177`)

| Field | Type |
|-------|------|
| pet | uint64 | **raw** |
| name | string |
| declined | uint8 | 1 → five strings |

Hunter pet with `UNIT_CAN_BE_RENAMED` only. Fail → `SMSG_PET_NAME_INVALID`. Success: clear rename flag, `character_pet.name` + `renamed=1`, optional `character_pet_declinedname`.

### `SMSG_PET_NAME_INVALID` (`0x178`)

| Field | Type |
|-------|------|
| error | uint32 | `PetNameInvalidReason` (1 invalid, 2 no name, 3 too short, 4 too long, …) |
| name | string |
| hasDeclined | uint8 |
| declined | 5× string | if hasDeclined |

### `CMSG_PET_ABANDON` (`0x176`)

| Field | Type |
|-------|------|
| pet | uint64 | **raw** |

Hunter: `Unsummon(PET_SAVE_AS_DELETED)`. Other pet: corpse. Charm: break.

### `CMSG_PET_UNLEARN` (`0x2F0`)

| Field | Type |
|-------|------|
| pet | uint64 | **raw** |

Hunter pet with more than one spell. Cost `resetTalentsCost()`; not enough money → `SMSG_BUY_FAILED`. Unlearn all, restore TP `level × (loyalty − 1)`, clear spell bar slots, relearn passives, `PetSpellInitialize`.

### `SMSG_PET_UNLEARN_CONFIRM` (`0x2F1`)

Trainer gossip path (`SendPetSkillWipeConfirm`):

| Field | Type |
|-------|------|
| pet | uint64 | **raw** |
| cost | uint32 |

## Bar / mode / feedback (S2C)

### `SMSG_PET_SPELLS` (`0x179`)

Controlled pet (`PetSpellInitialize`):

| Field | Type |
|-------|------|
| pet | uint64 | **raw**; **0** = hide bar (`RemovePetActionBar`) |
| time | uint32 | 0 |
| react | uint8 |
| command | uint8 |
| pad | uint16 | 0 |
| actionBar | 10 × uint32 | `BuildActionBar` |
| spellCount | uint8 |
| spells | spellCount × uint32 | packed `MAKE_UNIT_ACTION_BUTTON(spell, active)` |
| cdCount | uint8 |
| cooldowns | cdCount × (uint16 spellId, uint16 category, uint32 spellCdMs, uint32 catCdMs) | permanent CD: `catCdMs \|= 0x8000000` |

Possess: react/command packed as uint32 0; spellCount 0. Charm: same react/command as pet; extra charm spells for warlock demons.

### `SMSG_PET_MODE` (`0x17A`)

| Field | Type |
|-------|------|
| pet | uint64 | **raw** |
| flags | uint32 | `PetModeFlags` |

### `SMSG_PET_ACTION_FEEDBACK` (`0x2C6`)

| Field | Type |
|-------|------|
| msg | uint8 | 1 dead, 2 nothing to attack, 3 can't attack |

### `SMSG_PET_ACTION_SOUND` (`0x324`)

| Field | Type |
|-------|------|
| pet | uint64 | **raw** |
| talk | uint32 | 0 special spell, 1 attack |

### `SMSG_PET_DISMISS_SOUND` (`0x325`)

| Field | Type |
|-------|------|
| soundId | uint32 |
| x, y, z | float | |

### `SMSG_PET_TAME_FAILURE` (`0x173`)

| Field | Type |
|-------|------|
| reason | uint8 | `PETTAME_*` (1 invalid creature … 12 unknown) |

### `SMSG_PET_BROKEN` (`0x2AF`)

Empty. Happiness/loyalty collapse on a hunter pet.

## Hunter stable

`MAX_PET_STABLES = 2`. Slot prices: `StableSlotPrices.dbc`. NPC `UNIT_NPC_FLAG_STABLEMASTER` (or GM `.stable`). Only **hunter** pets.

### `MSG_LIST_STABLED_PETS` (`0x26F`)

C2S: npc guid **raw**.

S2C:

| Field | Type |
|-------|------|
| npc | uint64 | **raw** |
| count | uint8 | number of pet rows |
| boughtSlots | uint8 | `m_stableSlots` |
| pets | count × row | |

Each row: petNumber uint32, entry uint32, level uint32, name string, loyalty uint32, slot uint8. Client slot: **1** = current summoned, **slot+1** for DB slots 1–2, **3** = dismissed-not-in-slot.

### `CMSG_STABLE_PET` (`0x270`)

| Field | Type |
|-------|------|
| npc | uint64 | **raw** |

Move current hunter pet into first free bought slot. Success `SMSG_STABLE_RESULT` **0x08**. Dead / not hunter → tame-failure + **0x06**.

### `CMSG_UNSTABLE_PET` (`0x271`)

| Field | Type |
|-------|------|
| npc | uint64 | **raw** |
| petNumber | uint32 |

Success **0x09**. Current hunter pet swaps into the vacated stable slot.

### `CMSG_BUY_STABLE_SLOT` (`0x272`)

| Field | Type |
|-------|------|
| npc | uint64 | **raw** |

Price `StableSlotPrices[m_stableSlots+1]`. Success **0x0A**; not enough money **0x01**.

### `CMSG_STABLE_SWAP_PET` (`0x275`)

| Field | Type |
|-------|------|
| npc | uint64 | **raw** |
| petNumber | uint32 |

Swap summoned hunter pet with that stable id. Result **0x09**.

### `CMSG_STABLE_REVIVE_PET` (`0x274`)

**Not implemented** (handler empty).

### `SMSG_STABLE_RESULT` (`0x273`)

| Field | Type |
|-------|------|
| result | uint8 | 0x01 money, 0x06 fail, 0x08 stabled, 0x09 unstabled/swap, 0x0A bought slot |

## Totems

Four slots (`MAX_TOTEM_SLOT = 4`). Summon writes `m_TotemSlot[slot]`. Duration tick; owner dead → unsummon.

### `CMSG_TOTEM_DESTROYED` (`0x413`)

| Field | Type |
|-------|------|
| slot | uint8 | 0–3 |

Ignore if not self-mover or slot ≥ 4. `Totem::UnSummon`.

## Source

- `mangos-tbc/src/game/Entities/PetHandler.cpp`
- `mangos-tbc/src/game/Entities/NPCHandler.cpp` (stable)
- `mangos-tbc/src/game/Entities/Player.cpp` (`PetSpellInitialize`, `SendPetSkillWipeConfirm`, `SendPetTameFailure`)
- `mangos-tbc/src/game/Entities/Pet.cpp` / `Pet.h` / `Totem.cpp`
- `mangos-tbc/src/game/Spells/SpellHandler.cpp` (`HandlePetCancelAuraOpcode`, `HandleTotemDestroyed`)
- `mangos-tbc/src/game/Entities/Unit.cpp` (`SendPetActionFeedback`, `CharmCooldownInitialize`)
