# Tickets, RAF, queries, binder, character leftover

Player-facing GM tickets, Refer-a-Friend, page/item text, mail-next-time, binder, tabard, rename, factions, tutorials. GUIDs **raw** unless noted.

## GM tickets

`SMSG` results are a single uint32 unless noted.

| CMSG | Hex | Payload | Reply |
|------|-----|---------|-------|
| `CMSG_GMTICKET_SYSTEMSTATUS` | `0x21A` | empty | `SMSG_GMTICKET_SYSTEMSTATUS` (`0x21B`) 0/1 |
| `CMSG_GMTICKET_GETTICKET` | `0x211` | empty | no ticket: uint32 `0x0A`; else below |
| `CMSG_GMTICKET_CREATE` | `0x205` | map uint32, xyz float, message string, needResponse uint32 skip, chatLineCount, chatSizeInflated, deflated remainder skipped | CREATE_* |
| `CMSG_GMTICKET_UPDATETEXT` | `0x207` | text string | UPDATE_* |
| `CMSG_GMTICKET_DELETETICKET` | `0x217` | empty | deleted=9 / not exist=0 |

`SMSG_GMTICKET_GETTICKET` (`0x212`) with text: status `HASTEXT=0x06`, text, category uint8, daysAge/daysOldest/daysOldestUpdate float, escalation uint8, seen uint8.

## RAF

| Opcode | Hex | Fields |
|--------|-----|--------|
| `CMSG_GRANT_LEVEL` | `0x40C` | target **packed** |
| `SMSG_PROPOSE_LEVEL_GRANT` | `0x41E` | granter **packed** |
| `CMSG_ACCEPT_LEVEL_GRANT` | `0x41F` | granter **packed** |
| `CMSG_REFER_A_FRIEND` | `0x40D` | empty handler |
| `SMSG_REFER_A_FRIEND_FAILURE` | `0x420` | uint32 error; if `0x09` + name string |

## Queries

### `CMSG_PAGE_TEXT_QUERY` (`0x05A`)

pageID uint32. `SMSG_PAGE_TEXT_QUERY_RESPONSE` (`0x05B`): pageID, text, nextPage (0 end). Missing: `"Item page missing."`
One question gets an answer for that page and for every page after it (CMaNGOS `HandlePageTextQueryOpcode`).

### `CMSG_ITEM_NAME_QUERY` (`0x2C4`)

itemId uint32, guid uint64 **skipped**. `SMSG_ITEM_NAME_QUERY_RESPONSE` (`0x2C5`): itemId, name, inventoryType uint32.

### `CMSG_ITEM_TEXT_QUERY` (`0x243`)

itemTextId, mailId, unk uint32. `SMSG_ITEM_TEXT_QUERY_RESPONSE` (`0x244`): itemTextId, text.

### `MSG_QUERY_NEXT_MAIL_TIME` (`0x284`)

C2S empty. Unread: uint32 0, count, ≤3 × (sender guid **raw**, senderId, messageType, stationery, float delay 0). None: float **−86400**, uint32 0.

## Binder / tabard

`SMSG_BINDER_CONFIRM` (`0x2EB`): npc guid. `CMSG_BINDER_ACTIVATE` (`0x1B5`): npc guid → cast **3286**, `SMSG_TRAINER_BUY_SUCCEEDED` guid + 3286.

`MSG_TABARDVENDOR_ACTIVATE` (`0x1F2`): designer guid both ways.

## Character leftover

`CMSG_CHAR_RENAME` (`0x2C7`): guid, newname. Needs `AT_LOGIN_RENAME`. `SMSG_CHAR_RENAME` (`0x2C8`): fail = uint8 only; ok = 0, guid, newname.

`CMSG_SET_PLAYER_DECLINED_NAMES` (`0x418`): guid, name, 5 case strings. Result `SMSG_SET_PLAYER_DECLINED_NAMES_RESULT` (`0x419`): uint32 0/1, guid. Cyrillic only.

Helm `CMSG_SHOWING_HELM` (`0x2B9`) / cloak (`0x2BA`): empty; toggle `PLAYER_FLAGS_HIDE_HELM` `0x400` / `HIDE_CLOAK` `0x800`.

`CMSG_SET_FACTION_ATWAR` (`0x125`): repListID uint32, flag uint8. `CMSG_SET_FACTION_INACTIVE` (`0x317`): repListID, inactive uint8. `CMSG_SET_WATCHED_FACTION` (`0x318`): int32 repId → `PLAYER_FIELD_WATCHED_FACTION_INDEX`. `SMSG_SET_FACTION_ATWAR` (`0x313`) never built.

Tutorial clear `0x0FF` / reset `0x100`: empty; 8 × uint32 `0xFFFFFFFF` / `0`.

`CMSG_MEETINGSTONE_INFO` (`0x296`): empty handler.

## Mirror timers

`Player::SendMirrorTimerStart` / `SendMirrorTimerStop`, to the player only. The client counts by itself between two packets.

`SMSG_START_MIRROR_TIMER` (`0x1D9`):

| Field | Type | Notes |
|-------|------|-------|
| type | uint32 | 0 fatigue, 1 breath, 2 Feign Death. Lava has a timer on the server only |
| remaining | uint32 | ms |
| duration | uint32 | ms of the full bar: 60 000 for fatigue and breath |
| scale | int32 | −1 runs out, 10 fills ten times as fast |
| paused | uint8 | |
| spell | uint32 | the Feign Death, else 0 |

`SMSG_STOP_MIRROR_TIMER` (`0x1DB`): `uint32` type.

`SMSG_PAUSE_MIRROR_TIMER` (`0x1DA`) is not sent: the interface of the client mixes up its arguments (note in `Player.cpp`), so CMaNGOS sends a full start instead.

An empty bar bites at once and then every 2 seconds. Leaving the water ends the bar; a head above water fills it.

The layout is that of the CMaNGOS sender. The reader of the client (`004a3010`) was not decompiled for it.

## Source

`GMTicketHandler.cpp`, `RafHandler.cpp`, `QueryHandler.cpp`, `ItemHandler.cpp`, `MailHandler.cpp`, `NPCHandler.cpp`, `CharacterHandler.cpp`, `MiscHandler.cpp`
