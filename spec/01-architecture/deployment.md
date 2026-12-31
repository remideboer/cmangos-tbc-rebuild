# Deployment

## Topology

Typical single-host lab:

1. MySQL listening on 3306.
2. Auth process with `realmd.conf`.
3. World process with `mangosd.conf`, same `RealmID` as `realmlist.id`.
4. `DataDir` populated with extracted files.
5. Official client: realmlist.wtf → `SET realmlist <auth-ip>`.

Start order: **MySQL → auth process → world process**.

## Configuration

### Auth (`realmd.conf`)

| Key | Default | Role |
|-----|---------|------|
| `LoginDatabaseInfo` | `127.0.0.1;3306;mangos;mangos;tbcrealmd` | Login DB |
| `RealmServerPort` | 3724 | Auth TCP |
| `BindIP` | 0.0.0.0 | |
| `ListenerThreads` | 1 | Asio workers |
| `WrongPass.MaxCount` | (see dist) | Ban/lock after failures |

Env override prefix: `Realmd_` e.g. `Realmd_RealmServerPort=3333`.

### World (`mangosd.conf`)

| Key | Default | Role |
|-----|---------|------|
| `RealmID` | 1 | Must match `realmlist.id` |
| `DataDir` | `"."` | Quoted path |
| `LoginDatabaseInfo` | `...;tbcrealmd` | Same login DB as auth |
| `WorldDatabaseInfo` | `...;tbcmangos` | |
| `CharacterDatabaseInfo` | `...;tbcgame` | Tables of our own: [game-database.md](../../docs/game-database.md) |
| `LogsDatabaseInfo` | `...;tbclogs` | |
| `WorldServerPort` | 8085 | Advertised in `realmlist.port` |
| `BindIP` | 0.0.0.0 | |
| `Network.Threads` | 1 | |
| `PlayerLimit` | 100 | 0 = infinite |
| `vmap.enableLOS` / Height / IndoorCheck | 1 | |
| `mmap.enabled` | 1 | |
| `Console.Enable` | true | |
| `Ra.Enable` | false | v1 out of scope |
| `SOAP.Enabled` | false | v1 out of scope |

Env override prefix: `Mangosd_` e.g. `Mangosd_Rate_Health=1.2`.

`realmlist.address` + `port` is what the **client** connects to after realm select. If auth is public and world is localhost-only, remote clients fail. Set `address` to a reachable host.

## Databases

Created by mangos-tbc `sql/create/db_create_mysql.sql` and filled by `tbc-db/InstallFullDB.sh` (set `CORE_PATH` to mangos-tbc).

Install order (content): dump → tbc-db updates → instance SQL → core `sql/updates/mangos` → DBC SQL → scriptdev2 SQL → ACID EventAI → custom → locales.

See [04-persistence/content-vs-schema.md](../04-persistence/content-vs-schema.md).

## DataDir layout

```
DataDir/
  dbc/          # required
  maps/         # required  {mapid:03}{x:02}{y:02}.map
  vmaps/        # LOS
  mmaps/        # pathfinding {map}.mmap + tiles
```

Extract with contrib tools against a 2.4.3 `Data/` MPQ tree (`BUILD_EXTRACTORS=ON`). Rebuild v1 may assume files already exist.

## Realm row

`realmlist` fields the client needs:

| Column | Role |
|--------|------|
| `name` | Display name |
| `address` | Host the client connects to for world |
| `port` | World port (8085) |
| `icon` | PvP/Normal/RP (Cfg_Configs) |
| `realmflags` | Offline bit 0x2 set/cleared by world process |
| `timezone` | Category |
| `allowedSecurityLevel` | Hide/lock for low GM levels |
| `population` | Float; world process updates |
| `realmbuilds` | World process writes `8606` |

## Health

- Auth: accept TCP 3724, complete SRP6 with a test account.
- World: `realmlist.realmflags` offline bit clear; accept TCP 8085; `SMSG_AUTH_CHALLENGE` on connect.
- Freeze detector: if `MaxCoreStuckTime` > 0 and tick counter stalls, reference process **intentionally crashes**. Rebuilds should log and optionally restart instead of null-deref.

## Rebuild deployment sketch (Java)

Two JARs, one MySQL, one DataDir. Same ports and connection strings. No need to clone CMake; extractors remain C++ tools from CMaNGOS if new maps are needed.

## Containers (Java rebuild)

Deployment is containerized: `docker compose up` from `tbc-server` gives a complete server, database included. How to
use it: [docker/README.md](../../docker/README.md). Running the jars directly stays possible for development.

| Service | Image | Role |
|---------|-------|------|
| `db` | `Dockerfile`, target `db`, on `mysql:8.4` | The four databases, on the named volume `db-data` |
| `realm` | same as `db` | Runs once per start: applies the changes of this server to the world, writes `realmlist` name, address and port |
| `auth` | `Dockerfile`, target `auth` | `tbc-auth`, port 3724 in the container |
| `world` | `Dockerfile`, target `world` | `tbc-world` with the Detour library, port 8085 in the container |

Rules:

1. **Order.** `db` is healthy only after the whole install; `realm` waits for that, auth and world wait for `realm`.
   Auth and world still share only `account.sessionkey`.
2. **First start.** An empty volume is filled in the order of
   [content-vs-schema.md](../04-persistence/content-vs-schema.md), without locales. An export in `docker/import`
   replaces the standard content of that one database. Later starts do not repeat this.
3. **Failed install.** A half-filled database never becomes healthy, and nothing is deleted by itself.
4. **Stop.** SIGTERM saves every player in the world and sets the realm offline before the process ends.
5. **Settings.** The conf file sets the game rules. Compose sets DataDir, databases, address and port through the
   `Mangosd_` / `Realmd_` variables, which win over the file.
6. **Not in an image or in git.** DataDir (mounted read-only), passwords (`.env`) and database exports.
7. **Reach.** Ports open on 127.0.0.1 only, unless `BIND_ADDRESS` says otherwise. The world port on the host may differ
   from 8085: `realmlist.port` follows it.
8. **Health.** Auth listens on its port. World accepts a connection and sends `SMSG_AUTH_CHALLENGE`.
9. **Changes of this server.** Deliberate deviations from the standard world data live in git: the `server:` part of
   `content/spells` and the statements in `content/world`. Every start applies them before auth and world start.
   A deviation that exists only in someone's database is lost in a new installation.

The client, the launcher, the admin tool and the editor run outside the containers.

Checks: `TP-DEP-001` to `TP-DEP-005` in [test-cases.yaml](../07-rebuild/test-cases.yaml).
