# Instance packets

Dungeon / raid enter, far teleport, binds, reset, difficulty. Domain: [instances-and-pvp.md](../../05-domain/instances-and-pvp.md).

**No player GUID** on this path. `CMSG_AREATRIGGER` is a `uint32` trigger id. Far-teleport packets carry map id + coordinates only. Battlemaster GUIDs are [battleground.md](battleground.md).

All integers little-endian. Strings UTF-8 null-terminated.

RFC (Ragefire Chasm) is map **389**. Two grouped players share one instance id via `group_instance` / `GetBoundInstanceSaveForSelfOrGroup`.

```mermaid
flowchart TB
  at[CMSG_AREATRIGGER]
  pending[SMSG_TRANSFER_PENDING]
  newWorld[SMSG_NEW_WORLD]
  ack[MSG_MOVE_WORLDPORT_ACK]
  add[DungeonMap.Add bind]
  abort[SMSG_TRANSFER_ABORTED]
  at --> pending
  pending --> newWorld
  newWorld --> ack
  ack --> add
  ack --> abort
```

## Area trigger

### `CMSG_AREATRIGGER` (`0x0B4`)

| Field | Type |
|-------|------|
| triggerId | uint32 | `AreaTrigger.dbc` id |

Handler: `WorldSession::HandleAreaTriggerOpcode`. Taxi flying: ignore. Unknown DBC id: ignore. Player must be inside the trigger volume plus **5 yd** (`IsPointInAreaTriggerZone`).

May consume the packet **without** a map change:

- ScriptDev `OnAreaTrigger`
- Quest explore (`areatrigger_involvedrelation`)
- Tavern rest (`areatrigger_tavern` → `REST_TYPE_IN_TAVERN`)
- Battleground / OutdoorPvP script

Teleport row: world `areatrigger_teleport` (`ObjectMgr::GetAreaTrigger`). Content lives in tbc-db; the `mangos.sql` dump of that table is empty. Failed `condition_id`: `SMSG_AREA_TRIGGER_MESSAGE` with `status_failed_text`. Success: `TeleportTo` with `TELE_TO_NOT_LEAVE_TRANSPORT` and the trigger pointer (lock checks run inside `TeleportTo`).

### `SMSG_AREA_TRIGGER_MESSAGE` (`0x2B8`)

| Field | Type |
|-------|------|
| length | uint32 | `strlen + 1` |
| text | string | |

Used for level/item/quest lock text. Some locks use `SMSG_TRANSFER_ABORTED` instead (`SendTransferAbortedByLockStatus`).

## Far teleport

Same-map teleports use `MSG_MOVE_TELEPORT_ACK` ([movement.md](movement.md)). **Map change** (dungeon portal, BG invite, `.go`, hearth to another map):

### `SMSG_TRANSFER_PENDING` (`0x03F`)

Sent first (load screen). Not sent during logout teleport.

| Field | Type |
|-------|------|
| mapId | uint32 | destination |
| transportEntry | uint32 | **only if** the player stays on a transport |
| oldMapId | uint32 | **only if** transport |

### `SMSG_NEW_WORLD` (`0x03E`)

| Field | Type |
|-------|------|
| mapId | uint32 | |
| x, y, z, o | float × 4 | world coords, or **transport-relative** if on a transport |

Then `SendSavedInstances` (ownership / last-instance packets below). Session goes `STATUS_TRANSFER`. Client answers:

### `MSG_MOVE_WORLDPORT_ACK` (`0x0DC`)

Empty. Unexpected ack (not `IsBeingTeleportedFar`): ignore.

`HandleMoveWorldportAckOpcode`: validate coords → `MapManager::CreateMap` (dungeon: `CreateInstance`) → `SendInitialPacketsBeforeAddToMap` → `Map::Add` (dungeon bind in `DungeonMap::Add`) → `SendInitialPacketsAfterAddToMap`. Fail: teleport back to the old location, else homebind. Invalid coords: homebind immediately.

BG maps look up the existing `BattleGroundMap` by `GetBattleGroundId()`; missing map → return home.

### `SMSG_TRANSFER_ABORTED` (`0x040`)

Sent instead of (or after failing) the far-teleport pair. `WorldSession::SendTransferAborted`.

| Field | Type |
|-------|------|
| mapId | uint32 | |
| reason | uint8 | `TransferAbortReason` |
| arg | uint8 | **only** `INSUF_EXPAN_LVL` (expansion id) or `DIFFICULTY` (`GetDifficulty()`) |

| reason | Name | Meaning |
|--------|------|---------|
| 0x00 | `NONE` | unused on wire |
| 0x01 | `MAX_PLAYERS` | instance full |
| 0x02 | `NOT_FOUND` | |
| 0x03 | `TOO_MANY_INSTANCES` | account hourly cap (`PLAYER_NEW_INSTANCE_LIMIT_PER_HOUR = 5`) |
| 0x05 | `ZONE_IN_COMBAT` | encounter in progress |
| 0x06 | `INSUF_EXPAN_LVL` | need TBC client (`arg` = expansion) |
| 0x07 | `DIFFICULTY` | missing heroic key / quest / mode (`arg` = difficulty) |

There is no `0x04`. Lock text for level / item / some quests uses `SMSG_AREA_TRIGGER_MESSAGE` instead of abort.

## Bind and reset

Permanent binds (`character_instance.permanent = 1`) are raid/heroic lockouts. Normal 5-man RFC binds are usually **not** permanent (`DungeonMap::Add` solo/group `perm=false`). Permanent bind while the group already has a perm save: `SMSG_INSTANCE_SAVE_CREATED` then `BindToInstance(..., true)`.

### `SMSG_INSTANCE_SAVE_CREATED` (`0x2CB`)

| Field | Type |
|-------|------|
| unk | uint32 | CMaNGOS writes `0` |

### `SMSG_UPDATE_INSTANCE_OWNERSHIP` (`0x32B`)

Sent on every successful far teleport (`SendSavedInstances`).

| Field | Type |
|-------|------|
| hasSaves | uint32 | `1` if any **permanent** bind exists |

If `hasSaves` is 0, stop. Else one `SMSG_UPDATE_LAST_INSTANCE` per permanent bind:

### `SMSG_UPDATE_LAST_INSTANCE` (`0x320`)

| Field | Type |
|-------|------|
| mapId | uint32 | |

### `SMSG_RAID_INSTANCE_INFO` (`0x2CC`)

Raid lock UI (`Player::SendRaidInfo`). Only **permanent** binds.

| Field | Type |
|-------|------|
| count | uint32 | |
| rows | count × (uint32 mapId, uint32 resetSecs remaining, uint32 instanceId, uint32 index) | index is 0-based row number |

### `CMSG_RESET_INSTANCES` (`0x31D`)

Empty. Group: leader only → `Group::ResetInstances(INSTANCE_RESET_ALL)`. Solo: `Player::ResetInstances`. Does **not** reset raids or heroic. Players still inside: `SMSG_RESET_FAILED_NOTIFY` to them; leader gets `SMSG_INSTANCE_RESET_FAILED`.

### `SMSG_INSTANCE_RESET` (`0x31E`)

| Field | Type |
|-------|------|
| mapId | uint32 | |

Success for each resettable map.

### `SMSG_INSTANCE_RESET_FAILED` (`0x31F`)

| Field | Type |
|-------|------|
| reason | uint32 | `0` player inside, `1` offline member, `2` member being teleported in |
| mapId | uint32 | |

### `SMSG_RESET_FAILED_NOTIFY` (`0x396`)

| Field | Type |
|-------|------|
| mapId | uint32 | |

To players **inside** the instance when someone tries `INSTANCE_RESET_ALL`.

## Difficulty

Login S2C (12 bytes, `unk = 1`, `inGroup = 0`): [login-burst.md](login-burst.md) step 1. `SMSG_INSTANCE_DIFFICULTY` after create-self: same file step 10d.

### `MSG_SET_DUNGEON_DIFFICULTY` (`0x329`) — C2S

| Field | Type |
|-------|------|
| mode | uint32 | `0` normal, `1` heroic (`MAX_DIFFICULTY = 2`) |

Same mode: ignore. Invalid mode: ignore. Currently on a dungeon map: ignore. Heroic (`mode > 0`) requires level `LEVELREQUIREMENT_HEROIC = 70` in CMaNGOS, no level in the rebuild (FR-INS-003). Group: **leader** only; `ResetInstances(INSTANCE_RESET_CHANGE_DIFFICULTY)` then `Group::SetDifficulty`. Solo: reset then `Player::SetDifficulty`.

At load, `characters.dungeon_difficulty` is the choice of the player; a value of 2 or more is normal. CMaNGOS also makes it normal below level 70 (`Player::LoadFromDB`), the rebuild does not (FR-INS-003). `Group::Create` takes the difficulty of the leader; `Group::AddMember` gives it to who joins, with this packet and `inGroup = 1` when it differs.

S2C of this opcode after a change: `Player::SendDungeonDifficulty(IsInGroup)` — same 12-byte layout as login (`unk` still `1`).

## Catalog (not slice 10 milestone)

Raid lock calendar extras, LFG (`LFG/` — listing, not LFD), instance warning chat (`RAID_INSTANCE_WARNING_*`), corpse-in-instance revive portal: [opcodes.yaml](../opcodes.yaml). Arena / outdoor PvP: [battleground.md](battleground.md) catalog.

## Source

- `mangos-tbc/src/game/Entities/MiscHandler.cpp` (`HandleAreaTriggerOpcode`, `HandleResetInstancesOpcode`, `HandleSetDungeonDifficultyOpcode`)
- `mangos-tbc/src/game/Entities/Player.cpp` (`TeleportTo`, `SendSavedInstances`, `SendRaidInfo`, `SendTransferAbortedByLockStatus`, `GetAreaTriggerLockStatus`)
- `mangos-tbc/src/game/MotionGenerators/MovementHandler.cpp` (`HandleMoveWorldportAckOpcode`)
- `mangos-tbc/src/game/Maps/MapManager.cpp` (`CreateInstance`)
- `mangos-tbc/src/game/Maps/Map.cpp` (`DungeonMap::Add` / `Reset`)
- `mangos-tbc/src/game/Server/WorldSession.cpp` (`SendTransferAborted`, `SendAreaTriggerMessage`)
