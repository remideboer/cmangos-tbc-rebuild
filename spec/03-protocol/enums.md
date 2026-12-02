# Enums (build 8606)

Values from `SharedDefines.h` and `Player.cpp`. Used by character create/enum, chat, and login-fail packets.

## Gender

| Value | Name |
|-------|------|
| 0 | male |
| 1 | female |
| 2 | none |

## Races (`ChrRaces.dbc` id)

Playable TBC: 1–8, 10–11. `MAX_RACES = 12`.

| Value | Name | Team |
|-------|------|------|
| 1 | Human | Alliance |
| 2 | Orc | Horde |
| 3 | Dwarf | Alliance |
| 4 | Night Elf | Alliance |
| 5 | Undead | Horde |
| 6 | Tauren | Horde |
| 7 | Gnome | Alliance |
| 8 | Troll | Horde |
| 10 | Blood Elf | Horde |
| 11 | Draenei | Alliance |

Blood Elf / Draenei require expansion byte `1` on `SMSG_AUTH_RESPONSE`.

## Classes (`ChrClasses.dbc` id)

`MAX_CLASSES = 12`. Id 6 (death knight) is not in TBC DBC.

| Value | Name |
|-------|------|
| 1 | Warrior |
| 2 | Paladin |
| 3 | Hunter |
| 4 | Rogue |
| 5 | Priest |
| 6 | Classless (custom — unused Death Knight slot; requires lab `ChrClasses.dbc` overlay) |
| 7 | Shaman |
| 8 | Mage |
| 9 | Warlock |
| 11 | Druid |

Race/class combinations: `playercreateinfo` rows, not a bitmask on the wire.

## Teams

| Value | Name |
|-------|------|
| 0 | none / both-allowed (server checks) |
| 67 | Horde |
| 469 | Alliance |

Faction template ids 67/469 match `ChrRaces` team. Chat/faction gates use these, not 0/1.

## Languages (`CMSG_MESSAGECHAT` lang)

| Value | Name |
|-------|------|
| 0 | Universal |
| 1 | Orcish |
| 2 | Darnassian |
| 3 | Taurahe |
| 6 | Dwarvish |
| 7 | Common |
| 10 | Thalassian |
| 13 | Gnomish |
| 14 | Troll |
| 33 | Gutterspeak |
| 35 | Draenei |
| 0xFFFFFFFF | Addon |

Player must have the language skill (or comprehend-language aura) except universal/addon.

## ChatMsg (slice 4)

`CMSG_MESSAGECHAT` type is **uint32**. `SMSG_MESSAGECHAT` type is **uint8**. `CHAT_MSG_SAY` is **1**, not 0 (`CHAT_MSG_SYSTEM = 0`).

| Value | Name |
|-------|------|
| 0x00 | `CHAT_MSG_SYSTEM` |
| 0x01 | `CHAT_MSG_SAY` |
| 0x02 | `CHAT_MSG_PARTY` |
| 0x03 | `CHAT_MSG_RAID` |
| 0x04 | `CHAT_MSG_GUILD` |
| 0x05 | `CHAT_MSG_OFFICER` |
| 0x06 | `CHAT_MSG_YELL` |
| 0x07 | `CHAT_MSG_WHISPER` |
| 0x09 | `CHAT_MSG_WHISPER_INFORM` |
| 0x0A | `CHAT_MSG_EMOTE` |
| 0x11 | `CHAT_MSG_CHANNEL` |
| 0x17 | `CHAT_MSG_AFK` |
| 0x18 | `CHAT_MSG_DND` |
| 0x27 | `CHAT_MSG_RAID_LEADER` |
| 0x28 | `CHAT_MSG_RAID_WARNING` |

Full 0x00–0x2E list: `enum ChatMsg` in `SharedDefines.h`. `MAX_CHAT_MSG_TYPE = 0x2F`.

Chat tags on `SMSG_MESSAGECHAT` (`uint8`): `NONE 0`, `AFK 0x01`, `DND 0x02`, `GM 0x04`. GM + non-addon language uses `SMSG_GM_MESSAGECHAT` instead.

## `CHARACTER_FLAG_*` (`SMSG_CHAR_ENUM` flags)

| Bit | Name | When set |
|-----|------|----------|
| 0x00000400 | `HIDE_HELM` | |
| 0x00000800 | `HIDE_CLOAK` | |
| 0x00002000 | `GHOST` | dead |
| 0x00004000 | `RENAME` | at-login rename |
| 0x02000000 | `DECLINED` | declined names recorded |

Other bits exist as `UNK*` in CMaNGOS; leave 0.

## Char create / delete (`ResponseCodes` subset)

`SMSG_CHAR_CREATE` / `SMSG_CHAR_DELETE` payload is `uint8`.

| Value | Name |
|-------|------|
| 0x2E | `CHAR_CREATE_IN_PROGRESS` |
| 0x2F | `CHAR_CREATE_SUCCESS` |
| 0x30 | `CHAR_CREATE_ERROR` |
| 0x31 | `CHAR_CREATE_FAILED` |
| 0x32 | `CHAR_CREATE_NAME_IN_USE` |
| 0x33 | `CHAR_CREATE_DISABLED` |
| 0x34 | `CHAR_CREATE_PVP_TEAMS_VIOLATION` |
| 0x35 | `CHAR_CREATE_SERVER_LIMIT` |
| 0x36 | `CHAR_CREATE_ACCOUNT_LIMIT` |
| 0x37 | `CHAR_CREATE_SERVER_QUEUE` |
| 0x38 | `CHAR_CREATE_ONLY_EXISTING` |
| 0x39 | `CHAR_CREATE_EXPANSION` |
| 0x3A | `CHAR_DELETE_IN_PROGRESS` |
| 0x3B | `CHAR_DELETE_SUCCESS` |
| 0x3C | `CHAR_DELETE_FAILED` |
| 0x3D | `CHAR_DELETE_FAILED_LOCKED_FOR_TRANSFER` |
| 0x3E | `CHAR_DELETE_FAILED_GUILD_LEADER` |
| 0x3F | `CHAR_DELETE_FAILED_ARENA_CAPTAIN` |

Name-validation codes `CHAR_NAME_*` start at `0x4A` (`CHAR_NAME_SUCCESS`).

Auth result codes (`AUTH_OK = 0x0C`, …): [session-handshake.md](session-handshake.md). Login-fail: [packets/login-burst.md](packets/login-burst.md).

## Source

- `mangos-tbc/src/game/Globals/SharedDefines.h`
- `mangos-tbc/src/game/Entities/Player.cpp` (`CHARACTER_FLAG_*`)
- `mangos-tbc/src/game/Chat/Chat.h` (`ChatTagFlags`)
