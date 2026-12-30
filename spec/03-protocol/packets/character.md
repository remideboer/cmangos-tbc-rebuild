# Character packets

Opcodes: enum 0x036–0x03D region and login. Handlers in `CharacterHandler.cpp`. Session status `STATUS_AUTHED` until enter world.

Strings are UTF-8 **null-terminated** (`ByteBuffer` `operator<< string`).

## CMSG_CHAR_ENUM (0x037)

Empty payload.

## SMSG_CHAR_ENUM (0x03B)

| Field | Type |
|-------|------|
| count | uint8 |
| characters | `count` entries |

Per character (`Player::BuildEnumData`):

| Field | Type |
|-------|------|
| guid | uint64 | HighGuid player (0) + low guid |
| name | string |
| race | uint8 |
| class | uint8 |
| gender | uint8 |
| skin, face, hairStyle, hairColor | uint8 × 4 | from `playerBytes` |
| facialHair | uint8 | `playerBytes2 & 0xFF` |
| level | uint8 |
| zone | uint32 |
| map | uint32 |
| x,y,z | float × 3 |
| guildId | uint32 |
| flags | uint32 | [CHARACTER_FLAG_*](../enums.md) hide helm/cloak, ghost, rename, declined |
| firstLogin | uint8 | 1 if `AT_LOGIN_FIRST` |
| petDisplayId | uint32 |
| petLevel | uint32 |
| petFamily | uint32 |
| equipment | 20 slots | bag start + 1 |

Per equipment slot (`INVENTORY_SLOT_BAG_START + 1` iterations):

| displayId | uint32 |
| inventoryType | uint8 |
| enchantAuraId | uint32 |

Empty slot: `0, 0, 0`.

## CMSG_CHAR_CREATE (0x036)

| Field | Type |
|-------|------|
| name | string |
| race | uint8 |
| class | uint8 |
| gender | uint8 |
| skin, face, hairStyle, hairColor, facialHair | uint8 |
| outfitId | uint8 | ignored by CMaNGOS beyond read |

## SMSG_CHAR_CREATE (0x03A)

`uint8` `ResponseCodes` (`CHAR_CREATE_SUCCESS` = 0x2F, `CHAR_CREATE_NAME_IN_USE` = 0x32, `CHAR_CREATE_EXPANSION` = 0x39, …).

## CMSG_CHAR_DELETE (0x038)

`uint64` player guid.

## SMSG_CHAR_DELETE (0x03C)

`uint8` result (`CHAR_DELETE_SUCCESS` = 0x3B, failed 0x3C, guild leader 0x3E, …). Rebuild: failed also when the rows cannot be
deleted (nothing is deleted then) or the character is of another account, where CMaNGOS does not answer.

## CMSG_PLAYER_LOGIN (0x03D)

`uint64` player guid (must belong to this account).

## Login burst (server, order matters)

Normative ordered payloads: [login-burst.md](login-burst.md). Create-self block: [update-object.md](update-object.md). Field recipe: [create-self.md](create-self.md). Immediate leftover CMSG: [session-misc.md](session-misc.md). Queries/time-sync: [queries.md](queries.md). Logout: [logout.md](logout.md).

## SMSG_CHARACTER_LOGIN_FAILED

`uint8` `CharLoginFailReasons`: duplicate 0x02, no such character 0x05, failed 0x08. Rebuild: 0x08 when a part of the
character cannot be read, because the next save would wipe that part (D-94).
