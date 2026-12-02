# Class diagram — entities and session

Language-agnostic. CMaNGOS names in notes.

```mermaid
classDiagram
    class Guid {
        uint64 raw
        HighGuid high()
        uint32 low()
    }

    class Entity {
        Guid guid
        uint32[] updateFields
        bool inWorld
        createUpdateFor(observer)
        valuesUpdate()
    }

    class Item {
        uint32 entry
        uint32 count
        uint32 durability
    }

    class WorldEntity {
        Map map
        float x
        float y
        float z
        float o
        uint32 phaseOrMap
    }

    class Unit {
        int32 health
        int32[] power
        list auras
        ThreatTable threat
        Unit victim
        bool alive
        cast(spellId)
        dealDamage()
    }

    class Player {
        Session session
        uint32 accountId
        string name
        uint8 race
        uint8 classId
        Inventory inventory
        QuestLog quests
        save()
        load()
    }

    class Creature {
        uint32 spawnGuid
        CreatureTemplate template
        AI ai
        Loot loot
        respawn()
    }

    class GameObject {
        GOTemplate template
        uint32 state
        use(player)
    }

    class Session {
        uint32 accountId
        uint8 expansion
        Status status
        Socket socket
        Player player
        queuePacket()
        update(diff)
    }

    class Map {
        uint32 mapId
        uint32 instanceId
        Grid[][] grids
        add(WorldEntity)
        remove(WorldEntity)
        update(diff)
    }

    class World {
        map sessions
        MapManager maps
        update(diff)
    }

    Entity <|-- Item
    Entity <|-- WorldEntity
    WorldEntity <|-- Unit
    WorldEntity <|-- GameObject
    Unit <|-- Player
    Unit <|-- Creature
    Session --> Player
    Player --> Session
    Player --> Item : inventory
    Map --> WorldEntity
    World --> Session
    World --> Map
    Creature --> Map
    Player --> Map
```

CMaNGOS: `Object` = Entity, `WorldObject` = WorldEntity, `WorldSession` = Session, `World` singleton = World.
