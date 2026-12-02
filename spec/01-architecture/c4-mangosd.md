# C4 Level 3 — World process (`mangosd`)

```mermaid
flowchart TB
    Client[Official client TCP 8085]
    Net[AsyncListener WorldSocket]
    Sess[WorldSession packet queues]
    Tick[WorldRunnable 50ms]
    World[World singleton]
    Maps[MapManager]
    Map[Map / InstanceMap / BG]
    Ent[Entities Player Creature GO]
    Spell[Spell / Aura / Combat]
    ObjMgr[ObjectMgr templates]
    Scripts[Script plugins]
    SockCrypt[AuthCrypt]
    DBC[DBCStores]
    Files[DataDir]
    Login[(tbcrealmd)]
    WDB[(tbcmangos)]
    CDB[(tbccharacters)]

    Client --> Net --> SockCrypt --> Sess
    Tick --> World
    World --> Sess
    World --> Maps --> Map --> Ent
    Ent --> Spell
    Ent --> Scripts
    World --> ObjMgr
    ObjMgr --> WDB
    Sess --> CDB
    Sess --> Login
    DBC --> Files
    Map --> Files
```

## Components

| Component | Source | Responsibility |
|-----------|--------|----------------|
| `Master` | `src/mangosd/Master.cpp` | DB start, `SetInitialWorldSettings`, mark realm online, spawn threads, wait for stop, mark realm offline |
| `WorldSocket` | `src/game/Server/WorldSocket.cpp` | Framing, AuthCrypt, `HandleAuthSession`, `HandlePing` |
| `WorldSession` | `src/game/Server/WorldSession.cpp` | Per-account session, opcode dispatch, player pointer |
| `World` | `src/game/World/World.cpp` | Config, session map, timers, `Update(diff)` |
| `WorldRunnable` | `src/mangosd/WorldRunnable.cpp` | Loop: `Update` then sleep to 50 ms |
| `MapManager` | `src/game/Maps/MapManager.cpp` | Create/find maps, `Update(diff)`, delayed deletes |
| `ObjectMgr` | `src/game/Globals/ObjectMgr.cpp` | Load SQL templates into memory |
| `DBCStores` | `src/game/Server/DBCStores.cpp` | Load `DataDir/dbc` |
| `Spell` / auras | `src/game/Spells/` | Cast pipeline |
| Combat | `src/game/Combat/` | Threat, combat state |
| ScriptDevAI / EventAI / DBScripts | `src/game/AI/`, `DBScripts/` | Plugin and data-driven behavior |
| Four `DatabaseType` globals | `Main.cpp` | Login, World, Character, Logs |

## Session vs player

- A **session** exists after `CMSG_AUTH_SESSION` succeeds (`STATUS_AUTHED`).
- A **player** exists after `CMSG_PLAYER_LOGIN` loads the character (`STATUS_LOGGEDIN`).
- Opcode handlers declare which session status they accept (`Opcodes.cpp`).

## Template load vs instance state

| Kind | Where | Lifetime |
|------|-------|----------|
| Creature template | world DB → ObjectMgr | Process lifetime |
| Creature spawn | world DB `creature` | Spawned when grid loads |
| Player | character DB | Loaded on login, saved periodically and on logout |
| DBC Spell row | `dbc/Spell.dbc` | Process lifetime |

## Rebuild mapping

Suggested modules (see Java sketch):

- `net.wow8606` — sockets, crypt, codecs
- `session` — WorldSession equivalent
- `world` — tick, timers, session set
- `map` — MapManager, grids, visibility
- `entity` — Object hierarchy
- `spell`, `combat`, `ai`
- `persist` — four DAOs
- `content` — ObjectMgr + DBC
