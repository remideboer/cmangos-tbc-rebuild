# Databases

Four MySQL databases. Connection string: `host;port;user;password;database`.

| Spec name | Default DB | Process | Mutability |
|-----------|------------|---------|------------|
| Login | `tbcrealmd` | auth + world | accounts, realm flags, sessionkey |
| World | `tbcmangos` | world | templates/spawns; treat as read-mostly at runtime |
| Characters | `tbcgame` (CMaNGOS: `tbccharacters`) | world | all player-owned state; tables of our own, see [game-database.md](../../docs/game-database.md) |
| Logs | `tbclogs` | world | optional writes |

Globals in CMaNGOS: `LoginDatabase`, `WorldDatabase`, `CharacterDatabase`, `LogsDatabase`.

## Access pattern

- Each database: N SELECT connections + 1 transaction/async connection (`*_DatabaseConnections`, default 1 → 2 sockets).
- Async queries run on a delay thread; results drain on the world tick (`UpdateResultQueue`).
- Startup is **synchronous** until `SetInitialWorldSettings` finishes.

## Version tables

Each DB has a one-row version table whose column name is the last applied SQL update (`required_*`). World process refuses to start if it does not match `revision_sql.h`. Rebuilds should keep the same schema (apply mangos-tbc `sql/updates/**`) even if they ignore the C++ check.

## Catalog

Generated: [schema-catalog.yaml](schema-catalog.yaml). `spec_depth`:

- `core` — documented in [tables/](tables/)
- `content` — world-DB tables filled by tbc-db; same schema, do not rewrite rows
- `catalog` — present in base SQL; implement when a slice needs them

## GUID spaces

| GUID | Table | HighGuid |
|------|-------|----------|
| Character | `characters.guid` | PLAYER 0x0000 |
| Item | `item_instance.guid` | ITEM 0x4000 |
| Creature spawn | `creature.guid` | UNIT 0xF130 (low part often spawn guid) |
| GameObject spawn | `gameobject.guid` | GAMEOBJECT 0xF110 |

Player/item GUIDs are allocated from character DB (`MAX(guid)+1` in `ObjectMgr::SetHighestGuids`). Do not reuse deleted item GUIDs while a mail/AH/guild-bank row may still reference them. After setting the next item guid, startup deletes dangling `character_inventory` / `mail_items` / `auction` / `guild_bank_item` rows with item guid ≥ that next value.

## Crash recovery

Killing the world process skips `LogoutPlayer`. Leftover `characters.online = 1` and `account.active_realm_id = this realm` are expected. Before the realm is advertised, `Master::clearOnlineAccounts`:

```
UPDATE account SET active_realm_id = 0 WHERE active_realm_id = <realmID>
UPDATE characters SET online = 0 WHERE online <> 0
UPDATE character_battleground_data SET instance_id = 0
```

The same UPDATEs run on clean process exit. Login after restart must succeed. Unsaved progress since the last committed `SaveToDB` is lost (periodic default 15 min unless logout or `KickAll(true)`). Character save does not duplicate rows (`guid` PK, DELETE+INSERT).

Full graph: [player-persistence.md](../05-domain/player-persistence.md).
