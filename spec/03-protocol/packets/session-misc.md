# Session leftover packets (slice 4)

CMSG traffic the official client sends right after enter-world, plus the empty friends list the server must emit on login. Layouts from `MiscHandler.cpp`, `MovementHandler.cpp`, `SocialMgr.cpp`, `CharacterHandler.cpp`.

All integers little-endian. Empty CMSG bodies have no payload bytes.

## `CMSG_SET_ACTIVE_MOVER` (`0x26A`)

| Field | Type |
|-------|------|
| guid | uint64 | mover the client believes it controls (full GUID, not packed) |

Compare to the current mover. **No reply.** Log a mismatch; do not disconnect.

Slice 4: mover is always self. The client still sends this once after create-self.

Mind Control and Eyes of the Beast (read from the 8606 client; addresses in `Wow.exe`): the client takes a unit as its
mover (`006133a0`) once two things hold, in either order: `SMSG_CLIENT_CONTROL_UPDATE` 1 for that unit (`006161e0`), and
its camera follows it, which it does when `PLAYER_FARSIGHT` changes (`005e9250`). It then sends this packet with the
guid of that unit, and before it `CMSG_MOVE_NOT_ACTIVE_MOVER` when the player was on the move. `PLAYER_FARSIGHT` 0 gives
the player back, with this packet again. `MSG_MOVE_*` has no guid, so the server applies it to the unit named here last;
between the end of the spell and the next packet of this kind it applies it to nobody.

## `CMSG_ZONEUPDATE` (`0x1F4`)

| Field | Type |
|-------|------|
| zone | uint32 | `AreaTable` id the client thinks it is in |

Accept. Store as a delayed zone update (CMaNGOS `SetDelayedZoneUpdate`). Do not bounce a packet. World-state refreshes happen on the tick when the server agrees the zone changed.

## Account data

Eight slots (`WorldSession.h` `AccountDataType`). Type is a uint32 **0–7**.

| Type | Name | Scope |
|------|------|--------|
| 0 | `GLOBAL_CONFIG_CACHE` | account |
| 1 | `PER_CHARACTER_CONFIG_CACHE` | character |
| 2 | `GLOBAL_BINDINGS_CACHE` | account |
| 3 | `PER_CHARACTER_BINDINGS_CACHE` | character |
| 4 | `GLOBAL_MACROS_CACHE` | account |
| 5 | `PER_CHARACTER_MACROS_CACHE` | character |
| 6 | `PER_CHARACTER_LAYOUT_CACHE` | character |
| 7 | `PER_CHARACTER_CHAT_CACHE` | character |

Masks: `GLOBAL_CACHE_MASK = 0x15` (bits 0, 2, 4), `PER_CHARACTER_CACHE_MASK = 0xEA` (bits 1, 3, 5, 6, 7). Login `SMSG_ACCOUNT_DATA_TIMES` already covered in [login-burst.md](login-burst.md).

Persist as a string (CMaNGOS `account_data` / `character_account_data`). Slice 4 may keep them in memory for the session.

### `CMSG_UPDATE_ACCOUNT_DATA` (`0x20B`)

Session status: logged-in **or** recently logged out (client flushes on logout).

| Field | Type |
|-------|------|
| type | uint32 | 0–7; ignore otherwise |
| uncompressedSize | uint32 | decompressed byte count |
| remainder | zlib | deflate of a UTF-8 C-string |

`uncompressedSize == 0` → **erase** that slot (empty string). Size `> 0xFFFF` → drop. Decompress the remainder into `uncompressedSize` bytes, read a null-terminated string, store it. No SMSG required on write.

### `CMSG_REQUEST_ACCOUNT_DATA` (`0x20A`)

| Field | Type |
|-------|------|
| type | uint32 | 0–7 |

Reply `SMSG_UPDATE_ACCOUNT_DATA` (`0x20C`):

| Field | Type |
|-------|------|
| type | uint32 |
| decompressedLength | uint32 | `string.size()` (0 if empty) |
| compressed | zlib | deflate of the stored bytes; omit/empty if length is 0 |

## Cinematic acks

Sent after `SMSG_TRIGGER_CINEMATIC` (first login). Both payloads are **empty**.

| Opcode | Id | Rebuild |
|--------|-----|---------|
| `CMSG_NEXT_CINEMATIC_CAMERA` | `0x0FB` | Start server-side cinematic follow (`StartCinematic`) |
| `CMSG_COMPLETE_CINEMATIC` | `0x0FC` | Stop follow (`StopCinematic`) |

Slice 4: **no-op is OK** if there is no waypoint NPC. Still parse (zero-length) so the session does not stall.

## `CMSG_KEEP_ALIVE` (`0x406`)

Empty payload. `STATUS_NEVER`. Processed in `WorldSocket::OnRead` (log size) — **not** `QueuePacket`, **no SMSG**. `Handle_EarlyProccess` is only reached if the packet is queued by mistake.

## Contact list

### `SMSG_CONTACT_LIST` (`0x067`)

Send on login even when the list is empty (`CharacterHandler` always calls `SendSocialList`). Slice 4 solo: **count = 0**, flags = 0.

| Field | Type |
|-------|------|
| flags | uint32 | OR of lists present: `FRIEND_LIST = 0x1`, `IGNORE_LIST = 0x2`, `MUTE_LIST = 0x4`. Empty list → `0` |
| count | uint32 | number of entries |

Per entry:

| Field | Type |
|-------|------|
| guid | uint64 | `HIGHGUID_PLAYER` + low guid |
| flags | uint32 | `SOCIAL_FLAG_FRIEND = 0x01`, `IGNORED = 0x02`, `MUTED = 0x04` |
| note | string | UTF-8 null-terminated |

If `flags & FRIEND`: extra `uint8 status` (`0` offline, `1` online, `2` AFK, `4` DND). If status ≠ 0: `uint32 area`, `uint32 level`, `uint32 class`.

Ignore/mute rows have no status/area/level/class tail.

Add/remove friend and `SMSG_FRIEND_STATUS`: [friends.md](friends.md). Do not implement add/remove for slice 4.

### `CMSG_CONTACT_LIST` (`0x066`)

| Field | Type |
|-------|------|
| unk | uint32 | client filter; CMaNGOS logs and ignores |

Resend `SMSG_CONTACT_LIST`. Add/remove is slice 9 ([friends.md](friends.md)).

## Action button and tutorial (first session)

The client fires these while the player clicks the bar or dismisses tips.

### `CMSG_SET_ACTION_BUTTON` (`0x128`)

| Field | Type |
|-------|------|
| button | uint8 | 0–131 (`MAX_ACTION_BUTTONS = 132`) |
| packed | uint32 | `action \| (type << 24)` |

`action` = low 24 bits. `type` = high byte: `SPELL = 0x00`, `MACRO = 0x40`, `CMACRO = 0x41`, `ITEM = 0x80`. `packed == 0` clears the slot. Persist like `character_action`. No SMSG; the client already updated its UI.

### `CMSG_TUTORIAL_FLAG` (`0x0FE`)

| Field | Type |
|-------|------|
| bit | uint32 | tutorial bit index |

`tut[bit / 32] |= 1 << (bit % 32)` with eight uint32 words (same layout as `SMSG_TUTORIAL_FLAGS`). If `bit / 32 >= 8`, ignore. No reply.

## Source

- `mangos-tbc/src/game/Entities/MiscHandler.cpp`
- `mangos-tbc/src/game/Server/WorldSocket.cpp` (`CMSG_KEEP_ALIVE`)
- `mangos-tbc/src/game/MotionGenerators/MovementHandler.cpp` (`HandleSetActiveMoverOpcode`)
- `mangos-tbc/src/game/Social/SocialMgr.cpp` (`PlayerSocial::SendSocialList`)
- `mangos-tbc/src/game/Entities/CharacterHandler.cpp` (`HandleTutorialFlagOpcode`)
- `mangos-tbc/src/game/Server/WorldSession.h` (`AccountDataType`)
