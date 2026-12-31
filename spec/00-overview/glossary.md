# Glossary

Terms used throughout the spec. Prefer these names in rebuild code.

| Term | Meaning |
|------|---------|
| **8606** | Official TBC client build number (patch 2.4.3). Primary compatibility target. |
| **Adapter (8606)** | Layer that maps domain events to WoW packets and update fields. |
| **Addon blob** | Compressed addon public-key list sent by the client after `CMSG_AUTH_SESSION`. |
| **AH** | Auction House. Player-to-player item market persisted in `auction` + `item_instance`. |
| **AIName** | `creature_template.AIName`. Selects a generic AI (e.g. `EventAI`). |
| **AuthCrypt** | Header-only stream cipher used after world auth. Encrypts 4 send / 6 recv header bytes. |
| **Auth process** | `realmd`. SRP6 + realm list. Default TCP 3724. |
| **BG** | Battleground. Instanced PvP map with a queue. |
| **Cell** | Subdivision of a grid. 16×16 cells per grid; cell size ≈ 33.33 yards. |
| **CMSG** | Client-to-server opcode. |
| **DataDir** | Filesystem root for `dbc/`, `maps/`, `vmaps/`, `mmaps/`. |
| **DBC** | Client database files (Spell.dbc, Map.dbc, …) loaded at world startup. |
| **dbscripts** | SQL command scripts (`dbscripts_on_*`) interpreted by ScriptMgr. |
| **Domain** | Language-agnostic game model (entities, maps, rules), independent of packets. |
| **EventAI** | Data-driven creature AI (`creature_ai_scripts`). |
| **Expansion** | Account/world flag: `0` classic, `1` TBC. Client rejects values it does not have installed. |
| **Grid** | 533.333 yards square. Maps are 64×64 grids (MAP_SIZE ≈ 34133 yards). |
| **GUID** | 64-bit object id. High 16 bits encode type (`HighGuid`). Player high = 0. |
| **HighGuid** | Type tag in the upper bits of a GUID (item 0x4000, unit 0xF130, …). |
| **Instance** | Dungeon/raid/BG copy of a map with its own Map object and binds. |
| **K** | SRP6 strong session key (40 bytes). Stored as hex in `account.sessionkey`. |
| **Login database** | `tbcrealmd`. Accounts, bans, realm list, uptime. Shared by both processes. |
| **mangosd** | CMaNGOS world executable. This spec calls it the **world process**. |
| **Map** | Simulation container for one continent, instance, or BG. Has grids and objects. |
| **mmap** | Recast/Detour navigation mesh for NPC pathfinding. |
| **Object (entity)** | Base world thing with update fields. Not the C++ `Object` singleton pattern. |
| **Opcode** | 16-bit (server) / 32-bit-in-header (client) packet type. Space 0x000–0x423. |
| **realmd** | CMaNGOS auth executable. This spec calls it the **auth process**. |
| **Realm** | One world process advertised in the realm list (`realmlist` row). |
| **ScriptName** | `creature_template.ScriptName` (and similar). Binds a named plugin script. |
| **Session** | Authenticated world connection (`WorldSession`). May or may not have a Player in-world. |
| **SMSG** | Server-to-client opcode. |
| **SRP6** | Secure Remote Password. Auth process never sees the plaintext password after verifier creation. |
| **Tick / diff** | World loop interval. Target 50 ms. `diff` is elapsed milliseconds since last tick. |
| **tbc-db** | World *content* dump (creatures, quests, loot). Schema comes from mangos-tbc SQL. |
| **Update field** | Indexed value the client mirrors for an object (health, display id, …). Build 8606 layout. |
| **Update mask** | Bitmask of dirty update fields sent in `SMSG_UPDATE_OBJECT`. |
| **Visibility** | Which objects a player receives create/update/destroy for. Default continent range 100 yards. |
| **vmap** | Collision/LOS geometry extracted from the client. |
| **World process** | `mangosd`. Game simulation + world protocol. Default TCP 8085. |
| **World database** | `tbcmangos`. Static templates and spawns. |
| **Character database** | `tbcgame` (CMaNGOS: `tbccharacters`). Runtime player data. |

## Process names in this spec vs CMaNGOS

| Spec name | CMaNGOS binary | Config |
|-----------|----------------|--------|
| Auth process | `realmd` | `realmd.conf` |
| World process | `mangosd` | `mangosd.conf` |

## Opcode prefixes

| Prefix | Direction |
|--------|-----------|
| `CMSG_` | Client → world process |
| `SMSG_` | World process → client |
| `MSG_` | Bidirectional (mostly movement) |
| `CMD_AUTH_` | Auth process TCP commands (not world opcodes) |
