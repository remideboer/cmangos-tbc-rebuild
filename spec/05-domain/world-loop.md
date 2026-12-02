# World loop

## Purpose

Advance game time, sessions, maps, and scheduled systems at ~20 Hz.

Actors: A-SYSTEM, sessions.

## Invariants

- One logical tick at a time (reference: single `WorldRunnable` thread).
- `diff` is real elapsed ms, not assumed 50.
- Session map mutations from network threads go through a queue.
- Shutdown sets stop flag; current tick finishes; then `CleanupsBeforeStop`.

## Timers (`WorldTimers`)

| Timer | Interval (reference) | Work |
|-------|----------------------|------|
| Auctions | 1 min | AH expire; mail return (sub-counter daily) |
| Uptime | config minutes | `uptime` SQL |
| Corpses | 20 min | expire bones |
| Events | next event | `GameEventMgr::Update`: start/stop `game_event` rows (spawns, not holiday script bodies) |
| Weather | config interval | per-zone `Weather`; [weather.md](../03-protocol/packets/weather.md) |
| Delete chars | 1 day | purge soft-deleted |
| Groups | 1 s | offline leader |
| AHBot | 20 s | out of v1 |
| Metrics | 1 ms | out of v1 |

Quest resets use `m_gameTime` vs `m_Next*QuestReset`, not `m_timers`.

## Algorithm

See [threads-and-lifecycle.md](../01-architecture/threads-and-lifecycle.md) for the exact `World::Update` order. Rebuilds must keep: **sessions before maps** is acceptable; **maps before delayed-delete** is required; **CLI last** is required so commands see consistent state.

Sleep: if tick duration &lt; 50 ms, sleep the remainder (`WORLD_SLEEP_CONST`).

## Persistence

Uptime and quest reset timestamps (`saved_variables`). No full world snapshot.

Player character save is **per-player** (`m_nextSave` on `Player::Update`), not a `WorldTimers` slot. See [player-persistence.md](player-persistence.md).

Instance reset times are not a `WorldTimers` slot. After delayed-delete, each tick calls `sMapPersistentStateMgr.Update()` (`DungeonResetScheduler`) — [threads-and-lifecycle.md](../01-architecture/threads-and-lifecycle.md) step 17. Domain: [instances-and-pvp.md](instances-and-pvp.md).

## 8606 mapping

No direct opcode. Indirect: time packets (`SMSG_GAME_TIME_*`, `SMSG_TIME_SYNC_REQ` every few seconds). Client answers `CMSG_TIME_SYNC_RESP`.

## Acceptance

- Realm stays online while the loop runs.
- Auction expiry occurs without a player logged in.
- `GameEventMgr` starts/stops scheduled events without blocking the tick.
- Zone weather: `SMSG_WEATHER` when the weather timer fires.
- Tick overrun logs; server does not skip `Update`.

## Source

`WorldRunnable.cpp`, `World.cpp` `Update()`, `World.h` `WorldTimers`.
