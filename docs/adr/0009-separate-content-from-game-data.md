# ADR-0009: Separate the game content from the game data

- Status: Accepted; the game data is built, of the content the loot (ADR-0016)
- Date: 2026-12-30

## Context

What the world is (creatures, items, quests, spells) can be rebuilt at any moment. What happened in the game (accounts,
characters, the state of the world) can not. Today both get the same treatment.

## Decision

Two databases on one server. The server only reads the content and never changes it. The game data must never be lost
and is what the backup is for.

Game data refers to content without a foreign key, because content is replaced as a whole. The server checks these
references at startup, reports what is missing and deletes nothing.

## Consequences

- New content is built beside the old and swapped after a check. `RENAME TABLE` moves the tables with their foreign
  keys; this was tried with empty tables.
- A spell or item that a character has and the content has not is reported, not repaired.
