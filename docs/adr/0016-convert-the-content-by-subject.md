# ADR-0016: Convert the content one subject at a time

- Status: Accepted, loot and items are built
- Date: 2026-12-31

## Context

The content of CMaNGOS is 184 tables in TBC-DB 1.11.0. Converting them all before the server uses one would take long and be hard to
check. The layers of ADR-0010 need a decision of the owner on every difference between the running world and a fresh one.

## Decision

One subject at a time gets tables of our own in the content database, and a reader of its own. `ContentBuilder` fills
them from the world database that is in use now, so the changes that are only there come along. It can run again at any
moment and only keeps the result when the server would read the same from both.

The setting `ContentDatabaseInfo` turns it on. Without it the server reads everything from the world database.

## Consequences

- A subject can go live, and back, without touching the characters.
- Until all subjects are converted there are two readers for each one that is. The reader of CMaNGOS stays afterwards as
  the source of layer 1.
- Who changes loot or items in the world database has to run `ContentBuilder` again.
- References to a subject that is not converted yet have no foreign key: `condition_id` in the loot, quests,
  spells and factions in the items.
- Layers 2 and 3 of ADR-0010 come later; the builder then reads a fresh TBC-DB instead of the running world.
