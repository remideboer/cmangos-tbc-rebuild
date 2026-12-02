# Entities

## Purpose

Everything the client can see or target is an **entity** with a GUID, update fields, and (if in the world) a position on a map.

Actors: all players; system (spawns).

## Invariants

- GUID type bits (`HighGuid`) match entity class.
- `OBJECT_FIELD_GUID` equals the server GUID.
- An entity is on at most one map. Removing from world precedes destroy packets.
- Players never share a GUID with items or creatures.

## Domain types

```mermaid
classDiagram
    class Entity {
        Guid guid
        uint32[] fields
        bool inWorld
    }
    class WorldEntity {
        Map map
        float x
        float y
        float z
        float o
        uint32 zone
        uint32 area
    }
    class Unit {
        int health power[]
        Aura[] auras
        ThreatTable threat
        Unit victim
    }
    Entity <|-- WorldEntity
    Entity <|-- Item
    Entity <|-- Container
    WorldEntity <|-- Unit
    WorldEntity <|-- GameObject
    WorldEntity <|-- DynamicObject
    WorldEntity <|-- Corpse
    Unit <|-- Player
    Unit <|-- Creature
    Creature <|-- Pet
```

CMaNGOS names: `Object` → `WorldObject` → `Unit` → `Player`/`Creature`. This spec uses Entity/WorldEntity to avoid clashing with programming `Object`.

### HighGuid (TBC)

| Type | High | TypeId |
|------|------|--------|
| Player | 0x0000 | PLAYER |
| Item / container | 0x4000 | ITEM / CONTAINER |
| DynamicObject | 0xF100 | DYNAMICOBJECT |
| Corpse | 0xF101 | CORPSE |
| GameObject | 0xF110 | GAMEOBJECT |
| Transport GO | 0xF120 | GAMEOBJECT |
| Creature | 0xF130 | UNIT |
| Pet | 0xF140 | UNIT |
| MO Transport | 0x1FC0 | GAMEOBJECT |
| Group | 0x1F50 | (not a world object) |

### Creature vs Player

- Creature: template id in `OBJECT_FIELD_ENTRY`, AI, loot, respawn.
- Player: entry 0, session-owned, persist to character DB, extra player fields.

Pets are creatures with `HIGHGUID_PET` and an owner.

## Algorithms

**Create for observer:** build create-object update (movement + values) → `SMSG_UPDATE_OBJECT`.

**Values dirty:** set bit in update mask; flush per map tick to in-range players (`UPDATETYPE_VALUES`).

**Destroy:** `SMSG_DESTROY_OBJECT` or out-of-range block.

## Persistence

Templates: world DB. Player/item/corpse: character DB. Creature/GO instances: spawned from world DB; not saved except respawn timestamps.

## 8606 mapping

Update fields: [03-protocol/update-fields.md](../03-protocol/update-fields.md). Query packets: `CMSG_CREATURE_QUERY` / `GAMEOBJECT_QUERY` / `ITEM_QUERY_SINGLE` / `NAME_QUERY` return cached template/name data.

## Acceptance

- Two players in range see each other’s create blocks (`UPDATEFLAG_SELF` only on the owner’s own create).
- Targeting a mob shows the correct name (query response) and health.

## Source

`src/game/Entities/` — `Object.*`, `Unit.*`, `Player.*`, `Creature.*`, `GameObject.*`, `ObjectGuid.h`.
