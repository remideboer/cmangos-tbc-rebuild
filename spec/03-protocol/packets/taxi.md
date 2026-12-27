# Taxi / flight master

Flight paths from `TaxiNodes.dbc` / `TaxiPath.dbc`. GUIDs **raw uint64**. Domain: [movement-and-pathfinding.md](../../05-domain/movement-and-pathfinding.md). Spline after accept: `SMSG_MONSTER_MOVE` on the player.

`TaxiMaskSize = 16` → **16 × uint32** known-node bitmask.

All integers little-endian.

## Node status / menu

### `CMSG_TAXINODE_STATUS_QUERY` (`0x1AA`)

| Field | Type |
|-------|------|
| guid | uint64 | **raw** flight master |

### `SMSG_TAXINODE_STATUS` (`0x1AB`)

| Field | Type |
|-------|------|
| guid | uint64 | **raw** |
| known | uint8 | `1` if nearest node is in the player taximask |

### `CMSG_TAXIQUERYAVAILABLENODES` (`0x1AC`)

| Field | Type |
|-------|------|
| guid | uint64 | **raw** | `UNIT_NPC_FLAG_FLIGHTMASTER` |

Unknown nearest node: learn it (`SMSG_NEW_TAXI_PATH` `0x1AF` empty) instead of the menu; a flight master with a gossip menu does this at `CMSG_GOSSIP_HELLO`. Nodes from which only spells fly do not count as nearest (`sTaxiNodesMask`).

Custom: with `AllFlightPaths.Enable` (default on) every node with a flight master of the own side or a neutral one is known, and the map comes at once ([feature](../../../docs/features/all-flight-paths.md)). A node more than 31 yards from the flight master is not its node.

### `SMSG_SHOWTAXINODES` (`0x1A9`)

| Field | Type |
|-------|------|
| unk | uint32 | **1** |
| guid | uint64 | **raw** |
| curloc | uint32 | nearest taxi node id |
| taximask | 16 × uint32 | known nodes (or all if taxi cheater); kept in `characters.taximask` |

## Activate

### `CMSG_ACTIVATETAXI` (`0x1AD`)

| Field | Type |
|-------|------|
| guid | uint64 | **raw** |
| from | uint32 | node id |
| to | uint32 | node id |

Both nodes must be known. `ActivateTaxiPathTo`.

### `CMSG_ACTIVATETAXIEXPRESS` (`0x312`)

| Field | Type |
|-------|------|
| guid | uint64 | **raw** |
| totalcost | uint32 | client estimate; server recomputes |
| nodeCount | uint32 |
| nodes | nodeCount × uint32 | path of node ids |

### `SMSG_ACTIVATETAXIREPLY` (`0x1AE`)

| Field | Type |
|-------|------|
| reply | uint32 | `ActivateTaxiReply`; unknown node = `ERR_TAXINOTVISITED = 6` |

Cost is deducted on activate. Player is placed on a taxi spline; logout is instant while flying ([logout.md](logout.md)).

## Source

- `mangos-tbc/src/game/Maps/TaxiHandler.cpp`
- `mangos-tbc/src/game/Entities/Player.cpp` (`PlayerTaxi::AppendTaximaskTo`)
- `mangos-tbc/src/game/Server/DBCStructure.h` (`TaxiMaskSize`)
