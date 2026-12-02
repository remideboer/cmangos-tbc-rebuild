# Friends / ignore packets

Add, remove, and status. GUIDs are **raw uint64** (`HIGHGUID_PLAYER`).

Login-burst empty/full list: [session-misc.md](session-misc.md) `SMSG_CONTACT_LIST` / `CMSG_CONTACT_LIST`. Do not duplicate that layout here. Persist `character_social`. Limit 50 friends / 25 ignore (`SOCIALMGR_FRIEND_LIMIT` / ignore limit).

## `CMSG_ADD_FRIEND` (`0x069`)

| Field | Type |
|-------|------|
| name | string | |
| note | string | max 200; longer → ignore |

Async lookup `characters` by name. Result via `SMSG_FRIEND_STATUS`. Cross-faction blocked unless `AllowTwoSide.AddFriend` or moderator+.

## `CMSG_DEL_FRIEND` (`0x06A`)

| Field | Type |
|-------|------|
| guid | uint64 | **raw** |

Then `FRIEND_REMOVED`.

## `CMSG_SET_CONTACT_NOTES` (`0x06B`)

| Field | Type |
|-------|------|
| guid | uint64 | **raw** |
| note | string | |

No SMSG. Updates `character_social.note`.

## `CMSG_ADD_IGNORE` (`0x06C`)

| Field | Type |
|-------|------|
| name | string | |

## `CMSG_DEL_IGNORE` (`0x06D`)

| Field | Type |
|-------|------|
| guid | uint64 | **raw** |

## `SMSG_FRIEND_STATUS` (`0x068`)

Always:

| Field | Type |
|-------|------|
| result | uint8 | `FriendsResult` |
| guid | uint64 | **raw** |

Then extras:

| result | Extra |
|--------|--------|
| `FRIEND_ADDED_OFFLINE` (0x07), `FRIEND_ADDED_ONLINE` (0x06) | `note` string |
| `FRIEND_ADDED_ONLINE` (0x06), `FRIEND_ONLINE` (0x02) | uint8 status, uint32 area, uint32 level, uint32 class |

`FRIEND_ADDED_ONLINE` therefore has **note then** status/area/level/class.

| result | Name |
|--------|------|
| 0x00 | `FRIEND_DB_ERROR` |
| 0x01 | `FRIEND_LIST_FULL` |
| 0x02 | `FRIEND_ONLINE` |
| 0x03 | `FRIEND_OFFLINE` |
| 0x04 | `FRIEND_NOT_FOUND` |
| 0x05 | `FRIEND_REMOVED` |
| 0x06 | `FRIEND_ADDED_ONLINE` |
| 0x07 | `FRIEND_ADDED_OFFLINE` |
| 0x08 | `FRIEND_ALREADY` |
| 0x09 | `FRIEND_SELF` |
| 0x0A | `FRIEND_ENEMY` |
| 0x0B | `FRIEND_IGNORE_FULL` |
| 0x0C | `FRIEND_IGNORE_SELF` |
| 0x0D | `FRIEND_IGNORE_NOT_FOUND` |
| 0x0E | `FRIEND_IGNORE_ALREADY` |
| 0x0F | `FRIEND_IGNORE_ADDED` |
| 0x10 | `FRIEND_IGNORE_REMOVED` |

Mute variants 0x12–0x18 exist in the enum; TBC 8606 friend UI uses ignore, not mute.

Status byte on online extras: `0` offline, `1` online, `2` AFK, `4` DND (same as contact-list).

## Source

- `mangos-tbc/src/game/Entities/MiscHandler.cpp`
- `mangos-tbc/src/game/Social/SocialMgr.cpp` (`SendFriendStatus`)
- `mangos-tbc/src/game/Social/SocialMgr.h` (`FriendsResult`)
