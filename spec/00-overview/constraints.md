# Constraints

Hard limits a rebuild must obey. Violating these means the official client will not connect or will desync.

## Client compatibility

| Constraint | Value | Source |
|------------|--------|--------|
| Client build | **8606** only (v1) | `EXPECTED_MANGOSD_CLIENT_BUILD` in `SharedDefines.h` |
| Patch | 2.4.3 | `UpdateFields.h` header |
| Max player level | 70 | `MAX_LEVEL_TBC` |
| Expansion on `SMSG_AUTH_RESPONSE` | `0` or `1` | `MAX_EXPANSION 1` |
| Character name | 2–12 chars, UTF-8 as client sends | `characters.name` varchar(12) |
| Account name | uppercase, max 16 on auth challenge | `AUTH_LOGON_MAX_NAME` |

The official client **must not be modified**. No custom opcodes, no extra header fields, no different update-field layout.

## Network

| Constraint | Value |
|------------|--------|
| Auth TCP port | 3724 (configurable `RealmServerPort`) |
| World TCP port | 8085 (configurable `WorldServerPort`) |
| Auth framing | Length-prefixed command stream, **not** world opcodes |
| World client header | 6 bytes: `uint16 size` (BE) + `uint32 opcode` (LE) |
| World server header | 4 bytes: `uint16 size` (BE) + `uint16 opcode` (LE) |
| Size field meaning | Includes the opcode bytes, **not** the size field itself |
| Max client payload | header.size ≤ `0x2800`; header.size ≥ 4 |
| Post-auth encryption | AuthCrypt on headers only (4 bytes send, 6 bytes recv) |
| TCP_NODELAY | On by default (`Network.TcpNodelay`) |

Auth process and world process **must not** require a private RPC channel. Session handoff is `account.sessionkey` in MySQL.

## Cryptography

| Item | Constraint |
|------|------------|
| Logon | SRP6 with WoW-specific `N`, `g=7`, `k=3`, interleaved `K` |
| Password verifier | SHA1(`USERNAME:PASSWORD`) then `x = SHA1(s | I)`, `v = g^x mod N` |
| Session proof | Client sends M1 first; server must not send M2 if M1 fails |
| World digest | SHA1(account \| 0 \| clientSeed \| serverSeed \| K) |
| AuthCrypt key | HMAC-SHA1(seed, K) with fixed 16-byte recv seed (see protocol doc) |

## Simulation

| Item | Constraint |
|------|------------|
| World tick target | 50 ms (`WORLD_SLEEP_CONST`) |
| Map update min delay | 50 ms (`MIN_MAP_UPDATE_DELAY`) |
| Grid size | 533.33333 yards |
| Grids per map | 64 × 64 |
| Cells per grid | 16 × 16 |
| Continent visibility default | 100 yards |
| Instance visibility default | 170 yards |
| BG/arena visibility default | 533 yards |
| GUID uniqueness | Per type; player GUIDs are 32-bit in the low part with HighGuid 0 |

## Persistence

| Item | Constraint |
|------|------------|
| Engine (v1) | MySQL (CMaNGOS also has PG/SQLite flags; spec assumes MySQL) |
| Databases | Four: login, world, characters, logs |
| Default names | `tbcrealmd`, `tbcmangos`, `tbccharacters`, `tbclogs` |
| World content | Load **tbc-db** + core updates; do not invent parallel content tables |
| Connection string | `host;port;user;password;database` |

## Filesystem assets

Required at world-process startup (relative to `DataDir`):

- `dbc/` — Spell, Map, AreaTable, Faction, … (binary DBC)
- `maps/` — terrain tiles `{map}{x}{y}.map`

Strongly required for correct gameplay:

- `vmaps/` — LOS / height / indoor
- `mmaps/` — NPC pathfinding

These files are **not in git**. They are extracted from a legal 2.4.3 client. A rebuild may skip extractors in v1 and consume already-extracted trees.

## Legal / license

CMaNGOS is GPL-2.0. A derived server that copies its design and is distributed is likely a GPL derivative. This spec documents observed behavior for a private rebuild. Do not bundle Blizzard client assets or DBC files in the spec repo.

## Out of scope (do not block v1)

- Warden memory scans
- SOAP (`7878`) and RA (`3443`)
- Playerbots / AH bot
- Client builds other than 8606
- Eluna (not present in this tree)
