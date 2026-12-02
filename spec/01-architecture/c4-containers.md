# C4 Level 2 — Containers

Runtime containers. Auth and world are separate OS processes. They never open a socket to each other.

```mermaid
flowchart TB
    player[Player]
    client[WoW 2.4.3]

    subgraph serverHost [Server host]
        realmd[Auth process]
        mangosd[World process]
    end

    loginDb[(tbcrealmd)]
    worldDb[(tbcmangos)]
    charDb[(tbccharacters)]
    logsDb[(tbclogs)]
    datadir[DataDir]

    player -->|Uses| client
    client -->|Auth protocol| realmd
    client -->|World protocol after realm select| mangosd
    realmd -->|Read account, write sessionkey; read realmlist| loginDb
    mangosd -->|Read sessionkey; set realm online; uptime| loginDb
    mangosd -->|Load templates| worldDb
    mangosd -->|Load/save players| charDb
    mangosd -->|Write logs| logsDb
    mangosd -->|Load DBC and page map tiles| datadir
```

## Containers

| Container | Default | Responsibility |
|-----------|---------|----------------|
| Auth process | port 3724 | Identify account, SRP6, emit realm list, persist `K` |
| World process | port 8085 | Verify `K`, simulate world, persist characters |
| tbcrealmd | MySQL | Shared auth state |
| tbcmangos | MySQL | Immutable-at-runtime content (reloaded on restart) |
| tbccharacters | MySQL | Mutable player state |
| tbclogs | MySQL | Optional; world process still opens it |
| DataDir | files | Client-derived binary data |

## Relationships that must not exist

- No TCP/RPC from realmd to mangosd.
- No world opcodes on 3724.
- No SRP6 on 8085.

## Optional containers (out of v1 spec)

| Container | Port | Flag |
|-----------|------|------|
| RA console | 3443 | `Ra.Enable` |
| SOAP | 7878 | `SOAP.Enabled` |
| CLI thread | stdin | `Console.Enable` |

These live **inside** the world process when enabled. They are operator interfaces, not game protocol.
