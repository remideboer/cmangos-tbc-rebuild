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
| Events | 1 min, and at the first tick | start/stop `game_event` rows, see World events (spawns, dress and quests, not holiday script bodies) |
| Weather | config interval | per-zone `Weather`; [weather.md](../03-protocol/packets/weather.md) |
| Delete chars | 1 day | purge soft-deleted |
| Groups | 1 s | offline leader |
| AHBot | 20 s | out of v1 |
| Metrics | 1 ms | out of v1 |

Quest resets use `m_gameTime` vs `m_Next*QuestReset`, not `m_timers`.

## Algorithm

See [threads-and-lifecycle.md](../01-architecture/threads-and-lifecycle.md) for the exact `World::Update` order. Rebuilds must keep: **sessions before maps** is acceptable; **maps before delayed-delete** is required; **CLI last** is required so commands see consistent state.

Sleep: if tick duration &lt; 50 ms, sleep the remainder (`WORLD_SLEEP_CONST`).

## World events

- `events/EventCalendar` decides when a row runs; `events/GameEventMgr` starts and stops it on every placed map, and on a dungeon copy when it is made.
- Different from CMaNGOS on purpose: a row of once a year starts on its date every year (365 days would drift), and an end date more than a year after the start does not count. TBC-DB ends most rows on 2025-12-31, after which almost no holiday would run.
- Darkmoon Faire: from the first Monday of the month for six days, Terokkar, Mulgore and Elwynn in turn; built on the Saturday and Sunday before. Noblegarden: a week from Easter Sunday. Lunar Festival: from the second new moon after the winter solstice, day of China.
- `game_event_creature` and `game_event_gameobject`: a positive event brings the row, a negative one takes it away for as long as the event runs. `game_event_creature_data`: another entry, model, weapons, or an aura.
- A row with `linkedTo` runs only with that event. Of a group (`EventGroup`) one runs each day (`events/DailyEvents`).
- `.holiday list | start id | stop id`: by hand, until the server starts again. Administrators and test accounts.
- `Holidays.Enable = 0` keeps the yearly holidays away (`docs/features/holidays-setting.md`).
- Not built: event mail, vendor lists of an event, the spell at the end, arena seasons, scripts of holidays, the phases of Quel'Danas after the first.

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
