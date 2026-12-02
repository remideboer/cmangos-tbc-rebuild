# Battleground packets

Queue, join, leave. Slice 10 milestone: **Warsong Gulch** (`BATTLEGROUND_WS = 2`, map **489**). Slice 16: arena join + WSG flag objectives. Domain: [instances-and-pvp.md](../../05-domain/instances-and-pvp.md). Far teleport onto the BG map: [instance.md](instance.md).

Creature / battlemaster GUIDs are **raw uint64**. `CMSG_LEAVE_BATTLEFIELD` is a packed-looking `uint64` whose bits encode BG type (not a creature GUID).

All integers little-endian. Max **3** queues (`PLAYER_MAX_BATTLEGROUND_QUEUES`). Invite window `INVITE_ACCEPT_WAIT_TIME = 80000` ms.

Queue matching runs on the BG queue thread ([threads-and-lifecycle.md](../../01-architecture/threads-and-lifecycle.md)); handlers post work via `sWorld.GetBGQueue().GetMessager()`.

```mermaid
flowchart TB
  hello[CMSG_BATTLEMASTER_HELLO]
  list[SMSG_BATTLEFIELD_LIST]
  join[CMSG_BATTLEMASTER_JOIN]
  queued[SMSG_BATTLEFIELD_STATUS WAIT_QUEUE]
  invite[SMSG_BATTLEFIELD_STATUS WAIT_JOIN]
  port[CMSG_BATTLEFIELD_PORT action 1]
  tp[SMSG_NEW_WORLD map 489]
  hello --> list
  list --> join
  join --> queued
  queued --> invite
  invite --> port
  port --> tp
```

## Hello / list

### `CMSG_BATTLEMASTER_HELLO` (`0x2D7`)

| Field | Type |
|-------|------|
| guid | uint64 | **raw** battlemaster creature |

Must be a battlemaster NPC. Below-level for that BG: notification, no list. Else `SendBattleGroundList`.

### `SMSG_BATTLEFIELD_LIST` (`0x23D`)

`BattleGroundQueue::BuildBattleGroundListPacket`.

| Field | Type |
|-------|------|
| guid | uint64 | **raw** battlemaster |
| bgTypeId | uint32 | `BattleGroundTypeId` / `BattlemasterList.dbc` |
| unk | uint8 | `0` for BGs; `5` if `BATTLEGROUND_AA = 6` (arena) |
| instanceCount | uint32 | **BG only** (arena writes `0` after unk and stops) |
| instanceIds | uint32 × instanceCount | client-visible ids for this bracket; **not** the server instance id |

Client instance id `0` in join means first available. Arenas do not use client instance ids.

## Join queue

### `CMSG_BATTLEMASTER_JOIN` (`0x2EE`)

| Field | Type |
|-------|------|
| guid | uint64 | **raw** battlemaster |
| bgTypeId | uint32 | must exist in `BattlemasterList.dbc` |
| instanceId | uint32 | `0` = first available |
| joinAsGroup | uint8 | |

Already in a BG: ignore. NPC must be a battlemaster.

Solo: deserter → `SMSG_GROUP_JOINED_BATTLEGROUND` `DESERTERS` (`-2`). Already in this queue: ignore. No free slot → `TOO_MANY_QUEUES` (`-4`).

Group: leader’s group; `Group::CanJoinBattleGroundQueue`. Premade if config wait is set and the group meets min-per-team.

On success: store `character_battleground_data` join pos (`SetBattleGroundEntryPoint`), `SMSG_BATTLEFIELD_STATUS` `STATUS_WAIT_QUEUE`. Group members also get `SMSG_GROUP_JOINED_BATTLEGROUND` success (`bgTypeId`).

### `SMSG_GROUP_JOINED_BATTLEGROUND` (`0x2E8`)

| Field | Type |
|-------|------|
| statusOrType | int32 | error code **or** `bgTypeId` on success |

| value | Name |
|-------|------|
| -7 | `TEAM_LEFT_QUEUE` |
| -6 | `QUEUED_FOR_RATED` |
| -5 | `CANNOT_QUEUE_FOR_RATED` |
| -4 | `TOO_MANY_QUEUES` |
| -3 | `NOT_IN_TEAM` |
| -2 | `DESERTERS` |
| -1 | `NOT_ELIGIBLE` |
| 0 | unused on this path |
| `bgTypeId` (≥1) | `SUCCESS` — queued for that map |

## Status

`BattleGroundMgr::BuildBattleGroundStatusPacket`. Status ids: `NONE=0`, `WAIT_QUEUE=1`, `WAIT_JOIN=2` (invite), `IN_PROGRESS=3`, `WAIT_LEAVE=4`.

### `SMSG_BATTLEFIELD_STATUS` (`0x2D4`)

Empty / leave-queue (status 0 or no BG):

| Field | Type |
|-------|------|
| queueSlot | uint32 | `0`–`2` |
| pad | uint64 | `0` |

In queue / invite / in-progress:

| Field | Type |
|-------|------|
| queueSlot | uint32 | |
| typeWord | uint64 | `arenaType \| (0x0D << 8) \| (bgTypeId << 16) \| (0x1F90 << 48)` |
| clientInstanceId | uint32 | |
| isRated | uint8 | minimap icon; `0` for WSG |
| statusId | uint32 | |

Then by `statusId`:

| status | Extra |
|--------|--------|
| `WAIT_QUEUE` (1) | uint32 avgWaitMs, uint32 timeInQueueMs |
| `WAIT_JOIN` (2) | uint32 mapId, uint32 ms until removed from queue |
| `IN_PROGRESS` (3) | uint32 mapId, uint32 autoLeaveMs, uint32 timeFromStartMs, uint8 arenaTeam (1 alliance / 0 horde) |

Invite (`WAIT_JOIN`) is sent from the queue thread when a match is ready (`INVITE_ACCEPT_WAIT_TIME` as the timeout field).

### `CMSG_BATTLEFIELD_STATUS` (`0x2D3`)

Empty. Resend status for every occupied queue slot.

## Port / leave

### `CMSG_BATTLEFIELD_PORT` (`0x2D5`)

Accept invite or leave queue. Layout as CMaNGOS reads it (mirrors the `typeWord` from status, plus action):

| Field | Type |
|-------|------|
| arenaType | uint8 | `0` for WSG |
| unk2 | uint8 | often `0x0D` from the type word |
| bgTypeId | uint32 | |
| unk | uint16 | `0x1F90` in CMaNGOS comments |
| action | uint8 | `1` enter, `0` leave queue |

Action `1`: must already be invited. Deserter on a BG (not arena) is forced to leave-queue. Success: `STATUS_IN_PROGRESS`, `SetBattleGroundId`, `SendToBattleGround` → `TeleportTo` start loc (far teleport onto map **489** for WSG, or the selected arena map). `Map::Add` then `BattleGround::AddPlayer` if invited.

Action `0`: remove from queue; empty `SMSG_BATTLEFIELD_STATUS` for that slot.

### `CMSG_LEAVE_BATTLEFIELD` (`0x2E1`)

| Field | Type |
|-------|------|
| packedBg | uint64 | **not** a creature GUID. `bgTypeId = (packedBg & 0x0000FFFFFFFF0000) >> 16` |

Combat while the BG is not `STATUS_WAIT_LEAVE`: ignore. Else `LeaveBattleground()` → `TeleportToBGEntryPoint()` using `character_battleground_data` (`join_map` + `join_x/y/z/o`).

## Arena join

Template `BATTLEGROUND_AA = 6` is the **all-arenas** queue, not a playable map. Brackets: `ARENA_TYPE_2v2=2`, `3v3=3`, `5v5=5`. Maps from `BattlemasterList.dbc` `mapid[0]`: Nagrand Arena **559** (`BATTLEGROUND_NA=4`), Blade's Edge **562** (`BE=5`), Ruins of Lordaeron **572** (`RL=8`).

When a match is created, `pickRandomArena` chooses NA / BE / RL uniformly, then the same invite/port path as WSG (`WAIT_JOIN` → `CMSG_BATTLEFIELD_PORT` → `SMSG_NEW_WORLD` with that map id). Skirmish and rated share this path; rated needs an arena team on that slot.

### `CMSG_BATTLEMASTER_JOIN_ARENA` (`0x358`)

| Field | Type |
|-------|------|
| guid | uint64 | **raw** arena battlemaster |
| arenaslot | uint8 | `0` 2v2, `1` 3v3, `2` 5v5 |
| asGroup | uint8 | |
| isRated | uint8 | |

Already in a BG: ignore. NPC must be a battlemaster. Template `GetBattleGroundTemplate(BATTLEGROUND_AA)` must exist.

Solo (`asGroup=0`): **rated is rejected** (client does not send it). Else same queue-slot / deserter checks as BG join. Group: `Group::CanJoinBattleGroundQueue` with `arenatype` as both min and max; mixed arena teams → `SMSG_GROUP_JOINED_BATTLEGROUND` `NOT_IN_TEAM`; too many queues / already queued for rated use the same negative statuses as WSG.

Rated: `GetArenaTeamId(arenaslot)` must resolve; else `SMSG_ARENA_ERROR` (`0x376`): uint32 `0`, uint8 `arenatype` (2/3/5). Queue rating is the team rating unless average personal rating is more than **150** below, in which case the average is used.

Success: `STATUS_WAIT_QUEUE` with `arenaType` in the status type-word; `isRated` sets the minimap arena icon. Persistence: `arena_team`, `arena_team_member`, `arena_team_stats`. Personal rating / team id live in `PLAYER_FIELD_ARENA_TEAM_INFO_1_1` (3 slots × `ARENA_TEAM_END`).

`SMSG_BATTLEFIELD_LIST` for AA writes unk **5** and **no** instance-id list (already in Hello / list).

## WSG flag objectives

Map **489**, `BATTLEGROUND_WS = 2`. First to **3** captures (`BG_WS_MAX_TEAM_SCORE`). World states (variable manager → `SMSG_UPDATE_WORLD_STATE`):

| Id | Name | Values |
|----|------|--------|
| 1545 | Alliance flag location | `0` base, `1` on player, `-1` on ground |
| 1546 | Horde flag location | same |
| 1581 / 1582 | capture counts | |
| 1601 | max captures | 3 |
| 2338 / 2339 | HUD flag icon | `0` inactive, `1` hidden, `2` visible |

Flag GOs: Silverwing **179830**, Warsong **179831**. Dropped temps: **179785** / **179786**. Click at base (`HandlePlayerClickedOnFlag`) → `ProcessFlagPickUpFromBase` if the enemy flag is `ON_BASE`. Aura: Horde flag **23333**, Alliance flag **23335** (GO pickup spells **23384** / **23383** apply them). Drop: spells **23334** / **23336**, drop timer **10 s**, then respawn at base. Capture: area triggers **3646** (Alliance room) / **3647** (Horde room) — carrier must have the **enemy** flag and the **own** flag must be at base. After a score, flag respawn **23 s**. Stalemate debuffs: Focused Assault **46392** at 10 min, Brutal Assault **46393** at 15 min while both flags are out.

AV / AB / EY: same queue opcodes; node graphs in [battleground-av.md](../../05-domain/battleground-av.md), [battleground-ab.md](../../05-domain/battleground-ab.md), [battleground-ey.md](../../05-domain/battleground-ey.md).

## Arena team CRUD

Create is **petition turn-in**, not `CMSG_ARENA_TEAM_CREATE` (`0x348` is `Handle_NULL`). Persistence: `arena_team`, `arena_team_member`, `arena_team_stats`.

| Opcode | Hex | Body |
|--------|-----|------|
| `CMSG_ARENA_TEAM_QUERY` | `0x34B` | uint32 teamId → `SMSG_ARENA_TEAM_QUERY_RESPONSE` + `STATS` |
| `CMSG_ARENA_TEAM_ROSTER` | `0x34D` | uint32 teamId |
| `CMSG_ARENA_TEAM_INVITE` | `0x34F` | teamId, name string |
| `CMSG_ARENA_TEAM_ACCEPT` | `0x351` | empty |
| `CMSG_ARENA_TEAM_DECLINE` | `0x352` | empty (clears invite) |
| `CMSG_ARENA_TEAM_LEAVE` | `0x353` | teamId. In queue/arena → silent. Solo captain → disband |
| `CMSG_ARENA_TEAM_REMOVE` | `0x354` | teamId, name. Captain only |
| `CMSG_ARENA_TEAM_DISBAND` | `0x355` | teamId. Captain; not `IsFighting()` |
| `CMSG_ARENA_TEAM_LEADER` | `0x356` | teamId, name |

`SMSG_ARENA_TEAM_COMMAND_RESULT` (`0x349`): action uint32, team string, player string, errorId uint32. Actions: CREATE=0, INVITE=1, QUIT=3, FOUNDER=0x0E. Errors: INTERNAL=1, ALREADY_IN=2, ALREADY_IN_S=3, ALREADY_INVITED_S=5, NAME_INVALID=6, NAME_EXISTS=7, LEADER_LEAVE/PERMISSIONS=8, PLAYER_NOT_IN_TEAM=9, PLAYER_NOT_FOUND=0x0B, NOT_ALLIED=0x0C, TARGET_TOO_LOW=0x15, TOO_MANY_MEMBERS=0x16.

`SMSG_ARENA_TEAM_QUERY_RESPONSE` (`0x34C`): id, name, type (2/3/5), bgColor, emblemStyle, emblemColor, borderStyle, borderColor (uint32).

`SMSG_ARENA_TEAM_ROSTER` (`0x34E`): id, memberCount, type; ×N: guid **raw**, uint8 online, name, rank uint32 (0 captain), level uint8, classId uint8, gamesWeek, winsWeek, gamesSeason, winsSeason, personalRating (uint32).

`SMSG_ARENA_TEAM_INVITE` (`0x350`): inviterName, teamName.

`SMSG_ARENA_TEAM_EVENT` (`0x357`): uint8 event, uint8 strCount, strings, optional guid. JOIN=3, LEAVE=4, REMOVE=5, LEADER_CHANGED=7, DISBANDED=8.

`SMSG_ARENA_TEAM_STATS` (`0x35B`): id, rating, gamesWeek, winsWeek, gamesSeason, winsSeason, rank.

Max members = `type × 2`. Ignore-list invite is silent.

## Score / positions / list / AFK / spirit

### `CMSG_BATTLEFIELD_LIST` (`0x23C`)

uint32 bgTypeId. Same `SMSG_BATTLEFIELD_LIST` as hello but guid = **player’s own** guid.

### `MSG_PVP_LOG_DATA` (`0x2E0`)

C2S empty (not in BG → ignore; arena client request ignored — arena log is pushed at end).

S2C: uint8 type 0=BG / 1=arena. Arena: winnerRating, winnerRating+Δ, loserRating, loserRating+Δ (uint32), winnerName, loserName. Then ended uint8; if 1: winner uint8 (`WINNER_HORDE=0`, `ALLIANCE=1`, `NONE=2`). scoreCount int32. Per score: guid **raw**, killingBlows int32; BG: HK, deaths, bonusHonor; arena: uint8 team (1 Alliance/gold); then damage, healing int32; then BG extras: AV 5 ints (GYA,GYD,TA,TD,sec), WS 2 (caps,returns), AB 2 (assault,defend), EY 1 (caps), arena int32 0.

### `MSG_BATTLEGROUND_PLAYER_POSITIONS` (`0x2E9`)

C2S empty. Arena → no reply. WS/EY: uint32 ownTeamPosCount (0), uint32 flagCarrierCount; ×N: guid, x, y. AB/AV: two uint32 0.

### Area spirit healer

`CMSG_AREA_SPIRIT_HEALER_QUERY` (`0x2E2`) / `QUEUE` (`0x2E3`): creature guid **raw**. `SMSG_AREA_SPIRIT_HEALER_TIME` (`0x2E4`): healer guid, nextResurrectMs uint32.

### `CMSG_REPORT_PVP_AFK` (`0x3E3`)

Player guid **raw**. Same BG + team. ≥3 unique reporters → Idle spell **43680**. ≥15 reports / 5 min on reporter: no-op. Result opcode `0x3E4` is `Handle_NULL`.

### Join/leave notify

`SMSG_BATTLEGROUND_PLAYER_JOINED` (`0x2EC`) / `LEFT` (`0x2ED`): player guid **raw**. `CMSG_BATTLEFIELD_JOIN` (`0x23E`) is `Handle_NULL`. `SMSG_JOINED_BATTLEGROUND_QUEUE` (`0x38A`) is never built.

## Source

- `mangos-tbc/src/game/BattleGround/BattleGroundHandler.cpp`
- `mangos-tbc/src/game/BattleGround/BattleGroundMgr.cpp` (`BuildBattleGroundStatusPacket`, `SendToBattleGround`, `CreateInitialBattleGrounds`)
- `mangos-tbc/src/game/BattleGround/BattleGroundQueue.cpp` (`BuildBattleGroundListPacket`, `pickRandomArena`)
- `mangos-tbc/src/game/BattleGround/BattleGroundDefines.h`
- `mangos-tbc/src/game/BattleGround/BattleGround.h` (`BattleGroundStatus`, `INVITE_ACCEPT_WAIT_TIME`)
- `mangos-tbc/src/game/BattleGround/BattleGroundWS.cpp` / `BattleGroundWS.h`
- `mangos-tbc/src/game/Arena/ArenaTeamHandler.cpp` (`SendNotInArenaTeamPacket`, CRUD)
- `mangos-tbc/src/game/BattleGround/ArenaTeam.cpp`
