# Maps, grids, visibility

## Purpose

Partition the world so only nearby objects simulate and replicate.

## Invariants

- Map coordinates: origin at center; `MAP_SIZE` = 64 * 533.33333 yards.
- Grid (gx, gy) in `[0, 63]`. Cell 16×16 per grid (~33.33 yards).
- Unloaded grids have no creature AI.
- Instance maps are separate `Map` objects with the same `mapId` but different `instanceId`.

## Types

| Class | Use |
|-------|-----|
| `Map` | Continent (Eastern Kingdoms, Kalimdor, Outland) |
| `InstanceMap` / CMaNGOS `DungeonMap` | Dungeon/raid |
| `BattleGroundMap` | BG/arena |

`MapManager` owns maps. Continents: one instance id 0. Dungeons: allocate instance ids.

## Grid load

When a player (or active creature) moves, load grids in a radius of `ceil(viewDist / SIZE_OF_GRID_CELL) + 1` cells. Spawn `creature` / `gameobject` rows for that map whose positions fall in the grid.

Unload after idle (`GridUnload` config) unless `CREATURE_EXTRA_FLAG_ACTIVE` / always-loaded maps.

After object update, `Map::Update` calls `ScriptsProcess` if the dbscripts queue is nonempty ([scripting-plugin-contract.md](scripting-plugin-contract.md)).

## Visibility

Default distances ([ObjectDefines.h](../../mangos-tbc/src/game/Entities/ObjectDefines.h)):

- Continent 100 yd, instance 170, BG/arena 533.

Each player has a **visibility set**. Enter: create object. Leave: destroy / out-of-range. Stealth, GM invis, far sight, and transports adjust the set.

Cameras: CMaNGOS `Camera` follows the player (or farsight) and is what grids actually visit.

## Terrain

`maps/*.map` height/liquid. `vmaps/` LOS (`IsInLineOfSight`). Indoor check: a place is outdoors unless it is in a part (group) of a building (WMO) whose flags
lack 0x8000 (on map 530: lack 0x8000 and 0x8), and no terrain lies between the place and the floor of that part. Streets, bridges, docks
and rideable cities have 0x8000; rooms, caves and porches do not. A tile that is not read yet counts as outdoors, so no tick waits for
the disk (`map/Outdoors`). Indoors a player cannot cast a spell with attribute 0x8000 (mounts, Travel Form, Ghost Wolf, Entangling
Roots), and moving indoors ends such auras; game masters are exempt (`spell/OutdoorSpells`). Not built: CMaNGOS also ends the passive
ones, such as Feline Swiftness, and gives them back outdoors. `mmaps/` navmesh for creatures.

## Persistence

Map id on the character row. Instance binds in character DB. Spawn tables in world DB.

## 8606 mapping

[packets/update-object.md](../03-protocol/packets/update-object.md): `SMSG_UPDATE_OBJECT` / `SMSG_COMPRESSED_UPDATE_OBJECT` / `SMSG_DESTROY_OBJECT`. Zone: `SMSG_INIT_WORLD_STATES`, `SMSG_UPDATE_WORLD_STATE`, `CMSG_ZONEUPDATE`. DBC/maps for slice 4: [dbc-files.md](../03-protocol/dbc-files.md). Dungeon/BG map change: [packets/instance.md](../03-protocol/packets/instance.md), [packets/battleground.md](../03-protocol/packets/battleground.md). Domain: [instances-and-pvp.md](instances-and-pvp.md).

## Acceptance

- Crossing a grid boundary spawns NPCs that exist in `creature` for that map.
- Running 200 yards from a mob on a continent stops updates (destroy).
- LoS: a wall (vmap) blocks spell line checks when vmaps enabled.
- Reading vmaps: the liquid chunk is four bytes longer than its length says, a model name may end in a NUL, and of several floors the nearest one counts. The log names what cannot be read.
- A cast needs sight of the unit the client aimed at, when it starts and when the bar is full; a cast on a spot looks one yard above it, and a tree or crate counts there too. Exempt: `SPELL_ATTR_EX2_IGNORE_LINE_OF_SIGHT`, range 13 (anywhere), the caster self, and the ids in `IsIgnoreLosSpell`.

## Source

`GridDefines.h`, `Map.cpp`, `MapManager.cpp`, `GridNotifiers*`, `VMapManager2`, `MoveMap.cpp`.
