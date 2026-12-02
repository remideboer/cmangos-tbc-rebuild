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
| `CharacterDatabaseInfo` | `...;tbccharacters` | |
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

Two JARs or two Spring Boot apps, one MySQL, one DataDir. Same ports and connection strings. No need to clone CMake; extractors remain C++ tools from CMaNGOS if new maps are needed.
