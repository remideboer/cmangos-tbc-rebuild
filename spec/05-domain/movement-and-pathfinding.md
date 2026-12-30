# Movement and pathfinding

## Purpose

Accept client movement, replicate to observers, move NPCs along splines/navmesh.

## Invariants

- Server position is authoritative for spells/loot/interact (client is slightly ahead).
- `STATUS_TRANSFER` ignores living move opcodes until worldport ack.
- NPC paths must not enter collision if mmaps enabled (may fail and idle).

## Player movement

Parse `MSG_MOVE_*` → update `Player` xyz/o and movement flags → broadcast to visibility set (except self, who predicted locally).

Heartbeats and stop packets keep the server in sync. Jump/fall include vertical velocity.

## Teleport

Set position, send new-world or teleport-ack, wait for client ack, then re-add visibility.

Taxi: predefined path from DBC `TaxiPath`; server spline; client [taxi.md](../03-protocol/packets/taxi.md) (`CMSG_ACTIVATETAXI` / `EXPRESS`). Cost deducted on activate. Taximask: 16 × uint32.

Transports (boats/zeps): `HIGHGUID_MO_TRANSPORT`; passengers have transport-relative coords. Period from `transports.period`. Path from GO taxi path. ACKs: [movement.md](../03-protocol/packets/movement.md). FR-MOV-006.

## NPC movement

`MotionMaster` stack: idle, random, waypoint, chase, flee, point, home (evade), follow, spline.

`PathFinder` (Detour) queries `mmaps/%03d.mmap` + tiles. Fallback: straight line.

Detour gives the corners of a route only. Between two corners the server looks at the floor every yard and adds a point every four yards where the ground leaves the straight line by more than 0.4 yard (`findSmoothPath`, `NormalizePath`).

Server sends `SMSG_MONSTER_MOVE` with spline points and duration.

Chase: the route goes to a point at half the melee reach (`CHASE_DEFAULT_RANGE_FACTOR` 0.5), and a chaser that stands follows again when the victim is beyond three quarters of it (`CHASE_RECHASE_RANGE_FACTOR` 0.75). Both count height, so a player on a slope can hit back. A companion keeps its own distance of 85% of its reach, also counted with height. If the mesh ends out of reach of the victim (that point lies inside a tree or a rock), the route goes to the victim itself, as `ChaseMovementGenerator::_setLocation` does. When that too ends out of reach, or on another floor than the victim (D-101), the creature walks as far as it can and the victim counts as unreachable; at the end of the route it looks for a way again.

## Persistence

Player xyz on save. Waypoints: `creature_movement` / `waypoint_path`.

## 8606 mapping

[packets/movement.md](../03-protocol/packets/movement.md).

## Acceptance

US-020. Chase: mob reaches melee range without tunneling through vmap walls when mmaps exist.

## Source

`MovementHandler.cpp`, `MoveSpline.cpp`, `MotionMaster.cpp`, `PathFinder.cpp`, `MoveMap.cpp`.
