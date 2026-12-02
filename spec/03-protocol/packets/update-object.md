# `SMSG_UPDATE_OBJECT` / `SMSG_COMPRESSED_UPDATE_OBJECT`

How the avatar and nearby objects appear. Source: `Object::BuildCreateUpdateBlockForPlayer`, `BuildMovementUpdate`, `BuildValuesUpdate`, `UpdateData::BuildPacket`.

Create-self for enter-world is a create block with **`UPDATEFLAG_SELF` only for the owning player**. Nearby players/creatures omit SELF.

## Packet wrapper

Uncompressed opcode `SMSG_UPDATE_OBJECT` (`0x0A9`). If the assembled payload is **> 100 bytes**, send `SMSG_COMPRESSED_UPDATE_OBJECT` (`0x1F6`) instead:

| Field | Type |
|-------|------|
| uncompressedSize | uint32 |
| compressed | zlib deflate of the uncompressed payload |

Compression level from config `Compression` (CMaNGOS default zlib speed). Rebuilds may always compress create-self (it is always > 100 bytes for a player).

### Uncompressed payload

| Field | Type |
|-------|------|
| blockCount | uint32 | number of update blocks; if an out-of-range list is present it counts as **one extra** block prepended |
| hasTransport | uint8 | `1` if any block in this packet is a transport/MO transport |
| blocks | variable | |

If the packet has out-of-range GUIDs, the **first** block is:

| Field | Type |
|-------|------|
| updateType | uint8 | `UPDATETYPE_OUT_OF_RANGE_OBJECTS = 4` |
| guidCount | uint32 | |
| guids | `guidCount` packed GUIDs | |

Then the remaining create/values blocks.

CMaNGOS splits into multiple packets if a packet would exceed `MAX_NETCLIENT_PACKET_SIZE`. Out-of-range GUIDs are attached to index 0.

## Update types (`uint8`)

| Value | Name | Block body |
|-------|------|------------|
| 0 | `UPDATETYPE_VALUES` | packed GUID, values mask + values |
| 1 | `UPDATETYPE_MOVEMENT` | not used on the enter-world path |
| 2 | `UPDATETYPE_CREATE_OBJECT` | create (see below) |
| 3 | `UPDATETYPE_CREATE_OBJECT2` | same layout; used when `m_itsNewObject` for player/unit/GO/corpse/dynobj/transport |
| 4 | `UPDATETYPE_OUT_OF_RANGE_OBJECTS` | count + packed GUIDs |
| 5 | `UPDATETYPE_NEAR_OBJECTS` | unused on this path |

First create of the local player after login is typically `CREATE_OBJECT2` if the object is marked new, else `CREATE_OBJECT`. Either works if flags + values are correct; match CMaNGOS: new player → type 3.

## Create block

| Field | Type |
|-------|------|
| updateType | uint8 | 2 or 3 |
| guid | packed GUID | |
| typeId | uint8 | see [update-fields.md](../update-fields.md) |
| movement | | `BuildMovementUpdate` |
| values | | mask + values |

### `typeId`

| Id | Type |
|----|------|
| 0 | Object |
| 1 | Item |
| 2 | Container |
| 3 | Unit (creature) |
| 4 | Player |
| 5 | GameObject |
| 6 | DynamicObject |
| 7 | Corpse |

### Movement sub-block (`BuildMovementUpdate`)

Starts with `uint8 updateFlags`.

| Bit | Name | Typical player |
|-----|------|----------------|
| 0x01 | `UPDATEFLAG_SELF` | **set only if `target == this`** |
| 0x02 | `UPDATEFLAG_TRANSPORT` | elevators / MO transports |
| 0x04 | `UPDATEFLAG_HAS_ATTACKING_TARGET` | melee victim packed GUID |
| 0x08 | `UPDATEFLAG_LOWGUID` | items, GO, corpse, dynobj |
| 0x10 | `UPDATEFLAG_HIGHGUID` | units/players (and others) |
| 0x20 | `UPDATEFLAG_LIVING` | units/players |
| 0x40 | `UPDATEFLAG_HAS_POSITION` | used when **not** living |

Player/unit default `m_updateFlag` = `HIGHGUID | LIVING | HAS_POSITION`. Living takes the living branch; HAS_POSITION coords are **not** written separately when LIVING is set.

**If `UPDATEFLAG_LIVING`:**

1. `MovementInfo::Write` — [movement.md](movement.md) (server `stime`).
2. Eight **float** speeds, in this order:
   - walk, run, run-back, swim, swim-back, flight, flight-back, turn rate
3. If `MOVEFLAG_SPLINE_ENABLED`: spline blob (`Movement::PacketBuilder::WriteCreate`). Slice 4 players: flag unset, skip.

Typical unmounted player speeds (CMaNGOS `baseMoveSpeed`): walk `2.5`, run `7`, run-back `4.5`, swim `4.722222`, swim-back `2.5`, flight `7`, flight-back `4.5`, turn `3.141594`.

**Else if `UPDATEFLAG_HAS_POSITION`:** four floats x,y,z,o (stationary for transports).

**Then, independently of living:**

- `UPDATEFLAG_LOWGUID` (not on default player flags): `uint32` — items/GO/corpse/dynobj use `GetGUIDLow()`; creature `0x0B`; other-player `0x08`; **self** `0x15`.
- `UPDATEFLAG_HIGHGUID`: `uint32` high guid for item/GO/corpse/dynobj/object; **unit/player write `uint32(0)`**.
- `UPDATEFLAG_HAS_ATTACKING_TARGET`: packed GUID of current victim, or packed `0`.
- `UPDATEFLAG_TRANSPORT`: `uint32` path progress (ms).

Slice 4 create-self: flags = `SELF | HIGHGUID | LIVING | HAS_POSITION` (`0x71`). No LOWGUID bit, so the 0x15 constant is **not** written. After MovementInfo + speeds: `uint32(0)` for HIGHGUID; no victim; no transport.

### Values mask

Written by `BuildValuesUpdate`:

| Field | Type |
|-------|------|
| blockCount | uint8 | `(valuesCount + 31) / 32` |
| mask | `blockCount` × uint32 | little-endian; bit `i` set → slot `i` follows |
| values | uint32 per set bit, **ascending index** | floats stored as raw IEEE bits |

`valuesCount` for a player is `PLAYER_END` = **0x638** (1592) slots. Mask length = `ceil(1592/32)` = 50 blocks = 200 bytes.

Create bits (`_SetCreateBits`): include slot `i` if **value ≠ 0** and the field’s visibility flags allow this observer.

Visibility (from field `Flags` in [update-fields.yaml](../update-fields.yaml)):

| Flag | Who |
|------|-----|
| PUBLIC | everyone who sees the object |
| PRIVATE / OWNER_ONLY | owner session only |
| GROUP_ONLY / PARTY_ONLY | group |
| DYNAMIC | per-observer (health, NPC flags, …) |

Create-self: owner sees PRIVATE + OWNER_ONLY + PUBLIC + DYNAMIC.

Field recipe (`playercreateinfo`, DBC, stats SQL → 8606 slots): [create-self.md](create-self.md). Mask rules stay here: include every non-zero slot the observer is allowed to see; do not compact or reorder. Full table: [update-fields.yaml](../update-fields.yaml).

## Values-only block

| Field | Type |
|-------|------|
| updateType | uint8 | `0` |
| guid | packed GUID |
| mask + values | same as create, only **changed** visible slots |

## Out-of-range

When an object leaves visibility: either an OOR block in a later `SMSG_UPDATE_OBJECT`, or `SMSG_DESTROY_OBJECT` (`uint64` guid, not packed).

## Packed GUID

`appendPackGUID`:

- First byte: bitmask of which of the 8 GUID bytes are non-zero
- Then those non-zero bytes in order (low to high)

Empty guid → single `0x00`.

## Source

- `mangos-tbc/src/game/Entities/Object.cpp`
- `mangos-tbc/src/game/Entities/UpdateData.cpp`
- `mangos-tbc/src/game/Entities/UpdateMask.h`
- `mangos-tbc/src/game/Entities/UpdateFields.h` (generated YAML)
