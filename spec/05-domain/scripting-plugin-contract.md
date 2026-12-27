# Scripting plugin contract

## Purpose

Run data-driven creature AI and delayed command lists without putting raid-boss logic in the core loop.

v1 does **not** port ScriptDevAI C++ bosses. It specifies **hooks** so EventAI, dbscripts, and later compiled bosses can register. Eluna is **not** in this CMaNGOS tree.

Own addition, off by default: Lua scripts from files next to EventAI, see `docs/features/lua-scripts.md`.

Actors: A-SYSTEM (map tick); creatures/GOs as script sources.

## Invariants

- Scripts never block the tick on IO.
- Core stays correct if every `ScriptName` factory is missing (log, fall through).
- EventAI times are **milliseconds**. dbscripts SQL `delay` is scheduled as **`std::chrono::milliseconds(delay)`** (C++ truth; `script_commands.txt` says seconds — follow C++).
- EventAI: up to **3** actions (`MAX_ACTIONS`), **32** phases (`MAX_PHASE`). Events tick at most every **`EVENT_UPDATE_TIME` = 500** ms.
- Ids: [eventai-catalog.md](eventai-catalog.md), [dbscripts-catalog.md](dbscripts-catalog.md). Do not copy `doc/EventAI.txt`.

## Domain types and state

| Type | Role |
|------|------|
| `UnitAI` / `CreatureAI` | per-creature brain; `UpdateAI` from map object update |
| `CreatureEventAI` | interpreter for `creature_ai_scripts` |
| `CreatureEventAIHolder` | one loaded event: enabled, timer, inProgress |
| `ScriptMap` / `ScriptAction` | dbscripts rows queued on the map |
| ScriptName registry | string → factory (`ScriptDevAIMgr`) |

```mermaid
flowchart TB
  spawn[Creature spawn]
  sd2[ScriptDevAIMgr.GetCreatureAI]
  ainame[AIName registry EventAI]
  permit[permit fallback]
  tick[UnitAI.UpdateAI]
  eai[UpdateEventTimers 500ms]
  spawn --> sd2
  sd2 --> ainame
  ainame --> permit
  permit --> tick
  tick --> eai
```

## Algorithms

**selectAI** (`FactorySelector::selectAI` in `CreatureAISelector.cpp`):

1. If not a player-controlled pet (or has a charmer): `sScriptDevAIMgr.GetCreatureAI`. Non-null → use it. Missing `GetAI` → nullptr, continue.
2. Pets → `PetAI` / `GuardianAI`; charmed (not tempspawn) → `PetAI`; totem → `TotemAI`.
3. Else if `AIName` nonempty: `CreatureAIRegistry` by that string. `"EventAI"` is registered in `CreatureAIRegistry.cpp`.
4. Else if guard: `GuardAI`.
5. Else scan factories by `Permit`.
6. Else `NullCreatureAI`.

Missing `ScriptName` factory: `CheckScriptNames` logs `"No script found for ScriptName '%s'"` at world start (FR-SCR-003); `GetCreatureAI` returns nullptr; selectAI continues. Do not crash.

Rebuild v1: registry **filled from** [scripts/](scripts/README.md) (Karazhan–Sunwell, TBC 5-mans, classic raids the 8606 client still runs). Trash with `AIName='EventAI'` still runs the interpreter. Missing ScriptName: log, fall through.

**EventAI load:** world start `CreatureEventAIMgr::LoadCreatureEventAI_Scripts` from `creature_ai_scripts`. Positive `creature_id` → entry map; **negative** → guid map; a spawn runs the rows of its entry and its own. `InitAI` copies matching rows into holders (skip `EFLAG_DEBUG_ONLY` in non-debug).

**Spawn / `JustRespawned`:** TIMER_* start with initialMin/Max; fire `EVENT_T_SPAWNED` if conditions match; `ProcessEvents`.

**Enter combat:** fire `EVENT_T_AGGRO`; reset `EVENT_T_TIMER_IN_COMBAT` (and some special combat timers) to initialMin/Max. Death → `EVENT_T_DEATH`; evade → `EVENT_T_EVADE`. `IsRepeatableEvent` is false for spawned, death, aggro, evade, and reached-home.

**Tick:** `UnitAI::UpdateAI` → `UpdateEventTimers`. If `m_EventUpdateTime` still counting down, only accumulate `m_EventDiff`. When the 500 ms window elapses: decrement each holder `timer` (skip decrement if inverse phase mask has the current phase bit); if enabled and timer 0 and `IsTimerExecutedEvent`, `CheckAndReadyEventForExecution`; then `ProcessEvents`. Inverse phase: event does **not** fire when `(event_inverse_phase_mask & (1 << m_Phase)) != 0`.

**ProcessEvent:** skip if `EFLAG_COMBAT_ACTION` and cannot execute combat action. Chance 0–100: fail (reset timer) when `event_chance <= urand() % 100` (so 100 always fires). Then either all three actions or, if `EFLAG_RANDOM_ACTION`, one non-NONE action. `EFLAG_COMBAT_ACTION`: later actions only if action 1 succeeded.

**Action 11 `ACTION_T_CAST`** (milestone): resolve target (`GetTargetByType` + CastFlags filters), `DoCastSpellIfCan`. Failure → action fails (combat-action timers do not reset). Wire: existing [spell.md](../03-protocol/packets/spell.md) `SMSG_SPELL_START` / `SMSG_SPELL_GO`. Other actions: catalog. TEXT uses negative ids in `creature_ai_texts`. SUMMON_ID uses `creature_ai_summons`.

**dbscripts:** `Map::ScriptsStart(type, id, source, target)`. Rows for that id: `delay == 0` run immediately (`HandleScriptStep`); later rows enqueue on `m_scriptSchedule` at `now + milliseconds(delay)` (map key is the SQL `delay`). Command **31** `TERMINATE_SCRIPT`: drop remaining steps with the same table/id/source/target/owner. `Map::Update` calls `ScriptsProcess` after object update ([maps-grids-visibility.md](maps-grids-visibility.md)). Default unique-by-source-target can skip a second start while the first is queued.

**Instance / spell plugins:** `instance_template.ScriptName` → `CreateInstanceData`; persist `instance.data`. Dummy `SPELL_EFFECT_DUMMY` / aura hooks by spell id: [class-spell-scripts.md](class-spell-scripts.md) + [scripts/](scripts/README.md).

## Persistence

EventAI and dbscripts are **world** content (ACID + tbc-db). They are not saved per-character. Instance script blob: [social-economy-instance.md](../04-persistence/tables/social-economy-instance.md) `instance.data`. `AIName` / `ScriptName`: [creature.md](../04-persistence/tables/creature.md).

## 8606 mapping

No script opcode. CAST/say/summon use core packets ([spell.md](../03-protocol/packets/spell.md), [chat.md](../03-protocol/packets/chat.md)). Event/action/command ids: the two catalogs.

## Acceptance

Garrick Padfoot (`creature_id` **103**, Northshire): ACID row `10301` — `EVENT_T_AGGRO` + `ACTION_T_CAST` spell **7164** (Defensive Stance). Combat log shows `SMSG_SPELL_START` / `SMSG_SPELL_GO`.

## Source

- `mangos-tbc/src/game/AI/CreatureAISelector.cpp` (`FactorySelector::selectAI`)
- `mangos-tbc/src/game/AI/CreatureAIRegistry.cpp`
- `mangos-tbc/src/game/AI/EventAI/CreatureEventAI.cpp` / `.h` (`EVENT_UPDATE_TIME`, `ProcessEvent`, CAST)
- `mangos-tbc/src/game/AI/EventAI/CreatureEventAIMgr.cpp`
- `mangos-tbc/src/game/AI/BaseAI/UnitAI.cpp` (`UpdateAI` → `UpdateEventTimers`)
- `mangos-tbc/src/game/Maps/Map.cpp` (`ScriptsStart`, `ScriptsProcess`)
- `mangos-tbc/src/game/DBScripts/ScriptMgr.cpp`
- `mangos-tbc/src/game/AI/ScriptDevAI/ScriptDevAIMgr.cpp` (`GetCreatureAI`, `CheckScriptNames`)
- Id narrative: `doc/EventAI.txt`, `doc/script_commands.txt`
