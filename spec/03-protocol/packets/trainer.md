# Trainer packets

Class/profession trainer NPC. GUIDs **raw uint64**. Data: `npc_trainer` / `npc_trainer_template`. Domain: [quests-loot-inventory.md](../../05-domain/quests-loot-inventory.md).

All integers little-endian.

## List

### `CMSG_TRAINER_LIST` (`0x1B0`)

| Field | Type |
|-------|------|
| guid | uint64 | **raw** trainer |

Must be `UNIT_NPC_FLAG_TRAINER` and `IsTrainerOf` this player (class/race). Else ignore.

### `SMSG_TRAINER_LIST` (`0x1B1`)

`SendTrainerList`.

| Field | Type |
|-------|------|
| guid | uint64 | **raw** |
| trainerType | uint32 | from trainer spell data |
| count | uint32 | rows actually written |
| spells | count × (see below) |
| greeting | string | `trainer_greeting` or default hello |

Per spell (`SendTrainerSpellHelper`):

| Field | Type |
|-------|------|
| spell | uint32 | trainer spell id |
| state | uint8 | `0` green (can learn), `1` red, `2` gray |
| cost | uint32 | copper after reputation discount |
| talentPointCost | uint32 | **0** on TBC |
| professionFirstRank | uint32 | Places it costs: `1` for the first rank of a primary profession. The client disables Train when `PLAYER_CHARACTER_POINTS2` (1313) is lower, and asks for a confirmation that names the limit of two. The rebuild sends `0` while `UnlimitedProfessions.Enable` is on. The server keeps the field at the places left: at login, and in a VALUES update after learning or unlearning |
| reqLevel | uint8 |
| reqSkill | uint32 |
| reqSkillValue | uint32 |
| reqAbility0 | uint32 | or previous rank in chain |
| reqAbility1 | uint32 |
| reqAbility2 | uint32 |

Server may skip rows that fail class/race/condition; `count` is the written count, not the SQL size. `TRAINER_SPELL_GREEN_DISABLED = 10` is **not** sent (written as green).

## Buy

### `CMSG_TRAINER_BUY_SPELL` (`0x1B2`)

| Field | Type |
|-------|------|
| guid | uint64 | **raw** |
| spellId | uint32 | same `spell` as in the list |

Must be green, enough money. Deduct cost (`ModifyMoney` → `PLAYER_FIELD_COINAGE` VALUES to the buyer). Castable trainer spells are **cast** triggered; else `learnSpell`. Then:

### `SMSG_TRAINER_BUY_SUCCEEDED` (`0x1B3`)

| Field | Type |
|-------|------|
| guid | uint64 | **raw** |
| spellId | uint32 |

Also `SMSG_LEARNED_SPELL` (`0x12B`, uint32 spell id) when `learnSpell` runs in-world. Visuals: trainer `SendPlaySpellVisual` `0xB3`; player `SMSG_PLAY_SPELL_IMPACT` kit `0x016A`.

`SMSG_TRAINER_BUY_FAILED` (`0x1B4`): guid, spellId, uint32 reason — catalog if unused on this path (CMaNGOS success path does not send it when money fails; it returns silently).

## Source

- `mangos-tbc/src/game/Entities/NPCHandler.cpp`
- `mangos-tbc/src/game/Entities/Player.h` (`TrainerSpellState`)
