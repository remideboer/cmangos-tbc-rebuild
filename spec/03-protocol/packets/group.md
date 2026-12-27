# Group packets

Party / raid membership. GUIDs on this path are **raw uint64** except `SMSG_PARTY_MEMBER_STATS` / `SMSG_PARTY_MEMBER_STATS_FULL`, which pack the **player** GUID.

All integers little-endian. Strings UTF-8 null-terminated. Domain: [social-and-economy.md](../../05-domain/social-and-economy.md).

Max party **5**, raid **40**. Group object GUID high: `HIGHGUID_GROUP = 0x1F50`.

## Invite

### `CMSG_GROUP_INVITE` (`0x06E`)

| Field | Type |
|-------|------|
| name | string | target character name |

### `SMSG_GROUP_INVITE` (`0x06F`)

Sent to the **invitee** on success.

| Field | Type |
|-------|------|
| inviterName | string |

The inviter always gets `SMSG_PARTY_COMMAND_RESULT` (`PARTY_OP_INVITE`, name, result). Success is `ERR_PARTY_RESULT_OK = 0` (the invitee still sees `SMSG_GROUP_INVITE`). The group is not written to SQL until the first accept (`Group::Create`).

Ignore / wrong faction / already grouped / full / not leader: command result only, no invite packet.

### `CMSG_GROUP_ACCEPT` (`0x072`)

Empty. Joins `GetGroupInvite()`. If the group was not yet created, `Create` then `AddMember`. Then `SMSG_GROUP_LIST` to all members.

### `CMSG_GROUP_DECLINE` (`0x073`)

Empty.

### `SMSG_GROUP_DECLINE` (`0x074`)

To the leader if online:

| Field | Type |
|-------|------|
| name | string | decliner |

### `SMSG_PARTY_COMMAND_RESULT` (`0x07F`)

| Field | Type |
|-------|------|
| operation | uint32 | `PARTY_OP_INVITE = 0`, `PARTY_OP_LEAVE = 2` |
| name | string | max 48; may be empty |
| result | uint32 | see below |

| result | Name |
|--------|------|
| 0 | `ERR_PARTY_RESULT_OK` |
| 1 | `ERR_BAD_PLAYER_NAME_S` |
| 2 | `ERR_TARGET_NOT_IN_GROUP_S` |
| 3 | `ERR_TARGET_NOT_IN_INSTANCE_S` |
| 4 | `ERR_GROUP_FULL` |
| 5 | `ERR_ALREADY_IN_GROUP_S` |
| 6 | `ERR_NOT_IN_GROUP` |
| 7 | `ERR_NOT_LEADER` |
| 8 | `ERR_PLAYER_WRONG_FACTION` |
| 9 | `ERR_IGNORING_YOU_S` |
| 12 | `ERR_LFG_PENDING` |
| 13 | `ERR_INVITE_RESTRICTED` |

## Roster

### `SMSG_GROUP_LIST` (`0x07D`) — in a group

`Group::SendUpdateTo` (`Group.cpp`). Built **for one member**; that member is omitted from the list.

| Field | Type |
|-------|------|
| isRaid | uint8 | `1` if raid |
| isBattleGroup | uint8 | `1` if BG raid |
| subgroup | uint8 | this player's subgroup id |
| flags | uint8 | `GroupFlagMask` for this player |
| groupGuid | uint64 | **raw** `HIGHGUID_GROUP` |
| memberCountMinusSelf | uint32 | `GetMembersCount() - 1` |
| members | that many rows | everyone **except** the recipient |
| leaderGuid | uint64 | **raw** |
| loot (optional) | | present if `memberCountMinusSelf != 0` |

Per other member:

| Field | Type |
|-------|------|
| name | string |
| guid | uint64 | **raw** player |
| status | uint8 | `GroupMemberStatus` |
| subgroup | uint8 |
| flags | uint8 | `GroupFlagMask` |

If `memberCountMinusSelf != 0`:

| Field | Type |
|-------|------|
| lootMethod | uint8 | `FREE_FOR_ALL=0`, `ROUND_ROBIN=1`, `MASTER_LOOT=2`, `GROUP_LOOT=3`, `NEED_BEFORE_GREED=4` |
| masterLootGuid | uint64 | **raw**; empty guid if not master loot |
| lootThreshold | uint8 | item quality |
| difficulty | uint8 | dungeon difficulty |

`GroupFlagMask`: assistant `0x01`, main assist `0x02`, main tank `0x04`.

`GroupMemberStatus` (uint8 on list; uint16 on party-stats): offline `0`, online `0x01`, pvp `0x02`, dead `0x04`, ghost `0x08`, ffa `0x10`, zone-out `0x20`, AFK `0x40`, DND `0x80`.

### `SMSG_GROUP_LIST` — left / no group

When the player is no longer in any group (`Group.cpp` uninvite/disband):

| Field | Type |
|-------|------|
| zeros | uint64 × 3 | `0, 0, 0` — **not** the live layout |

### `CMSG_GROUP_UNINVITE` (`0x075`)

| Field | Type |
|-------|------|
| name | string |

### `CMSG_GROUP_UNINVITE_GUID` (`0x076`)

| Field | Type |
|-------|------|
| guid | uint64 | **raw** |

Cannot uninvite self. Leader/assistant only. Kick sends empty `SMSG_GROUP_UNINVITE` (`0x077`) to the removed player, then list updates.

### `CMSG_GROUP_SET_LEADER` (`0x078`)

| Field | Type |
|-------|------|
| guid | uint64 | **raw** |

### `SMSG_GROUP_SET_LEADER` (`0x079`)

| Field | Type |
|-------|------|
| name | string | new leader |

### `CMSG_GROUP_DISBAND` (`0x07B`)

Empty. The sender leaves; the others stay together and get a new leader when the leader goes (`Group::RemoveMember`). A 2-player party ends. `SMSG_GROUP_DESTROYED` (`0x07C`, empty) then empty `SMSG_GROUP_LIST`.

`CMSG_GROUP_CANCEL` (`0x070`) exists; CMaNGOS handler is unused for the invite path — decline is `CMSG_GROUP_DECLINE`.

## Party member stats (out of range)

When a member is out of visibility, the server sends HP/power via stats packets instead of `SMSG_UPDATE_OBJECT`.

### `SMSG_PARTY_MEMBER_STATS` (`0x07E`)

**Packed** player GUID, then a `uint32` mask (`GroupUpdateFlags`). Fields follow **only if the bit is set**, in flag-bit order:

| Bit | Name | Wire |
|-----|------|------|
| 0x00000001 | STATUS | uint16 |
| 0x00000002 | CUR_HP | uint16 |
| 0x00000004 | MAX_HP | uint16 |
| 0x00000008 | POWER_TYPE | uint8 |
| 0x00000010 | CUR_POWER | uint16 |
| 0x00000020 | MAX_POWER | uint16 |
| 0x00000040 | LEVEL | uint16 |
| 0x00000080 | ZONE | uint16 |
| 0x00000100 | POSITION | uint16 x, uint16 y |
| 0x00000200 | AURAS | uint64 mask; per set bit: uint16 spellId, uint8 `1` |
| 0x00000400 | PET_GUID | uint64 **raw** (or 0) |
| 0x00000800 | PET_NAME | string (or uint8 `0` if no pet) |
| 0x00001000 | PET_MODEL_ID | uint16 |
| 0x00002000 | PET_CUR_HP | uint16 |
| 0x00004000 | PET_MAX_HP | uint16 |
| 0x00008000 | PET_POWER_TYPE | uint8 |
| 0x00010000 | PET_CUR_POWER | uint16 |
| 0x00020000 | PET_MAX_POWER | uint16 |
| 0x00040000 | PET_AURAS | same as AURAS |

If `POWER_TYPE` is set, CMaNGOS also sets CUR/MAX power. Pet guid is **raw**; the player guid is **packed**.

### `CMSG_REQUEST_PARTY_MEMBER_STATS` (`0x27F`)

| Field | Type |
|-------|------|
| guid | uint64 | **raw** |

### `SMSG_PARTY_MEMBER_STATS_FULL` (`0x2F2`)

Packed player GUID, then a full mask (`0x00040BFF` without pet, `0x7FFFFFFF` with charm) and all corresponding fields. Offline target: packed guid, mask `STATUS` only, `MEMBER_STATUS_OFFLINE`.

## Raid convert / ready check / loot method

### `CMSG_GROUP_RAID_CONVERT` (`0x28E`)

Empty. Leader only; not in BG; member count ≥ `GetMembersMinCount()` (**2** unless the group is a BG raid). `ConvertToRaid` then party result OK.

### `MSG_RAID_READY_CHECK` (`0x322`)

C2S empty = request (leader/assistant): S2C is **raw** requester guid, broadcast. C2S uint8 state = answer: `MSG_RAID_READY_CHECK_CONFIRM` (`0x3AE`) raw guid + uint8. Finish: `MSG_RAID_READY_CHECK_FINISHED` (`0x3C5`) empty.

### `MSG_RAID_TARGET_UPDATE` (`0x321`)

`TARGET_ICON_COUNT = 8`. GUIDs **raw**.

C2S: uint8 `x`. `x == 0xFF` = request list → S2C uint8 `1` then each set icon (uint8 id, guid). Else leader/assistant: uint8 icon id + target guid → S2C uint8 `0`, uint8 id, guid (broadcast).

Loot method: [loot.md](loot.md) `CMSG_LOOT_METHOD`.

## Subgroup / assistant / ping / roll / raid info / opt-out

### `CMSG_GROUP_CHANGE_SUB_GROUP` (`0x27E`)

| Field | Type |
|-------|------|
| name | string |
| groupNr | uint8 | `< MAX_RAID_SUBGROUPS` |

### `CMSG_GROUP_SWAP_SUB_GROUP` (`0x280`)

Two player names (strings).

### `CMSG_GROUP_ASSISTANT_LEADER` (`0x28F`)

| Field | Type |
|-------|------|
| guid | uint64 | **raw** |
| flag | uint8 | nonzero = set assistant |

### `MSG_PARTY_ASSIGNMENT` (`0x38E`)

| Field | Type |
|-------|------|
| role | uint8 | 0 Main Tank, 1 Main Assist |
| apply | uint8 |
| guid | uint64 | **raw** |

### `MSG_MINIMAP_PING` (`0x1D5`)

C2S: x float, y float. S2C: pinger **raw**, x, y.

### `MSG_RANDOM_ROLL` (`0x1FB`)

C2S: min uint32, max uint32 (`max ≤ 10000`). S2C: min, max, roll uint32 × 3, roller **raw**.

### `CMSG_REQUEST_RAID_INFO` (`0x2CD`)

Empty → `SendRaidInfo()`. `SMSG_RAID_INSTANCE_INFO` (`0x2CC`): count uint32; per permanent bind: mapId, resetRemaining, instanceId, index (0-based) uint32 × 4.

### `CMSG_OPT_OUT_OF_LOOT` (`0x408`)

uint32; nonzero logs “activation not implemented” — no further effect in this tree.

## Source

- `mangos-tbc/src/game/Groups/GroupHandler.cpp`
- `mangos-tbc/src/game/Groups/Group.cpp` (`SendUpdateTo`, uninvite/disband empty list)
- `mangos-tbc/src/game/Groups/Group.h` (`GroupUpdateFlags`, `GroupMemberStatus`)
