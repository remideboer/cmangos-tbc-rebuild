# Threads and lifecycle

## Auth process lifecycle

1. Parse CLI (`-c realmd.conf`).
2. `sConfig.SetSource(..., "Realmd_")`.
3. Init log + OpenSSL 3 providers.
4. `StartDB()` → `LoginDatabase` (`tbcrealmd`).
5. `sRealmList.Initialize()` from `realmlist`.
6. Bind `AsyncListener<AuthSocket>`.
7. Run `io_context` until SIGINT/SIGTERM (`stopEvent`).
8. Close listener, stop DB.

No “realm online” flag is set by realmd. The **world** process clears `REALM_FLAG_OFFLINE` when it is ready.

## World process lifecycle

From `Master::Run()`:

1. Optional PID file.
2. `_StartDB()` — all four databases; verify SQL revision strings. Then `clearOnlineAccounts` (`characters.online = 0`, `account.active_realm_id` for this realm). See [player-persistence.md](../05-domain/player-persistence.md).
3. `sWorld.SetInitialWorldSettings()` — DBC, SQL templates, maps, scripts. **Synchronous; no async SQL yet.**
4. Enable async transactions on all four DBs.
5. Hook signals.
6. Start **WorldRunnable** at highest thread priority.
7. `UPDATE realmlist SET realmflags = realmflags & ~OFFLINE, population = 0, realmbuilds = '<8606>' WHERE id = RealmID`.
8. Start LFG queue thread and BG queue thread.
9. Optional CLI thread.
10. Optional freeze detector.
11. Start N network threads (`Network.Threads`, default 1) running `m_context` with `AsyncListener<WorldSocket>` on `BindIP`:`WorldServerPort`.
12. Optional RA listener (separate `io_context`) and SOAP thread.
13. Main thread sleeps 1 s until `World::IsStopped()`.
14. Join world thread; stop io_contexts; `UPDATE realmlist SET realmflags = realmflags | OFFLINE`; unhook signals; stop DBs.

## World tick thread

`WorldRunnable::run`:

```
while not stopped:
    diff = WorldTimer.tick()          # ms since last tick
    sWorld.Update(diff)
    elapsed = now - tickTime
    if elapsed < 50ms:
        sleep(50ms - elapsed)
CleanupsBeforeStop()
```

`World::Update` (order matters):

1. Advance `m_timers[]`
2. `_UpdateGameTime()` / shutdown countdown
3. Drain messager
4. Mass mail
5. Daily / weekly / monthly quest resets if due
6. Auctions + delayed mail return (1 minute timer)
7. `UpdateSessions(diff)` — add queued sessions, `WorldSession::Update` for each
8. Uptime SQL if due
9. `sMapMgr.Update(diff)` — all maps, creatures, visibility
10. Battleground mgr, Outdoor PvP, WorldState
11. Offline group leaders
12. Old character purge (daily timer)
13. Async SQL result queue
14. Corpse cleanup (20 min)
15. Game events
16. `RemoveAllObjectsInRemoveList`
17. Instance reset times
18. CLI commands
19. `sTerrainMgr.Update` — unload unused grid/vmap data

## Thread roles (reference)

| Thread | Role | Notes |
|--------|------|--------|
| Main | Wait loop, owns network `io_context` lifetime | Not the tick |
| WorldRunnable | Single tick; **not** thread-safe vs itself | Highest priority |
| Network workers | Asio accept/read/write | `HandleAuthSession` and ping run here; most CMSG queued |
| DB delay threads | One per database | Async queries |
| LFG queue | Matchmaking | Started from World |
| BG queue | Battleground matchmaking | Started from World |
| Map workers | Optional parallel map updates | `MapUpdater` when configured |
| CLI | stdin commands posted to world | |
| Freeze detector | Abort if tick counter stalls | `MaxCoreStuckTime` |

## Packet processing modes

From `Opcodes.h` `PacketProcessing`:

| Mode | Where it runs |
|------|----------------|
| `PROCESS_INPLACE` | Receive path (often no-op / unhandled) |
| `PROCESS_THREADUNSAFE` | World tick → `UpdateSessions` |
| `PROCESS_THREADSAFE` | Map update (movement) |
| `PROCESS_MAP_THREAD` | Map thread safe |
| `PROCESS_IMMEDIATE` | Network thread safe |

Rebuilds may use a single world thread for everything except IO. That is acceptable if opcode ordering and 50 ms pacing are preserved. Do **not** run `PROCESS_THREADUNSAFE` handlers concurrently with `Map::Update` without a documented locking model.

## Session add path

`WorldSocket` after auth creates `WorldSession` and **queues** it (`m_sessionAddQueue`). The tick thread calls `AddSession_`. This avoids mutating `m_sessions` from network threads.

## Shutdown invariants

- Realm must go **offline** in `realmlist` so the client shows the realm as down.
- Players must be saved (`CleanupsBeforeStop`).
- In-flight packets may be dropped; durability lives in MySQL.
