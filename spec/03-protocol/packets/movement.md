# Movement packets

Most movement messages are **bidirectional** `MSG_MOVE_*` (same opcode both ways). Handler: `WorldSession::HandleMovementOpcodes` (`PROCESS_THREADSAFE` — map thread).

Opcode range starts at `MSG_MOVE_START_FORWARD = 0x0B5`. Full list in [opcodes.yaml](../opcodes.yaml).

## Direction and GUID prefix (TBC 8606)

**Client → server `MSG_MOVE_*`:** payload is **only** `MovementInfo`. There is no packed GUID prefix. The mover is the session’s current mover (`Player::GetMover()`, usually self).

**Server → observers:** packed GUID of the mover, then `MovementInfo::Write` (uses **server** time `stime`, not the client’s `ctime`).

CMaNGOS:

```
recv_data >> movementInfo;                    // C2S
data << mover->GetPackGUID();
movementInfo.Write(data);                     // S2C echo
```

Ack opcodes (`CMSG_FORCE_*_ACK`, flag-change) **do** start with packed GUID + uint32 counter, then `MovementInfo`.

## MovementFlags (`Object.h`)

`uint32`. Bits that gate optional fields are marked.

| Bit | Name | Notes |
|-----|------|--------|
| 0x00000001 | `MOVEFLAG_FORWARD` | |
| 0x00000002 | `MOVEFLAG_BACKWARD` | |
| 0x00000004 | `MOVEFLAG_STRAFE_LEFT` | |
| 0x00000008 | `MOVEFLAG_STRAFE_RIGHT` | |
| 0x00000010 | `MOVEFLAG_TURN_LEFT` | |
| 0x00000020 | `MOVEFLAG_TURN_RIGHT` | |
| 0x00000040 | `MOVEFLAG_PITCH_UP` | |
| 0x00000080 | `MOVEFLAG_PITCH_DOWN` | |
| 0x00000100 | `MOVEFLAG_WALK_MODE` | walking |
| 0x00000200 | `MOVEFLAG_ONTRANSPORT` | **optional transport block** |
| 0x00000400 | `MOVEFLAG_LEVITATING` | |
| 0x00000800 | `MOVEFLAG_ROOT` | must not combine with moving mask (client freeze) |
| 0x00001000 | `MOVEFLAG_FALLING` | **optional jump block** |
| 0x00002000 | `MOVEFLAG_JUMPING` | |
| 0x00004000 | `MOVEFLAG_FALLINGFAR` | |
| 0x00200000 | `MOVEFLAG_SWIMMING` | with FLYING2 → **optional pitch** |
| 0x00400000 | `MOVEFLAG_ASCENDING` | swim/fly up |
| 0x00800000 | `MOVEFLAG_CAN_FLY` | |
| 0x01000000 | `MOVEFLAG_FLYING` | |
| 0x02000000 | `MOVEFLAG_FLYING2` | actual fly mode; with SWIMMING → pitch |
| 0x04000000 | `MOVEFLAG_SPLINE_ELEVATION` | **optional spline elevation float** |
| 0x08000000 | `MOVEFLAG_SPLINE_ENABLED` | create-object writes spline blob |
| 0x10000000 | `MOVEFLAG_WATERWALKING` | |
| 0x20000000 | `MOVEFLAG_SAFE_FALL` | |
| 0x40000000 | `MOVEFLAG_HOVER` | |

`moveFlags2` is a **uint8** extra (TBC). Usually `0` for slice 4.

## MovementInfo Read (client → server)

`MovementInfo::Read` in `Unit.cpp`. Order is fixed. Pitch test is `(SWIMMING | FLYING2)`. **`fallTime` is always present.**

On Read, CMaNGOS sets `stime = current server MS` and stores the packet’s time in `ctime`.

| Field | Type | When |
|-------|------|------|
| moveFlags | uint32 | always |
| moveFlags2 | uint8 | always |
| ctime | uint32 | always — client millisecond clock |
| x, y, z | float | always |
| orientation | float | always |
| transportGuid | packed GUID | `MOVEFLAG_ONTRANSPORT` |
| t_x, t_y, t_z, t_o | float | same |
| t_time | uint32 | same |
| pitch | float | `SWIMMING` or `FLYING2` |
| fallTime | uint32 | **always** |
| jump.zspeed | float | `MOVEFLAG_FALLING` |
| jump.cosAngle | float | same |
| jump.sinAngle | float | same |
| jump.xyspeed | float | same |
| splineElevation | float | `MOVEFLAG_SPLINE_ELEVATION` |

Transport GUID on the **8606 wire is packed**. CMaNGOS `operator>> ObjectGuid` reads a raw `uint64`; a rebuild talking to the official client must use packed GUID here (same as create-object living block).

If `FALLING` is newly set, CMaNGOS records jump start = current pos/`ctime`. If not falling, jump start time is cleared.

## MovementInfo Write (server → client)

Same optional order. Differences:

- Time field is **`stime`** (server MS), not `ctime`.
- Jump start metadata is not written (only the four jump floats).

Living create-object blocks use this Write, then eight speeds — [update-object.md](update-object.md).

## Teleport handshake

1. Server: force teleport / `MSG_MOVE_TELEPORT_ACK` with new coords.
2. Client: `MSG_MOVE_TELEPORT_ACK` (`0x0C7`) with counter.
3. Map change: `SMSG_TRANSFER_PENDING` then `SMSG_NEW_WORLD`; client `MSG_MOVE_WORLDPORT_ACK` (`0x0DC`) — session status `STATUS_TRANSFER`. Full layouts: [instance.md](instance.md).

## Speed / root

Server `SMSG_FORCE_*_SPEED_CHANGE` / `SMSG_FORCE_MOVE_ROOT` with a counter; client ACKs `CMSG_FORCE_*_ACK`. Counters must match or the client ignores later moves.

## Force speed / root / knockback / flag ACKs

C2S prefix (official 8606 client): **raw** uint64 GUID + uint32 counter + `MovementInfo` (CMaNGOS-tbc `>> ObjectGuid`; lab bytes confirm — a packed read shifts MovementInfo and corrupts the server position). `CMSG_MOVE_NOT_ACTIVE_MOVER` is raw uint64 GUID + `MovementInfo` (no counter). Echo to observers: packed GUID + MovementInfo; speed echo appends `float newspeed`.

| CMSG | Hex | Trailer after MovementInfo |
|------|-----|----------------------------|
| `FORCE_RUN_SPEED_CHANGE_ACK` | `0x0E3` | float speed |
| `FORCE_RUN_BACK_SPEED_CHANGE_ACK` | `0x0E5` | float |
| `FORCE_SWIM_SPEED_CHANGE_ACK` | `0x0E7` | float |
| `FORCE_WALK_SPEED_CHANGE_ACK` | `0x2DB` | float |
| `FORCE_SWIM_BACK_SPEED_CHANGE_ACK` | `0x2DD` | float |
| `FORCE_TURN_RATE_CHANGE_ACK` | `0x2DF` | float |
| `FORCE_FLIGHT_SPEED_CHANGE_ACK` | `0x382` | float |
| `FORCE_FLIGHT_BACK_SPEED_CHANGE_ACK` | `0x384` | float |
| `FORCE_MOVE_ROOT_ACK` / `UNROOT_ACK` | `0x0E9` / `0x0EB` | — |
| `MOVE_KNOCK_BACK_ACK` | `0x0F0` | — |
| `MOVE_HOVER_ACK` | `0x0F6` | uint32 isApplied (unused) |
| `MOVE_FEATHER_FALL_ACK` | `0x2CF` | uint32 isApplied |
| `MOVE_WATER_WALK_ACK` | `0x2D0` | uint32 isApplied |
| `MOVE_SET_CAN_FLY_ACK` | `0x345` | uint32 isApplied |

SMSG counterparts: packed GUID + counter [+ uint8 0 on **run** speed 2.1+] + float speed, or packed GUID + counter only for root/hover/waterwalk/feather/can-fly. Knockback SMSG (`0x0EF`): packed GUID, counter, `vcos, vsin, horizSpeed, -vertSpeed` (no MovementInfo). Non-controlled units: `SMSG_SPLINE_*` packed GUID only.

`CMSG_MOVE_SPLINE_DONE` (`0x2C9`): MovementInfo + uint32 movementCounter (no GUID). `CMSG_SUMMON_RESPONSE` (`0x2AC`): summoner **raw**, uint8 agree. `SMSG_SUMMON_REQUEST` (`0x2AB`): guid **raw**, areaId, autoDeclineMs. `CMSG_MOUNTSPECIAL_ANIM` (`0x171`) empty → `SMSG_MOUNTSPECIAL_ANIM` raw guid. `SMSG_DISMOUNT` (`0x3AC`) packed guid.

Mount is aura **78** (`UNIT_FIELD_MOUNTDISPLAYID`); not an ACK. Water-walk / hover / fly auras emit the flag SMSG above.

## Transports

`GAMEOBJECT_TYPE_MO_TRANSPORT` (15). Path = `TaxiPath` `goinfo->moTransport.taxiPathId`. Physics from GO `moveSpeed`/`accelRate`. Runtime **period** is DB `transports.period` (overwrites computed `pathTime`). `pathProgress %= period`. Passenger: `MOVEFLAG_ONTRANSPORT`, `t_guid`, offset xyz, `t_time = pathProgress`. Create update: `UPDATEFLAG_TRANSPORT` + uint32 pathProgress. Elevators: `TransportAnimation` DBC `% TotalTime`.

## Splines (NPC)

Server-only: `SMSG_MONSTER_MOVE`. Built by `Movement/packet_builder.cpp` from `MoveSpline`. Rebuild NPCs can start with instant relocates; splines are required for blizzlike motion. If `MOVEFLAG_SPLINE_ENABLED` is set on a living create block, the spline blob from `PacketBuilder::WriteCreate` follows the eight speeds.

## Invariants

- Player position in DB is last server-accepted position.
- Movement during `STATUS_TRANSFER` uses worldport ack, not the living move set.
- Heartbeat: client sends stop/heartbeat; if silent too long, keep last accepted position.
- Anticheat is out of v1; still clamp obviously impossible speeds.
- `MOVEFLAG_ROOT` together with the moving mask freezes the official client.

## Source

- `mangos-tbc/src/game/Entities/Unit.cpp` (`MovementInfo::Read` / `Write`)
- `mangos-tbc/src/game/Entities/Object.h` (`enum MovementFlags`)
- `mangos-tbc/src/game/MotionGenerators/MovementHandler.cpp` (`HandleMovementOpcodes`)
