# ADR-0006: A failed query for game content stops the server

- Status: Accepted
- Date: 2026-12-30

## Context

Until now a failed query switched off one subject and the server started without it. The message was a warning, an
INFO line, or a debug line that never reached `world.log`. Mistakes pile up unnoticed: core update s2485 renamed a
column of `gameobject_template`, and on such a database no chest, vein or mailbox was read.

Some absences are chosen. Without a `spell_group` table the server uses groups of its own.

## Decision

A query for game content that fails stops the start. The only exceptions are on a list by name, each with its reason
and what the game does instead. An entry covers one table or column that is absent; any other error, such as a lost
connection or a changed type, always stops the start.

The server collects all failures first and reports them together, so one start shows everything that is wrong.

The connection keeps the note, not the reader: `gamedata.WorldDbPool` watches every query on the world database from the
first one until the world stands. The list is `gamedata.ChosenAbsence`.

## Not chosen

- **Every reader reports its own failures.** Some sixty places catch an error today, and a new one can forget it.
- **A warning for every failure.** This is what happened before, only louder. A server that starts looks healthy.
- **Stop without exceptions.** It would forbid the absences that are chosen.

## Consequences

- An inventory comes first, because the server also started with queries that fail. Three columns and tables that an
  older world database lacks are on the list. Two were repaired: `castBarCaption`, which a newer one renamed, and
  `DisplayId1`, which an older one calls `ModelId1`.
- A world database that is older than the code no longer starts unnoticed: it says which column is missing.
- Tests that load a small part of the schema must say so; the strict start is what the real server uses, in `WorldMain`.
- Files are outside this decision: a DBC file that is missing is still a warning.
