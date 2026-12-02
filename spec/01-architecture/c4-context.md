# C4 Level 1 — System context

Official TBC client talking to a private server stack. People and external systems only.

```mermaid
flowchart TB
    player[Player]
    gm[Game master]
    admin[Operator]
    client[WoW 2.4.3 client]
    stack[TBC server stack]
    mysql[(MySQL)]
    assets[Extracted client data]

    player -->|Plays| client
    gm -->|Moderates in-game| client
    admin -->|Configures and runs| stack
    client -->|"TCP 3724 auth, TCP 8085 world"| stack
    stack -->|SQL| mysql
    stack -->|Reads at startup and while paging grids| assets
```

## External systems

| System | Role | Notes |
|--------|------|--------|
| Official client | Only supported user agent | Must receive 8606 packets and update fields |
| MySQL | Source of truth for accounts, templates, characters | Shared login DB is the only auth↔world channel |
| Extracted data | Terrain, spells, pathfinding | Produced by CMaNGOS extractors; not in git |
| Operator shell | Starts `realmd` then `mangosd` | Optional Windows/Posix service mode |

## Trust boundaries

- The client is **untrusted**. All CMSG payloads are validated.
- MySQL is **trusted** on a private network in the reference deployment.
- Auth process never simulates the world. World process never performs SRP6 logon (it only verifies a digest using stored `K`).
