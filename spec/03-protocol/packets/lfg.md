# TBC Looking For Group packets

Meeting-stone LFG / LFM (not WotLK LFD). Queue work runs on the LFG thread (`sWorld.GetLFGQueue().GetMessager()`). GUIDs in the **list** response are **packed**; C2S query fields are integers. Domain: [instances-and-pvp.md](../../05-domain/instances-and-pvp.md).

`MAX_LOOKING_FOR_GROUP_SLOT = 3`. Dungeon ids come from `LFGDungeons.dbc` (`entry`). Packed slot word: `entry | (type << 24)` (`type` in the high byte).

`/join LookingForGroup` is the **chat channel** (`CHANNEL_DBC_FLAG_LFG`). Join is refused unless the player is already looking (`CHAT_NOT_IN_LFG_NOTICE`). The **list UI** is `MSG_LOOKING_FOR_GROUP` below.

If LFG is disabled at login: empty `SMSG_LFG_DISABLED` (`0x398`) — [login-burst.md](login-burst.md).

## Set / clear looking

### `CMSG_SET_LOOKING_FOR_GROUP` (`0x200`)

| Field | Type |
|-------|------|
| slot | uint32 | `0`–`2` |
| data | uint32 | `entry \| (type << 24)` |

Starts `StartLookingForGroup` unless already queued (then only `SetLfgSlot`). Group members (non-leader, not a battle group, not full) attach as `members`. Then `SMSG_LFG_UPDATE` / `SMSG_LFG_UPDATE_LFG`.

### `CMSG_SET_LOOKING_FOR_MORE` (`0x365`)

| Field | Type |
|-------|------|
| data | uint32 | same packed word |

`StartLookingForMore`. Raid or non-leader or full group: `SMSG_MEETINGSTONE_JOINFAILED` with a fail code instead.

### `CMSG_CLEAR_LOOKING_FOR_GROUP` (`0x363`)

Empty. `StopLookingForGroup` (leader guid if grouped).

### `CMSG_CLEAR_LOOKING_FOR_MORE` (`0x364`)

Empty. `StopLookingForMore`.

### `CMSG_SET_LFG_COMMENT` (`0x366`)

| Field | Type |
|-------|------|
| comment | string | |

### Autojoin / autofill

`CMSG_LFG_SET_AUTOJOIN` (`0x35C`) / `CMSG_LFG_CLEAR_AUTOJOIN` (`0x35D`): empty. Set autojoin then `SMSG_MEETINGSTONE_JOINFAILED` uint8 `MEETINGSTONE_FAIL_NONE=0`.

`CMSG_LFM_SET_AUTOFILL` (`0x35E`) / `CMSG_LFM_CLEAR_AUTOFILL` (`0x35F`): empty. Autofill fails if raid (`MEETINGSTONE_FAIL_RAID_GROUP`), not leader (`MEETINGSTONE_FAIL_PARTYLEADER`), or group already full (`MEETINGSTONE_FAIL_FULL_GROUP`).

### `SMSG_MEETINGSTONE_JOINFAILED` (`0x2BB`)

| Field | Type |
|-------|------|
| result | uint8 | `MEETINGSTONE_FAIL_NONE=0` |

## Updates

### `SMSG_LFG_UPDATE` (`0x36C`)

| Field | Type |
|-------|------|
| queued | uint8 | |
| lfg | uint8 | |
| lfm | uint8 | |
| more | uint32 | **only if** lfm: packed `entry \| (type << 24)` |

### `SMSG_LFG_UPDATE_LFG` (`0x36E`)

Three uint32 packed slot words (`MAX_LOOKING_FOR_GROUP_SLOT`).

### `SMSG_LFG_UPDATE_LFM` (`0x36D`)

uint8 lfm; if set, uint32 packed more-word.

## List (the LFG browser)

### `MSG_LOOKING_FOR_GROUP` (`0x1FF`)

C2S:

| Field | Type |
|-------|------|
| type | uint32 | `LfgType` |
| entry | uint32 | `LFGDungeons.dbc` |
| unk | uint32 | |

S2C (`SendLFGListQueryResponse`). Same faction only. Client UI cap **50** displayed rows (`found` may be larger).

| Field | Type |
|-------|------|
| type | uint32 | echo |
| entry | uint32 | echo |
| displayed | uint32 | rows that follow |
| found | uint32 | total matching leaders |
| rows | displayed × (see below) | |

Per row:

| Field | Type |
|-------|------|
| guid | packed | leader |
| level | uint32 | |
| zoneId | uint32 | |
| isLFM | uint8 | `0` LFG, `1` LFM |
| slots | 3 × uint32 | LFG: three packed words. LFM: one more-word then two `0x1000000` |
| comment | string | |
| otherCount | uint32 | |
| others | otherCount × (packed guid, uint32 level) | |

Match posts to the LFG queue thread. **Auto-match** (`TryJoin`): a player with autojoin walks queued LFM groups that have autofill and a matching dungeon slot (`isLFG`); `AddMember` on success.

### Pending match

| Opcode | Hex | Payload |
|--------|-----|---------|
| `CMSG_ACCEPT_LFG_MATCH` | `0x360` | empty → `HandlePendingJoin` |
| `CMSG_DECLINE_LFG_MATCH` | `0x361` | empty (same call as accept in this tree) |
| `CMSG_CANCEL_PENDING_LFG` | `0x362` | empty stub |
| `SMSG_LFG_PENDING_INVITE` | `0x370` | uint32 entry |
| `SMSG_LFG_PENDING_MATCH` | `0x371` | uint32 entry |
| `SMSG_LFG_PENDING_MATCH_DONE` | `0x372` | builder unused |

This completes FR-INS-002 (list + pending join; still not WotLK LFD teleport).

## Source

- `mangos-tbc/src/game/LFG/LFGHandler.cpp`
- `mangos-tbc/src/game/LFG/LFGQueue.cpp` (`SendLFGListQueryResponse`, `SendLFGUpdate*`)
- `mangos-tbc/src/game/LFG/LFGDefines.h`
- `mangos-tbc/src/game/Chat/Channel.h` (`CHANNEL_DBC_FLAG_LFG`, `CHAT_NOT_IN_LFG_NOTICE`)
